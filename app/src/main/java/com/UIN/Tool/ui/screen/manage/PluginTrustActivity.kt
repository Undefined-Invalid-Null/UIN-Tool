// app/src/main/java/com/UIN/Tool/ui/screen/manage/PluginTrustActivity.kt
package com.UIN.Tool.ui.screen.manage

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.UIN.Tool.ui.theme.UINToolTheme

/** 插件信任页入口（管理 → 插件信任）。 */
class PluginTrustActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UINToolTheme {
                PluginTrustScreen(onBack = { finish() })
            }
        }
    }
}
