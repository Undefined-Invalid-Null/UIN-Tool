#!/usr/bin/env sh
# 给内置测试插件重新签名（仅测试密钥，不是发布密钥）。
#
# 用法：sh tools/sign-test-plugins.sh
# 只处理 app/src/main/assets/test_plugins/ 下已有的 .tpk；
# 如果修改了插件内容，需要先按目录重新打包，再运行本脚本。
set -eu

cd "$(dirname "$0")/.."

KS="tools/test-keys/test-plugins-v2.jks"
PASS="uintooltest"
ALIAS="uitest"

for f in app/src/main/assets/test_plugins/*.tpk; do
    [ -f "$f" ] || continue
    jarsigner -keystore "$KS" -storepass "$PASS" -keypass "$PASS" \
        -sigalg SHA256withRSA -digestalg SHA-256 -sigfile UIN-TEST \
        "$f" "$ALIAS"
done

echo "内置测试插件已重新签名。"
