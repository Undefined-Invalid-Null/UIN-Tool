# 扫描 .desktop，每个文件先输出一行 "@@<绝对路径>"，再接原文。
#
# 8.1.x 的性能与覆盖修正：
#   1. 一次 awk 处理整个目录，不再为每个 .desktop 起一个 cat。
#      proot 里 fork/exec 是主要开销，150 个文件能差出好几秒。
#   2. 除后端自己的 applications 目录外，也扫 XDG 用户目录、/usr/local、
#      Flatpak 与 Snap 的导出目录 —— 只用 Flatpak 装的程序原先根本看不到。

scan_dir() {
    d="$1"
    [ -d "$d" ] || return 0
    if command -v awk >/dev/null 2>&1; then
        awk 'FNR == 1 { print "@@" FILENAME } { print }' "$d"/*.desktop 2>/dev/null
    else
        for f in "$d"/*.desktop; do
            [ -f "$f" ] || continue
            printf '@@%s\n' "$f"
            cat "$f"
        done
    fi
}

# 同一个目录可能同时出现在 __APP_DIR__ 和 XDG_DATA_DIRS 里，扫一次就够。
seen=""
scan_once() {
    d="$1"
    [ -n "$d" ] || return 0
    case "$seen" in
        *"|$d|"*) return 0 ;;
    esac
    seen="$seen|$d|"
    scan_dir "$d"
}

# XDG 的优先级：用户目录 > 系统目录 > Flatpak / Snap 导出目录。
# 同一个程序出现在多个目录时先扫到的先输出，Kotlin 侧按文件名去重、保留第一个。
scan_once "$HOME/.local/share/applications"
if [ -n "$XDG_DATA_HOME" ] && [ "$XDG_DATA_HOME" != "$HOME/.local/share" ]; then
    scan_once "$XDG_DATA_HOME/applications"
fi
scan_once __APP_DIR__
scan_once /usr/local/share/applications
if [ -n "$XDG_DATA_DIRS" ]; then
    old_ifs="$IFS"
    IFS=':'
    for x in $XDG_DATA_DIRS; do
        scan_once "$x/applications"
    done
    IFS="$old_ifs"
fi
scan_once /var/lib/flatpak/exports/share/applications
scan_once "$HOME/.local/share/flatpak/exports/share/applications"
scan_once /var/lib/snapd/desktop/applications
