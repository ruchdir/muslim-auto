#!/usr/bin/env python3
"""Packs the Thai Tafsir Ibn Kathir of Juz 30 into the app's assets.

Usage: build_tafsir_asset.py PATH_TO_TAFSIR_REPOSITORY
Footnotes are left out. Run it again whenever the translation changes, then release: the app
reads the text aloud on the phone, so nothing has to be recorded again.
"""
import json
import pathlib
import re
import sys

OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/tafsir_th/juz30.json"


def parse(markdown):
    name = re.search(r"^# .*?ซูเราะฮฺที่ \d+ (.+)$", markdown, re.M).group(1).strip()
    body = re.split(r"^\[\^1\]:", markdown, maxsplit=1, flags=re.M)[0]
    body = re.sub(r"\n---\s*\n(\s*\*[^\n]*\*\s*)?\s*$", "\n", body)
    parts = re.split(r"^## อายะฮฺที่ (\d+)(?:–(\d+))?\s*$", body, flags=re.M)
    passages = []
    for start, end, text in zip(parts[1::3], parts[2::3], parts[3::3]):
        text = text.strip()
        if text.startswith("﴿"):
            text = text.split("\n", 1)[1] if "\n" in text else ""
        text = re.sub(r"\[\^\d+\]", "", text)
        text = re.sub(r"^\s*(\* \*|---)\s*$", "", text, flags=re.M)
        text = re.sub(r"^#+\s*", "", text, flags=re.M).replace("**", "")
        text = re.sub(r"\n{3,}", "\n\n", text).strip()
        passages.append({"from": int(start), "to": int(end or start), "text": text})
    return name, passages


def translator(readme):
    """The model field of the repository's README, once its owner has filled it in."""
    found = re.search(r"^\*\*รุ่นโมเดลที่ใช้แปล:\*\*[ \t]*(.+)$", readme, re.M)
    value = found.group(1).strip() if found else ""
    return value if value and not value.startswith("_(") else "Claude ของ Anthropic"


def main():
    repository = pathlib.Path(sys.argv[1])
    source = repository / "th"
    by = translator((repository / "README.md").read_text(encoding="utf-8"))
    surahs = []
    for number in range(78, 115):
        name, passages = parse((source / f"{number:03d}.md").read_text(encoding="utf-8"))
        surahs.append({"number": number, "name": name, "passages": passages})
    OUT.write_text(json.dumps({"translator": by, "surahs": surahs}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    texts = [p["text"] for s in surahs for p in s["passages"]]
    print("translator", by, "passages", len(texts), "characters", sum(map(len, texts)), "empty", sum(not t for t in texts))


if __name__ == "__main__":
    main()
