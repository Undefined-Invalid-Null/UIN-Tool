#!/usr/bin/env sh
# 编译原生测试插件，并打成 .tpk。
#
# 依赖：JDK（javac / jar）+ Android SDK（android.jar + d8）+ python3
# 用法：
#   ANDROID_HOME=/path/to/sdk sh tools/samples/native/build.sh
# 产物：tools/samples/native/NativeTestPlugin.tpk
set -eu

cd "$(dirname "$0")/../../.."
REPO="$(pwd)"
HERE="$REPO/tools/samples/native"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
    echo "请设置 ANDROID_HOME 或 ANDROID_SDK_ROOT" >&2
    exit 1
fi

API=$(sed -n 's/^compileSdkVersion=//p' "$REPO/gradle.properties")
ANDROID_JAR="$SDK/platforms/android-${API:-36}/android.jar"
HOST_SDK="$REPO/app/libs/host-sdk.jar"

if [ ! -f "$ANDROID_JAR" ]; then
    echo "找不到 $ANDROID_JAR" >&2
    exit 1
fi
if [ ! -f "$HOST_SDK" ]; then
    echo "找不到 $HOST_SDK，先执行 sh tools/build-host-sdk.sh" >&2
    exit 1
fi

D8="$(find "$SDK/build-tools" -maxdepth 2 -type f -name d8 2>/dev/null | sort -V | tail -1)"
if [ -z "$D8" ]; then
    echo "在 $SDK/build-tools 下找不到 d8" >&2
    exit 1
fi

OUT="$HERE/build"
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/tpk"

# shellcheck disable=SC2046
javac -source 8 -target 8 \
    -cp "$ANDROID_JAR:$HOST_SDK" \
    -d "$OUT/classes" \
    $(find "$HERE/src" -name '*.java')

( cd "$OUT/classes" && jar cf "$OUT/plugin.jar" . )
"$D8" --release --lib "$ANDROID_JAR" --classpath "$HOST_SDK" \
    --min-api 23 --output "$OUT/dex" "$OUT/plugin.jar"

cp "$OUT/dex/classes.dex" "$OUT/tpk/plugin.dex"
cp "$HERE/plugin.json" "$OUT/tpk/plugin.json"
cp "$HERE/icon.png" "$OUT/tpk/icon.png"

python3 - "$OUT/tpk" "$HERE/NativeTestPlugin.tpk" <<'PY'
import sys, zipfile
from pathlib import Path

src, out = Path(sys.argv[1]), Path(sys.argv[2])
FIXED = (2024, 1, 1, 0, 0, 0)
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zf:
    for path in sorted(p for p in src.rglob("*") if p.is_file()):
        info = zipfile.ZipInfo(path.relative_to(src).as_posix(), FIXED)
        info.compress_type = zipfile.ZIP_DEFLATED
        info.external_attr = 0o644 << 16
        zf.writestr(info, path.read_bytes())
print("written:", out)
PY
