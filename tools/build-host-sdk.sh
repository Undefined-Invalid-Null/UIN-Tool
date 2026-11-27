#!/usr/bin/env sh
# 重打 host-sdk.jar（原生插件编译用的公开 API）。
#
# 两份副本必须逐字节一致：
#   app/libs/host-sdk.jar                    —— App 自己 compileOnly
#   app/src/main/assets/compiler/host-sdk.jar —— 随模板/向导发给插件作者
#
# 先跑一次 debug 编译（AndroidIDE 里直接 Build 即可），然后执行：
#   sh tools/build-host-sdk.sh
#
# 只在公开 API 变动时才需要重打：PluginInterface / PluginContext /
# PluginMenuItem / PluginEditorApi / PluginInfo / OpenWithConfig / UinTheme / UinViews。
set -eu

cd "$(dirname "$0")/.."
ROOT="$(pwd)"

KOTLIN_CLASSES="app/build/tmp/kotlin-classes/debug"
JAVAC_CLASSES="app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes"
OUT_LIB="$ROOT/app/libs/host-sdk.jar"
OUT_ASSET="$ROOT/app/src/main/assets/compiler/host-sdk.jar"

for root in "$KOTLIN_CLASSES" "$JAVAC_CLASSES"; do
    if [ ! -d "$root" ]; then
        echo "缺少编译产物: $root" >&2
        echo "请先在 AndroidIDE / gradle 里编译一次 debug。" >&2
        exit 1
    fi
done

JAR="$(command -v jar || true)"
if [ -z "$JAR" ]; then
    echo "找不到 jar 命令（需要 JDK）" >&2
    exit 1
fi

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# 只收公开 API，并按原包结构放好；别把整个 app 打进去。
copy_classes() {
    root="$1"
    shift
    for pattern in "$@"; do
        find "$root" -path "$pattern" -type f -name '*.class' | while IFS= read -r file; do
            rel="${file#"$root"/}"
            mkdir -p "$TMP/$(dirname "$rel")"
            cp "$file" "$TMP/$rel"
        done
    done
}

copy_classes "$KOTLIN_CLASSES" \
    '*/com/UIN/Tool/plugin/PluginInterface*.class' \
    '*/com/UIN/Tool/plugin/PluginMenuItem*.class' \
    '*/com/UIN/Tool/plugin/PluginContext*.class' \
    '*/com/UIN/Tool/plugin/UinTheme*.class' \
    '*/com/UIN/Tool/plugin/UinViews*.class' \
    '*/com/UIN/Tool/domain/model/PluginInfo*.class' \
    '*/com/UIN/Tool/domain/model/OpenWithConfig*.class'

copy_classes "$JAVAC_CLASSES" \
    '*/com/UIN/Tool/plugin/PluginEditorApi*.class'

count=$(find "$TMP" -type f -name '*.class' | wc -l | tr -d ' ')
if [ "$count" -eq 0 ]; then
    echo "没有收集到任何 class，检查编译产物路径是否变化。" >&2
    exit 1
fi

( cd "$TMP" && "$JAR" cf "$OUT_LIB" . )
cp "$OUT_LIB" "$OUT_ASSET"

echo "已重打 $count 个 class："
sha256sum "$OUT_LIB" "$OUT_ASSET"
