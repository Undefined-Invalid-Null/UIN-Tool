package com.UIN.Tool.gui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.UIN.Tool.R
import com.UIN.Tool.log.Logger
import com.UIN.Tool.ui.screen.gui.GuiActivity
import com.UIN.Tool.utils.Str

/**
 * 图形会话的前台通知。
 *
 * 退出 GUI 页面后会话（含首次 apt 安装）要继续跑，但普通后台进程随时可能被系统
 * 冻结或回收，安装会静默中断。这里只做一件事：在会话存在期间持有前台优先级，
 * 并在通知栏给出「停止」入口 —— 进程和安装逻辑仍归 [GuiSessionManager]。
 *
 * 起停由 [GuiSessionManager] 负责：开始准备时 [start]，会话结束/失败/取消时 [stop]。
 * 通知 ID 用 1004：1001 更新下载、1002 远程服务、1003 后台保活。
 */
class GuiSessionService : Service() {

    companion object {
        private const val TAG = "GuiSessionService"
        private const val CHANNEL_ID = "gui_session_channel"
        private const val NOTIFICATION_ID = 1004
        private const val EXTRA_STOP = "stop"
        private const val EXTRA_TITLE = "title"

        fun start(context: Context, title: String) {
            try {
                val intent = Intent(context, GuiSessionService::class.java)
                    .putExtra(EXTRA_TITLE, title)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                // 起不来不阻断会话：最坏情况就是回到「没有前台保护」的旧行为
                Logger.w(TAG, "start foreground service failed: ${e.message}")
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, GuiSessionService::class.java))
            } catch (e: Exception) {
                Logger.w(TAG, "stop foreground service failed: ${e.message}")
            }
        }
    }

    private val extraTitle: String
        get() = lastIntent?.getStringExtra(EXTRA_TITLE).orEmpty()

    /** onStartCommand 的意图留一份，供 onStartCommand 内构建通知使用。 */
    private var lastIntent: Intent? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_STOP, false) == true) {
            Logger.i(TAG, "stop requested from notification")
            GuiSessionManager.stop()
            return START_NOT_STICKY
        }
        lastIntent = intent

        val text = Str.get(R.string.gui_notification_text)
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GuiSessionService::class.java).putExtra(EXTRA_STOP, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ensureChannel())
            .setContentTitle(Str.get(R.string.gui_notification_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openGuiIntent())
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                android.R.drawable.ic_menu_view,
                Str.get(R.string.gui_notification_open),
                openGuiIntent()
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                Str.get(R.string.gui_notification_stop),
                stopIntent
            )
            .build()
        // 必须尽快进入前台，否则 startForegroundService 的 5s 限制会让服务被杀
        startForeground(NOTIFICATION_ID, notification)
        Logger.d(TAG, "foreground started: ${extraTitle.ifBlank { "-" }}")
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        @Suppress("DEPRECATION")
        stopForeground(true)
        Logger.d(TAG, "foreground stopped")
        super.onDestroy()
    }

    /** 点通知回到图形页面：有会话时就是查看器，没有时是启动器。 */
    private fun openGuiIntent(): PendingIntent {
        val intent = Intent(this, GuiActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 建通道前先判存在，避免每次 startForeground 都刷一条 channel created 日志。 */
    private fun ensureChannel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        Str.get(R.string.gui_notification_channel),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = Str.get(R.string.gui_notification_text)
                        setShowBadge(false)
                    }
                )
            }
        }
        return CHANNEL_ID
    }
}
