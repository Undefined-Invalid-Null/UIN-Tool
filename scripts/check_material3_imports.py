#!/usr/bin/env python3
"""8.2.0 UI 框架守卫：限制 Material3 组件 import 的扩散。

规则（见 UI改进.md §8.2）：
  `ui/components/unified/` 与 `ui/theme/` 之外，禁止**新增** Material3 组件
  import。MaterialTheme / ColorScheme / Typography / Shapes 这类主题数据不算
  视觉组件，放行。

白名单基线放在 `scripts/material3_import_baseline.json`：记录每个现存文件的
违规 import 行数。迁移期允许它们保持不变，但：
  - 新文件出现违规 import → 失败；
  - 白名单文件违规数变多 → 失败；
  - 迁移完成后请把对应条目从基线删除，数字归零即锁定。

用法：
  python3 scripts/check_material3_imports.py            # 检查
  python3 scripts/check_material3_imports.py --baseline # 重写基线
"""

from __future__ import annotations

import argparse
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCE_ROOT = ROOT / "app" / "src" / "main" / "java"
BASELINE = ROOT / "scripts" / "material3_import_baseline.json"

ALLOWED_PREFIXES = (
    "com/UIN/Tool/ui/components/unified/",
    "com/UIN/Tool/ui/theme/",
)

# 会被皮肤接管、不允许在页面层新增的 Material3 视觉组件。
# 只列「看得见」的组件；MaterialTheme/ColorScheme/Typography/Shapes/
# LocalContentColor/LocalTextStyle 等主题与基础类型放行。
DENY_COMPONENTS = {
    "AlertDialog",
    "Badge",
    "BadgedBox",
    "BasicAlertDialog",
    "Button",
    "Card",
    "CenterAlignedTopAppBar",
    "Checkbox",
    "CircularProgressIndicator",
    "Divider",
    "DropdownMenu",
    "DropdownMenuItem",
    "ElevatedCard",
    "FloatingActionButton",
    "HorizontalDivider",
    "IconButton",
    "ImmersiveBottomSheet",
    "LinearProgressIndicator",
    "ModalBottomSheet",
    "ModalDrawerSheet",
    "ModalNavigationDrawer",
    "NavigationDrawerItem",
    "NavigationRail",
    "OutlinedButton",
    "OutlinedCard",
    "OutlinedTextField",
    "RadioButton",
    "Scaffold",
    "Slider",
    "Snackbar",
    "Surface",
    "Switch",
    "TextButton",
    "TextField",
    "TopAppBar",
    "VerticalDivider",
}

WILDCARD = re.compile(r"^\s*import\s+androidx\.compose\.material3\.\*\s*$")
EXPLICIT = re.compile(
    r"^\s*import\s+androidx\.compose\.material3\.([A-Za-z0-9_]+)(?:\s+as\s+\w+)?\s*$"
)


def rel(path: pathlib.Path) -> str:
    return path.relative_to(ROOT).as_posix()


def is_allowed(path: pathlib.Path) -> bool:
    try:
        relpath = path.relative_to(SOURCE_ROOT).as_posix()
    except ValueError:
        return False
    return any(relpath.startswith(prefix) for prefix in ALLOWED_PREFIXES)


def count_violations(path: pathlib.Path) -> int:
    hits = 0
    for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
        if WILDCARD.match(line):
            hits += 1
            continue
        match = EXPLICIT.match(line)
        if match and match.group(1) in DENY_COMPONENTS:
            hits += 1
    return hits


def scan() -> dict[str, int]:
    result: dict[str, int] = {}
    for path in sorted(SOURCE_ROOT.rglob("*.kt")):
        if is_allowed(path):
            continue
        hits = count_violations(path)
        if hits:
            result[rel(path)] = hits
    return result


def load_baseline() -> dict[str, int]:
    if not BASELINE.exists():
        return {}
    data = json.loads(BASELINE.read_text(encoding="utf-8"))
    return {str(k): int(v) for k, v in data.get("files", {}).items()}


def write_baseline(found: dict[str, int]) -> None:
    BASELINE.write_text(
        json.dumps(
            {
                "_comment": "8.2.0 迁移期白名单：key=文件路径，value=现存 Material3 组件 import 数。只允许变少。",
                "files": found,
            },
            ensure_ascii=False,
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--baseline", action="store_true", help="重写白名单基线")
    args = parser.parse_args()

    found = scan()
    if args.baseline:
        write_baseline(found)
        print(f"已写入基线：{len(found)} 个文件")
        return 0

    baseline = load_baseline()
    errors: list[str] = []

    for path, hits in sorted(found.items()):
        allowed = baseline.get(path)
        if allowed is None:
            errors.append(f"新增 Material3 组件 import：{path}（{hits} 行）")
        elif hits > allowed:
            errors.append(
                f"Material3 组件 import 变多：{path}（{allowed} → {hits}）"
            )

    if errors:
        print("Material3 import 守卫失败：", file=sys.stderr)
        for item in errors:
            print("  - " + item, file=sys.stderr)
        print(
            "\n请改用 ui/components/unified/ 里的 Unified 组件；"
            "确需迁移期豁免时运行 --baseline 并说明原因。",
            file=sys.stderr,
        )
        return 1

    cleaned = set(baseline) - set(found)
    if cleaned:
        print(
            "提示：以下文件已无违规 import，可从基线移除："
            + ", ".join(sorted(cleaned))
        )
    print(f"Material3 import 守卫通过（白名单 {len(baseline)} 个文件）。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
