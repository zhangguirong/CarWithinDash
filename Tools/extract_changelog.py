#!/usr/bin/env python3
"""从 CHANGELOG.md 提取指定版本的更新说明小节。

用法：python3 Tools/extract_changelog.py <版本号，如 1.2.2> <输出文件> [--platform ios|android]

匹配规则：在标题包含该版本号的 `##` 小节中挑选：
1. 标题只标注指定平台（如 "## iOS 1.3.0（34）" 对应 ios）的小节优先；
2. 其次标题同时包含两端（如 "## Fork v1.2.2（iOS 31 / Android 14）"）的小节；
3. 再次标题未标注平台的小节（如 "## 1.2.2 更新"）；
4. 只标注另一平台的小节不会选中。
未指定 --platform 时取第一个匹配小节（旧行为）。
找不到或正文为空时输出回退文案并以退出码 0 结束（发版说明不该因此失败）。
"""
import argparse
import re
from pathlib import Path

PLATFORM = {
    "ios": re.compile(r"(?i)(?<![a-z])ios(?![a-z])"),
    "android": re.compile(r"(?i)(?<![a-z])android(?![a-z])"),
}
OTHER = {"ios": "android", "android": "ios"}


def sections(text: str) -> list[tuple[str, str]]:
    result: list[tuple[str, str]] = []
    title: str | None = None
    body: list[str] = []
    for line in text.splitlines():
        if line.startswith("## "):
            if title is not None:
                result.append((title, "\n".join(body).strip()))
            title = line
            body = []
        elif title is not None:
            body.append(line)
    if title is not None:
        result.append((title, "\n".join(body).strip()))
    return result


def pick(candidates: list[tuple[str, str]], platform: str | None) -> str:
    if not candidates:
        return ""
    if platform is None:
        return candidates[0][1]
    own = PLATFORM[platform]
    other = PLATFORM[OTHER[platform]]

    def rank(item: tuple[str, str]) -> int:
        title = item[0]
        has_own, has_other = bool(own.search(title)), bool(other.search(title))
        if has_own and not has_other:
            return 0
        if has_own:
            return 1
        if not has_other:
            return 2
        return 3  # 只标注了另一平台

    ordered = sorted(enumerate(candidates), key=lambda pair: (rank(pair[1]), pair[0]))
    for _, item in ordered:
        if rank(item) < 3:
            return item[1]
    return ""


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", help="版本号，如 1.2.2")
    parser.add_argument("output", type=Path, help="输出文件")
    parser.add_argument("--platform", choices=["ios", "android"], help="按平台挑选小节")
    args = parser.parse_args()

    changelog = Path(__file__).resolve().parent.parent / "CHANGELOG.md"
    text = ""
    if changelog.exists():
        pattern = re.compile(rf"(?i)(^|\W)v?{re.escape(args.version)}(\W|$)")
        candidates = [
            (title, body)
            for title, body in sections(changelog.read_text(encoding="utf-8"))
            if pattern.search(title) and body
        ]
        text = pick(candidates, args.platform)
    if not text:
        text = f"v{args.version} 更新详情见 CHANGELOG.md 与 Release 页。"
    args.output.write_text(text + "\n", encoding="utf-8")
    print(f"notes -> {args.output} ({len(text)} chars)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
