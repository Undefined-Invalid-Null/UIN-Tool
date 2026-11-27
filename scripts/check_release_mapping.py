#!/usr/bin/env python3
"""校验 R8 release mapping：框架 android.* 类不允许被改名。

背景（7.1.0 P0）：第三方库把框架接口的副本打进自己的 jar，R8 会把它们当成
program 类改名。7.0.0 release 的 ``android.util.AttributeSet`` 因此变成 ``wb0``，
AppCompat 的 ``LayoutInflater.Factory2.onCreateView(View,String,Context,AttributeSet)``
在运行时不再实现框架抽象方法，任何 Compose Activity 一启动就抛
``AbstractMethodError``（首次安装必崩）。

``app/proguard-rules.pro`` 已用 keep 规则压住 ARSCLib 内嵌的两个桩类；本脚本作为
回归闸门：以后再加依赖时如果又带进框架类副本，release 构建会在这里失败。

用法：
    python3 scripts/check_release_mapping.py [mapping.txt]
"""

import pathlib
import re
import sys

MAPPING = re.compile(r"^(android\.[A-Za-z0-9_.$]+) -> ([^:]+):$")

# android.support.* 是 androidx.core 等库自带的旧包名兼容类，不在 boot classpath 里，
# 改名不会破坏框架回调；只检查真正的框架命名空间。
SKIP_PREFIXES = ("android.support.",)


def main() -> int:
    path = pathlib.Path(
        sys.argv[1] if len(sys.argv) > 1
        else "app/build/outputs/mapping/release/mapping.txt"
    )
    if not path.is_file():
        print(f"ERROR: mapping 文件不存在：{path}")
        print("       先执行 ./gradlew assembleRelease 生成 release mapping。")
        return 2

    renamed = []
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        m = MAPPING.match(line)
        if not m:
            continue
        original, obfuscated = m.group(1), m.group(2)
        if original.startswith(SKIP_PREFIXES):
            continue
        if obfuscated != original:
            renamed.append((original, obfuscated))

    if renamed:
        print("ERROR: R8 改写了框架 android.* 类名，release 包会在运行时崩溃：")
        for original, obfuscated in renamed:
            print(f"  {original} -> {obfuscated}")
        print()
        print("通常是某个依赖把 android.jar 的类副本打进了自己的 jar。")
        print("在 app/proguard-rules.pro 里给对应类加 -keep,allowshrinking class ... { *; }。")
        return 1

    print(f"OK: {path} 中没有被改名的框架 android.* 类")
    return 0


if __name__ == "__main__":
    sys.exit(main())
