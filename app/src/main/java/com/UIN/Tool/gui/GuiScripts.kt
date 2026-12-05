// gui/GuiScripts.kt
package com.UIN.Tool.gui

import com.UIN.Tool.UinApplication

/**
 * 会话脚本生成。
 *
 * 所有脚本都跑在目标后端里（内置 proot / Termux 本机 / Termux 的 proot-distro），
 * 因此只能用 POSIX sh 和两套包管理器都有的命令。
 * 脚本主体都提取到了 `assets/gui` 目录下，这里只负责读取、填充占位符和组装。
 */
object GuiScripts {

    private fun getAsset(path: String): String {
        return UinApplication.getAppContext().assets.open(path).bufferedReader().use { it.readText() }
    }

    fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    /**
     * 首次使用要装的图形组件；已装则整段跳过。
     *
     * [desktopProfile] 是完整桌面（XFCE / LXDE）时，额外补图标主题与 pixbuf loader：
     * 缺了这些包，xfce4-panel / libwnck 会在启动几秒后 abort，用户看到的就是「进桌面黑屏」。
     * 这些包很小，且老容器可能只装过 xfce4 本身，所以每次桌面会话都幂等检查一次。
     */
    fun provision(
        kind: GuiBackendKind,
        desktopProfile: GuiDesktopProfile = GuiDesktopProfile.OPENBOX,
    ): String {
        fun binaries(withXdotool: Boolean): List<String> = buildList {
            add("Xvfb")
            add("x11vnc")
            // 中文输入依赖 xdotool（Xvfb 上按 keysym 注入不了 CJK）
            if (withXdotool) add("xdotool")
            // xterm 既是桌面模式的初始终端，也是「单程序」在未装桌面时的默认程序，
            // 因此两种模式都必须安装，否则新容器里单程序列表是空的。
            add("xterm")
            // 单程序会话里再开第二个程序时需要一个窗口管理器；两种模式都装上，
            // 免得「程序」面板点了没反应。
            add("openbox")
        }

        fun checks(withXdotool: Boolean): String =
            binaries(withXdotool)
                .joinToString(" || ") { "! command -v $it >/dev/null 2>&1" }

        fun missingLine(withXdotool: Boolean): String {
            val list = binaries(withXdotool).joinToString(" ")
            // Use ${'$'} to escape dollar signs for shell variables inside Kotlin strings.
            return "echo \"UIN: missing: ${'$'}(for c in $list; do command -v \$c >/dev/null 2>&1 || printf '%s ' \$c; done)\""
        }

        val base = when (kind) {
            GuiBackendKind.BUILTIN, GuiBackendKind.TERMUX_PROOT -> {
                val template = getAsset("gui/provision_builtin.sh")
                // xterm / xfonts-base / openbox 都在模板的固定包列表里，两种模式共用。
                template
                    .replace("__CHECKS__", checks(true))
                    .replace("__MISSING_LINE__", missingLine(true))
                    .replace("__DESKTOP_DEB_PKGS__", " openbox")
            }

            GuiBackendKind.TERMUX -> {
                val template = getAsset("gui/provision_termux.sh")
                val xtermTermux = """
                    if ! command -v xterm >/dev/null 2>&1; then
                      pkg install -y xterm >/dev/null 2>&1 || echo "UIN: xterm unavailable"
                    fi
                """.trimIndent()
                template
                    .replace("__CHECKS__", checks(false))
                    .replace("__MISSING_LINE__", missingLine(false))
                    .replace("__DESKTOP_TERMUX_PKGS__", " openbox")
                    .replace("__XTERM_TERMUX_INSTALL__", xtermTermux)
            }
        }
        return if (desktopProfile.isFullDesktop) base + "\n" + desktopRuntimeDeps(kind) else base
    }

    /**
     * 完整桌面的运行时依赖（图标主题、SVG pixbuf loader、mime 库）。
     *
     * XFCE / LXDE 的包依赖里不一定拉得到这些，proot 里 postinst 也可能没生成缓存；
     * 缺了它们 xfce4-panel 会报 `Could not load a pixbuf from icon theme`，
     * 随后 libwnck 断言失败直接 abort，会话几秒后消失 —— 用户看到的就是黑屏。
     */
    private fun desktopRuntimeDeps(kind: GuiBackendKind): String = when (kind) {
        GuiBackendKind.BUILTIN, GuiBackendKind.TERMUX_PROOT -> """
            # 非 apt 发行版的 proot 无法自动补包：直接跳过，避免日志里刷一堆 not found。
            if ! command -v apt-get >/dev/null 2>&1; then
              echo "UIN: apt not found; skipping desktop runtime packages"
            # 完整桌面：图标主题 / pixbuf loader / mime 数据库
            elif [ ! -d /usr/share/icons/Adwaita ]; then
              echo "UIN: installing desktop icon theme and pixbuf loaders"
              DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
                adwaita-icon-theme hicolor-icon-theme librsvg2-common shared-mime-info dbus-x11 \
                || echo "UIN: desktop runtime packages failed; desktop may fall back to openbox"
            fi
            # gdk-pixbuf-query-loaders 在 Debian 的 libgdk-pixbuf2.0-bin 里；
            # 没有它就没法重建 loaders.cache，GTK 会把所有 PNG 图标都当成未知格式。
            if command -v apt-get >/dev/null 2>&1 && \
               ! command -v gdk-pixbuf-query-loaders >/dev/null 2>&1; then
              apt-get -o Acquire::Retries=3 update >/dev/null 2>&1 || true
              DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
                libgdk-pixbuf2.0-bin >/dev/null 2>&1 || true
            fi
            command -v gtk-update-icon-cache >/dev/null 2>&1 && \
              gtk-update-icon-cache -f -t /usr/share/icons/Adwaita >/dev/null 2>&1 || true
            command -v gdk-pixbuf-query-loaders >/dev/null 2>&1 && \
              gdk-pixbuf-query-loaders --update-cache >/dev/null 2>&1 || true
            if command -v gdk-pixbuf-query-loaders >/dev/null 2>&1; then
              for d in /usr/lib/*/gdk-pixbuf-2.0/2.10.0; do
                if [ -d "${'$'}d" ] && gdk-pixbuf-query-loaders > "${'$'}d/loaders.cache.new" 2>/dev/null; then
                  mv "${'$'}d/loaders.cache.new" "${'$'}d/loaders.cache"
                else
                  rm -f "${'$'}d/loaders.cache.new" 2>/dev/null
                fi
              done
            fi
            command -v update-mime-database >/dev/null 2>&1 && \
              update-mime-database /usr/share/mime >/dev/null 2>&1 || true
        """.trimIndent()

        GuiBackendKind.TERMUX -> """
            # 完整桌面：图标主题与 pixbuf loader
            if [ ! -d "${'$'}PREFIX/share/icons/Adwaita" ]; then
              echo "UIN: installing desktop icon theme"
              pkg install -y adwaita-icon-theme >/dev/null 2>&1 \
                || echo "UIN: adwaita-icon-theme unavailable; desktop may look plain"
            fi
            # 会话总线：XFCE / LXDE 的组件靠它互相发现。
            command -v dbus-launch >/dev/null 2>&1 || pkg install -y dbus >/dev/null 2>&1 || true
            # Termux 的 gdk-pixbuf 包提供 query-loaders；缺了同样会让所有图标加载失败。
            command -v gdk-pixbuf-query-loaders >/dev/null 2>&1 || \
              pkg install -y gdk-pixbuf >/dev/null 2>&1 || true
            if command -v gdk-pixbuf-query-loaders >/dev/null 2>&1; then
              for d in "${'$'}PREFIX"/lib/gdk-pixbuf-2.0/2.10.0; do
                if [ -d "${'$'}d" ] && gdk-pixbuf-query-loaders > "${'$'}d/loaders.cache.new" 2>/dev/null; then
                  mv "${'$'}d/loaders.cache.new" "${'$'}d/loaders.cache"
                else
                  rm -f "${'$'}d/loaders.cache.new" 2>/dev/null
                fi
              done
            fi
        """.trimIndent()
    }

    /**
     * 完整会话脚本：装包 → Xvfb → x11vnc → 前台程序。
     * 脚本退出码就是程序退出码（清理完 X 之后再 exit）。
     *
     * [desktopProfile] 决定桌面模式启动哪个桌面环境；没装对应命令时自动退回 openbox。
     */
    fun session(
        kind: GuiBackendKind,
        display: Int,
        port: Int,
        width: Int,
        height: Int,
        desktop: Boolean,
        command: String,
        desktopProfile: GuiDesktopProfile = GuiDesktopProfile.OPENBOX,
    ): String {
        val mainCommandBlock = if (desktop) {
            val startCommand = when (desktopProfile) {
                GuiDesktopProfile.XFCE -> "startxfce4"
                GuiDesktopProfile.LXDE -> "startlxde"
                GuiDesktopProfile.OPENBOX -> ""
            }
            // XDG_CURRENT_DESKTOP / DESKTOP_SESSION 用的会话名，XFCE / LXDE 靠它选主题与总线服务。
            val desktopSessionName = when (desktopProfile) {
                GuiDesktopProfile.XFCE -> "XFCE"
                GuiDesktopProfile.LXDE -> "LXDE"
                GuiDesktopProfile.OPENBOX -> "openbox"
            }
            """
            # 桌面模式：优先启动用户安装的完整桌面（XFCE / LXDE）；
            # 没装、启动失败或刚起就崩溃时退回内置的 openbox，避免用户只看到黑屏。
            uin_wm_marker="${'$'}{TMPDIR:-/tmp}/.uin-wm-$display"
            uin_de_marker="${'$'}{TMPDIR:-/tmp}/.uin-de-$display"
            rm -f "${'$'}uin_de_marker" 2>/dev/null
            uin_de="$startCommand"

            # XFCE / LXDE 需要会话总线与 XDG 会话变量。缺了这些，xfce4-session 会报
            # org.a11y.Bus / ConsoleKit 告警，面板和桌面组件也可能起不来（表现为黑屏）。
            export XDG_SESSION_TYPE=x11
            export XDG_CURRENT_DESKTOP="$desktopSessionName"
            export XDG_SESSION_DESKTOP="$desktopSessionName"
            export DESKTOP_SESSION="$desktopSessionName"
            # 容器里可能残留宿主或上一次会话的 SM 地址，连不上会报 ICE I/O Error。
            unset SESSION_MANAGER
            uin_dbus_pid=""
            if [ -z "${'$'}DBUS_SESSION_BUS_ADDRESS" ] && command -v dbus-launch >/dev/null 2>&1; then
              eval "${'$'}(dbus-launch --sh-syntax 2>/dev/null)"
              uin_dbus_pid="${'$'}DBUS_SESSION_BUS_PID"
            fi
            # 把会话总线 / 桌面标识写进环境快照：之后从程序面板再起的程序
            # 会在同一个总线与 DISPLAY 下运行，否则 GTK 程序可能秒退。
            if [ -n "${'$'}DBUS_SESSION_BUS_ADDRESS" ]; then
              {
                echo "export DBUS_SESSION_BUS_ADDRESS='${'$'}DBUS_SESSION_BUS_ADDRESS'"
                echo "export XDG_CURRENT_DESKTOP='${'$'}XDG_CURRENT_DESKTOP'"
                echo "export XDG_SESSION_DESKTOP='${'$'}XDG_SESSION_DESKTOP'"
                echo "export DESKTOP_SESSION='${'$'}DESKTOP_SESSION'"
              } >>"${'$'}uin_env_file" 2>/dev/null
            fi

            # 上一轮异常退出可能在容器里留下面板 / 窗口管理器 / 合成器，
            # 不清掉会出现「Another compositing manager is running」并让新桌面起不来。
            for uin_p in xfce4-session xfwm4 xfce4-panel xfdesktop xfsettingsd lxsession openbox; do
              pkill -x "${'$'}uin_p" 2>/dev/null
            done
            # XFCE 会恢复上次会话；上次崩溃过就会一直恢复坏会话，先清掉。
            if [ -n "${'$'}HOME" ]; then rm -rf "${'$'}HOME/.cache/sessions" 2>/dev/null; fi
            # Xvfb 里 xfwm4 的合成器常因缺 GLX 起不来，整屏会一直黑；关掉合成最稳。
            if command -v xfconf-query >/dev/null 2>&1; then
              xfconf-query -c xfwm4 -p /general/use_compositing -s false >/dev/null 2>&1 || true
            fi

            uin_start_openbox() {
              # 桌面崩溃后可能留下面板 / 合成器，先清干净再起 openbox。
              for uin_p in xfce4-session xfwm4 xfce4-panel xfdesktop xfsettingsd lxsession openbox; do
                pkill -x "${'$'}uin_p" 2>/dev/null
              done
              if command -v openbox >/dev/null 2>&1; then
                if command -v xterm >/dev/null 2>&1; then xterm >/dev/null 2>&1 & fi
                openbox &
                uin_wm=${'$'}!
                echo ${'$'}uin_wm > "${'$'}uin_wm_marker" 2>/dev/null
                wait ${'$'}uin_wm
                rc=${'$'}?
                rm -f "${'$'}uin_wm_marker" 2>/dev/null
              else
                # 包没装上也不能让整个桌面会话立刻退出：没有 WM 时等 X 结束
                echo "UIN: openbox not found; desktop session runs without a window manager"
                while kill -0 ${'$'}xvfb 2>/dev/null; do sleep 5; done
                rc=0
              fi
            }

            if [ -n "${'$'}uin_de" ] && command -v "${'$'}uin_de" >/dev/null 2>&1; then
              echo "UIN: starting desktop environment: ${'$'}uin_de"
              echo "UIN: desktop log: ${'$'}logdir/uin-desktop.log"
              echo "${'$'}uin_de" > "${'$'}uin_de_marker" 2>/dev/null
              uin_de_started=${'$'}(date +%s 2>/dev/null || echo 0)
              "${'$'}uin_de" >>"${'$'}logdir/uin-desktop.log" 2>&1 &
              uin_wm=${'$'}!
              echo ${'$'}uin_wm > "${'$'}uin_wm_marker" 2>/dev/null
              wait ${'$'}uin_wm
              rc=${'$'}?
              uin_de_elapsed=0
              [ "${'$'}uin_de_started" != "0" ] && \
                uin_de_elapsed=${'$'}(( ${'$'}(date +%s) - uin_de_started ))
              rm -f "${'$'}uin_wm_marker" "${'$'}uin_de_marker" 2>/dev/null
              # 正常注销（rc=0 且运行了一段时间）才算桌面结束；崩溃 / 秒退都回退。
              if [ "${'$'}rc" -ne 0 ] || [ "${'$'}uin_de_elapsed" -lt 15 ]; then
                echo "UIN: desktop environment exited early (code ${'$'}rc, ${'$'}uin_de_elapsed s)"
                echo "UIN: ---- desktop log tail ----"
                tail -n 30 "${'$'}logdir/uin-desktop.log" 2>/dev/null
                echo "UIN: ---- end desktop log ----"
                echo "UIN: falling back to openbox"
                uin_start_openbox
              fi
            else
              uin_start_openbox
            fi
            # 会话结束：顺手关掉本次拉起的 dbus 守护进程，避免容器里越积越多。
            if [ -n "${'$'}uin_dbus_pid" ]; then kill "${'$'}uin_dbus_pid" 2>/dev/null; fi
            """.trimIndent()
        } else {
            """
            # 单程序模式原先没有窗口管理器：程序按自己的请求落在 (0,0)，在整块黑屏里
            # 缩在左上角，查看器 fit 之后又小又偏。这里起一个只负责摆放的 openbox：
            # 正常窗口居中并占屏幕约 90%，四周留出一圈黑边，标题栏可以拖动窗口；
            # 双击标题栏还能最大化/还原。不把窗口钉成 100%——铺满 Xvfb 后反而没有
            # 拖动空间，窗口一旦被对话框或自身布局卡住就挪不动。
            # 只对 normal 窗口套用尺寸，文件选择器等 dialog 保持自己的大小。
            # 写标记文件是为了让查看器里再起程序时复用同一个 WM，避免第二个 openbox
            # 抢窗口（appInSession 会读这个标记）。
            uin_wm_marker="${'$'}{TMPDIR:-/tmp}/.uin-wm-$display"
            if command -v openbox >/dev/null 2>&1; then
              uin_ob_dir="${'$'}{TMPDIR:-/tmp}/.uin-openbox-app-$display"
              mkdir -p "${'$'}uin_ob_dir"
              # 居中 + 90% 尺寸：窗口四周留出黑边，可以自由拖动。
              printf '%s\n' \
                '<?xml version="1.0" encoding="UTF-8"?>' \
                '<openbox_config xmlns="http://openbox.org/3.4/rc">' \
                '  <placement><policy>Center</policy></placement>' \
                '  <applications><application class="*" type="normal"><position><x>center</x><y>center</y></position><size><width>90%</width><height>90%</height></size><maximized>no</maximized></application></applications>' \
                '</openbox_config>' >"${'$'}uin_ob_dir/rc.xml"
              openbox --config-file "${'$'}uin_ob_dir/rc.xml" --replace \
                >"${'$'}logdir/uin-openbox-app.log" 2>&1 &
              echo ${'$'}! >"${'$'}uin_wm_marker" 2>/dev/null
              # 给 WM 一点时间接管；程序一映射就会被按规则居中。
              sleep 1
            fi

            ${command.ifBlank { "sh" }}
            rc=${'$'}?

            if [ -f "${'$'}uin_wm_marker" ]; then
              uin_app_wm=${'$'}(cat "${'$'}uin_wm_marker" 2>/dev/null)
              [ -n "${'$'}uin_app_wm" ] && kill "${'$'}uin_app_wm" 2>/dev/null
              rm -f "${'$'}uin_wm_marker" 2>/dev/null
            fi
            rm -rf "${'$'}{TMPDIR:-/tmp}/.uin-openbox-app-$display" 2>/dev/null
            """.trimIndent()
        }

        // DPI 跟随分辨率高度：以 1080p = 96dpi 为基准，1440p 约 128、1600p 约 142。
        // 这样换高分辨率时窗口/字体的物理大小不变，只是像素更多、更清晰；
        // 否则 X 默认 96dpi 会让「分辨率越高，界面越小」。
        val dpi = ((96L * height + 540L) / 1080L).toInt().coerceIn(72, 192)

        return getAsset("gui/session.sh")
            .replace("__PROVISION_SCRIPT__", provision(kind, desktopProfile))
            .replace("__DISPLAY__", display.toString())
            .replace("__PORT__", port.toString())
            .replace("__WIDTH__", width.toString())
            .replace("__HEIGHT__", height.toString())
            .replace("__DPI__", dpi.toString())
            .replace("__MAIN_COMMAND_BLOCK__", mainCommandBlock)
    }

    /**
     * 安装完整桌面（XFCE / LXDE）。包名按后端区分：Debian 系走 apt，Termux 本机走 pkg。
     */
    fun installDesktop(kind: GuiBackendKind, profile: GuiDesktopProfile): String {
        val debPackages = when (profile) {
            GuiDesktopProfile.XFCE ->
                "xfce4 xfce4-terminal dbus-x11 adwaita-icon-theme hicolor-icon-theme librsvg2-common shared-mime-info"
            GuiDesktopProfile.LXDE ->
                "lxde lxterminal dbus-x11 adwaita-icon-theme hicolor-icon-theme librsvg2-common shared-mime-info"
            GuiDesktopProfile.OPENBOX -> ""
        }
        val termuxPackages = when (profile) {
            GuiDesktopProfile.XFCE -> "xfce4"
            GuiDesktopProfile.LXDE -> "lxde"
            GuiDesktopProfile.OPENBOX -> ""
        }
        return getAsset("gui/install_desktop.sh")
            .replace("__BACKEND__", if (kind == GuiBackendKind.TERMUX) "termux" else "debian")
            .replace("__PROFILE__", profile.id)
            .replace("__DEB_PACKAGES__", debPackages)
            .replace("__TERMUX_PACKAGES__", termuxPackages)
    }

    /**
     * 列出 .desktop 文件内容。输出用 `@@FILE` 分隔，宿主侧解析。
     */
    fun listAppsScript(kind: GuiBackendKind): String {
        val dir = if (kind == GuiBackendKind.TERMUX) "\"\${'$'}PREFIX/share/applications\"" else "/usr/share/applications"
        return getAsset("gui/list_apps.sh")
            .replace("__APP_DIR__", dir)
    }

    /**
     * 在已就绪的会话里再起一个程序（不重启 X）。
     *
     * [ensureWindowManager] 为 true 时，如果当前 display 还没有窗口管理器就先拉起
     * openbox：单程序会话默认没有 WM，第二个程序会变成无边框、不能移动的窗口。
     */
    fun appInSession(
        kind: GuiBackendKind,
        display: Int,
        command: String,
        ensureWindowManager: Boolean = false,
    ): String = buildString {
        appendLine("uin_env_file=\"\${TMPDIR:-/tmp}/.uin-session-env-$display\"")
        appendLine("if [ -f \"\$uin_env_file\" ]; then . \"\$uin_env_file\"; fi")
        appendLine("export DISPLAY=:$display")
        if (ensureWindowManager) {
            appendLine("uin_wm_marker=\"\${TMPDIR:-/tmp}/.uin-wm-$display\"")
            appendLine("uin_de_marker=\"\${TMPDIR:-/tmp}/.uin-de-$display\"")
            appendLine("if [ -f \"\$uin_wm_marker\" ]; then")
            appendLine("  uin_wm_pid=\$(cat \"\$uin_wm_marker\" 2>/dev/null)")
            appendLine("  if [ -n \"\$uin_wm_pid\" ] && ! kill -0 \"\$uin_wm_pid\" 2>/dev/null; then")
            appendLine("    rm -f \"\$uin_wm_marker\"")
            appendLine("  fi")
            appendLine("fi")
            // 完整桌面（XFCE/LXDE）自带窗口管理器，再起 openbox 会和它抢窗口边框。
            appendLine("if [ ! -f \"\$uin_wm_marker\" ] && [ ! -f \"\$uin_de_marker\" ] && command -v openbox >/dev/null 2>&1; then")
            appendLine("  openbox >/dev/null 2>&1 &")
            appendLine("  echo \$! > \"\$uin_wm_marker\" 2>/dev/null")
            appendLine("  sleep 1")
            appendLine("fi")
        }
        appendLine(command)
    }
}