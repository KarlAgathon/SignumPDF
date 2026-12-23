#!/usr/bin/env python3
"""Offline structural and terminology regression checks for Signum UI resources.
This does not replace contextual linguistic review or on-device layout tests."""
from collections import Counter
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/res"
LOCALES = ("values-hr", "values-bs", "values-de", "values-b+sr+Cyrl")
# 1.2.3: every other translated folder is checked as well (18 UI languages)
LOCALES = LOCALES + tuple(sorted(p.parent.name for p in ROOT.glob("values-*/strings.xml")
                                 if p.parent.name not in LOCALES))
FORMAT = re.compile(r"%(?:\d+\$[-+0# ,(]*\d*(?:\.\d+)?[a-zA-Z]|%)")
CORRUPTION = re.compile(r"[¦]|~@|(?<=[а-яА-ЯёЁ])[›‹]\s*[а-яА-ЯёЁ]|\\@ info")
errors = []

def load(folder):
    result = {}
    path = ROOT / folder / "strings.xml"
    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError) as exc:
        errors.append(f"{folder}: {exc}")
        return result
    for node in root:
        if node.tag not in ("string", "string-array", "plurals"):
            continue
        name = node.attrib.get("name", "")
        key = (node.tag, name)
        if key in result:
            errors.append(f"{folder}: duplicate {key}")
        result[key] = node
    return result

def content(node):
    return "".join(node.itertext()).strip()

def signature(value):
    return Counter(FORMAT.findall(value))

source = load("values")
required = {key for key, node in source.items() if node.get("translatable") != "false"}
for locale in LOCALES:
    localized = load(locale)
    missing = required - localized.keys()
    extra = localized.keys() - source.keys()
    for key in sorted(missing):
        errors.append(f"{locale}: missing {key}")
    for key in sorted(extra):
        errors.append(f"{locale}: unknown {key}")
    for key in sorted(required & localized.keys()):
        src, dst = source[key], localized[key]
        if key[0] == "string":
            pairs = [(src, dst)]
        elif key[0] == "string-array":
            if len(src) != len(dst):
                errors.append(f"{locale}: array length mismatch {key[1]}")
            pairs = list(zip(src, dst))
        else:
            src_items = {n.get("quantity"): n for n in src}
            if "other" not in {n.get("quantity") for n in dst}:
                errors.append(f"{locale}: plural missing other {key[1]}")
            pairs = [(src_items.get(n.get("quantity"), src_items.get("other")), n) for n in dst]
        for a,b in pairs:
            if a is None:
                errors.append(f"{locale}: invalid source plural {key[1]}")
                continue
            x,y = content(a),content(b)
            if x and not y:
                errors.append(f"{locale}: empty translation {key[1]}")
            # Arabic says "two pages" in one word, without the number
            dual = key[0] == "plurals" and b.get("quantity") == "two" and not signature(y)
            if signature(x) != signature(y) and not dual:
                errors.append(f"{locale}: format placeholder mismatch {key[1]}")
            if CORRUPTION.search(y) or ("\ufffd" in y and "\ufffd" not in x):
                errors.append(f"{locale}: corrupted translation {key[1]}")
    print(f"{locale}: {sum(k[0]=='string' for k in localized)} strings, "
          f"{sum(k[0]=='string-array' for k in localized)} arrays checked")
    # These are observed past mistranslations, not a general-purpose language model.
    forbidden = {
        "values-hr": {"flatten_annotations": ("sjemenke",), "crop": ("usjev",),
                      "t_stamps": ("poštanske marke",), "add_checkbox": ("sandučić",),
                      "redacting": ("regrutiranje",)},
        "values-b+sr+Cyrl": {"flatten_annotations": ("пластмаси",), "crop": ("ужитак",),
                              "stamp_done": ("глуп",), "ai_key": ("тастер",)},
    }.get(locale, {})
    for name, bad in forbidden.items():
        node = localized.get(("string", name))
        if node is not None and any(word in content(node).casefold() for word in bad):
            errors.append(f"{locale}: known bad translation in {name}")
if errors:
    for error in errors:
        print(error, file=sys.stderr)
    sys.exit(1)
print("All localization structure and known terminology regression checks passed.")
