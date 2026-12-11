#!/usr/bin/env python3
"""Changelog helpers for release workflow.

Commands:
  promote-changelog.py <version> [changelog.md]
      Promote non-empty ## Unreleased → ## <version>, keep empty Unreleased stub.

  promote-changelog.py --export-docs [--lang zh|en] <src.md> <dst.md> [dst2.md ...]
      Write changelog copies for the docs site WITHOUT ## Unreleased.
      With --lang zh or --lang en, extract only the matching language subsection
      (### 中文 / ### English) from bilingual entries."""

from __future__ import annotations

import pathlib
import re
import sys

HEADING_RE = re.compile(r"^##\s+(.+?)\s*$")


def version_keys(version: str) -> set[str]:
    raw = version.strip()
    if not raw:
        return set()
    keys = {raw, raw.lstrip("vV")}
    bare = raw.lstrip("vV")
    keys.add(f"v{bare}")
    keys.add(f"V{bare}")
    return {k for k in keys if k}


def is_unreleased(heading: str) -> bool:
    return heading.strip().lower() == "unreleased"


def parse(text: str) -> tuple[str, list[tuple[str, str]]]:
    lines = text.splitlines()
    preamble: list[str] = []
    i = 0
    while i < len(lines) and not HEADING_RE.match(lines[i]):
        preamble.append(lines[i])
        i += 1
    sections: list[tuple[str, str]] = []
    while i < len(lines):
        match = HEADING_RE.match(lines[i])
        assert match
        heading = match.group(1).strip()
        i += 1
        body: list[str] = []
        while i < len(lines) and not HEADING_RE.match(lines[i]):
            body.append(lines[i])
            i += 1
        # strip 掉标题后/下一节前的空行，避免 render 再插空行变成 MD012
        sections.append((heading, "\n".join(body).strip("\n").strip()))
    preamble_text = "\n".join(preamble).rstrip()
    if not preamble_text:
        preamble_text = "# 更新日志"
    return preamble_text + "\n", sections


def render(preamble: str, sections: list[tuple[str, str]]) -> str:
    """Render with exactly one blank line after headings / between sections (MD012)."""
    parts = [preamble.rstrip()]
    for heading, body in sections:
        parts.append("")
        parts.append(f"## {heading}")
        cleaned = body.strip("\n").strip()
        if cleaned:
            parts.append("")
            parts.append(cleaned)
    return "\n".join(parts).rstrip() + "\n"


def promote(text: str, version: str) -> tuple[str, str]:
    version = version.strip()
    if not version:
        return text, "empty version, skipped"

    preamble, sections = parse(text if text.strip() else "# 更新日志\n")

    unreleased_body = ""
    other: list[tuple[str, str]] = []
    for heading, body in sections:
        if is_unreleased(heading):
            if body.strip():
                unreleased_body = body.strip()
            continue
        other.append((heading, body))

    version_idx = None
    for idx, (heading, _) in enumerate(other):
        if version_keys(heading) & version_keys(version):
            version_idx = idx
            break

    if unreleased_body:
        if version_idx is None:
            other.insert(0, (version, unreleased_body))
            status = f"promoted Unreleased -> {version}"
        else:
            old_h, old_b = other[version_idx]
            merged = (
                (old_b.strip() + "\n" + unreleased_body.strip()).strip()
                if old_b.strip()
                else unreleased_body.strip()
            )
            other[version_idx] = (old_h, merged)
            status = f"merged Unreleased into existing {old_h}"
    else:
        status = "Unreleased empty or missing; kept stub only"

    sections = [("Unreleased", "")] + other
    return render(preamble, sections), status


SUBHEADING_RE = re.compile(r"^###\s+(.+?)\s*$")


def extract_lang_body(body: str, lang: str) -> str | None:
    """Extract language-specific body from a version section.

    - If the section has ### 中文 / ### English subsections, return the requested one
      (without the ### language heading).
    - If no language subsections exist (older zh-only entries):
      - lang == 'zh': return the full body as-is.
      - lang == 'en': return None (omit untranslated legacy entries).
    """
    lines = body.splitlines()
    buckets: dict[str, list[str]] = {}
    current: str | None = None
    has_lang_sub = False
    for line in lines:
        m = SUBHEADING_RE.match(line)
        if m:
            label = m.group(1).strip().lower()
            if label in ("中文", "zh", "zh-cn", "chinese"):
                current = "zh"
                has_lang_sub = True
                buckets.setdefault("zh", [])
                continue
            if label in ("english", "en", "en-us"):
                current = "en"
                has_lang_sub = True
                buckets.setdefault("en", [])
                continue
        if current is not None:
            buckets[current].append(line)

    if not has_lang_sub:
        return body.strip() if lang == "zh" else None

    picked = buckets.get(lang)
    if not picked:
        return None
    text = "\n".join(picked).strip("\n").strip()
    return text or None


def export_docs(text: str, lang: str | None = None) -> str:
    """Docs site changelog: published versions only (no Unreleased)."""
    preamble, sections = parse(text if text.strip() else "# 更新日志\n")
    published = [(h, b) for h, b in sections if not is_unreleased(h)]
    if lang is None:
        return render(preamble, published)

    filtered: list[tuple[str, str]] = []
    omitted_legacy = False
    for h, b in published:
        extracted = extract_lang_body(b, lang)
        if extracted is not None:
            filtered.append((h, extracted))
        elif lang == "en":
            omitted_legacy = True

    if lang == "en":
        out_preamble = "---\ntitle: Changelog\ndescription: Release history for QSC-Battery.\n---\n"
        out = render(out_preamble, filtered)
        if omitted_legacy:
            out = (
                out.rstrip() + "\n\n---\n\nEarlier release notes are available in the "
                "[Chinese changelog](/zh-cn/reference/changelog) and "
                "[GitHub Releases](https://github.com/Eikeitsu/QSC-Battery/releases).\n"
            )
        return out

    zh_preamble = "---\ntitle: 更新日志\ndescription: QSC-Battery 充电控制历史版本更新记录。\n---\n"
    return render(zh_preamble, filtered)


def main() -> int:
    if len(sys.argv) >= 2 and sys.argv[1] == "--export-docs":
        args = sys.argv[2:]
        lang: str | None = None
        if len(args) >= 2 and args[0] == "--lang":
            lang = args[1].strip().lower()
            if lang not in ("zh", "en"):
                print(f"unsupported --lang: {lang} (use zh or en)", file=sys.stderr)
                return 2
            args = args[2:]
        if len(args) < 2:
            print(
                "usage: promote-changelog.py --export-docs [--lang zh|en] <src.md> <dst.md> [dst2.md ...]",
                file=sys.stderr,
            )
            return 2
        src = pathlib.Path(args[0])
        text = src.read_text(encoding="utf-8") if src.is_file() else "# 更新日志\n"
        out = export_docs(text, lang=lang)
        for dst_arg in args[1:]:
            dst = pathlib.Path(dst_arg)
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_text(out, encoding="utf-8")
            tag = f"lang={lang}" if lang else "full"
            print(f"exported docs changelog ({tag}, no Unreleased) -> {dst}")
        return 0

    version = sys.argv[1] if len(sys.argv) > 1 else ""
    path = pathlib.Path(sys.argv[2] if len(sys.argv) > 2 else "changelog.md")
    if not path.is_file():
        path.write_text("# 更新日志\n\n## Unreleased\n\n", encoding="utf-8")
    original = path.read_text(encoding="utf-8")
    updated, status = promote(original, version)
    path.write_text(updated, encoding="utf-8")
    print(status)
    print(f"wrote {path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
