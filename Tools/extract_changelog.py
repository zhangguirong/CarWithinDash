#!/usr/bin/env python3
"""从 CHANGELOG.md 提取指定版本的更新说明小节。

用法：python3 Tools/extract_changelog.py <版本号，如 1.2.2> <输出文件>

匹配规则：取第一个标题中包含该版本号的 `##` 小节（如 "## Fork v1.2.2（iOS 31…）"
或 "## 1.2.2 更新"），收集其正文直到下一个同级或更高级标题。
找不到时输出回退文案并以退出码 0 结束（发版说明不该因此失败）。
"""
import re
import sys
from pathlib import Path


def main() -> int:
    if len(sys.argv) != 3:
        print(__doc__, file=sys.stderr)
        return 2
    version, out_path = sys.argv[1], Path(sys.argv[2])
    changelog = Path(__file__).resolve().parent.parent / "CHANGELOG.md"
    section: list[str] | None = None
    if changelog.exists():
        pattern = re.compile(rf"(?i)(^|\W)v?{re.escape(version)}(\W|$)")
        for line in changelog.read_text(encoding="utf-8").splitlines():
            if line.startswith("## "):
                if section is not None:
                    break
                if pattern.search(line):
                    section = []
                continue
            if section is not None:
                section.append(line)
    if section is not None:
        text = "\n".join(section).strip()
    else:
        text = ""
    if not text:
        text = f"v{version} 更新详情见 CHANGELOG.md 与 Release 页。"
    out_path.write_text(text + "\n", encoding="utf-8")
    print(f"notes -> {out_path} ({len(text)} chars)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
