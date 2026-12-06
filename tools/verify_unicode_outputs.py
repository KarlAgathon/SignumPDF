#!/usr/bin/env python3
"""
Independent check of the 1.2.4 P0 Unicode outputs with PDFium (the engine behind Android's PdfRenderer), with the
system font lookup switched OFF so that, as on Android, only fonts in the file or PDFium's small built-in fonts can
be used. For every character PDFium extracts, the pixels inside its box must contain ink: a glyph that is missing
(the original defect: č / ć drawn as nothing) is reported.

Usage: verify_unicode_outputs.py DIR [--expect-fail FILE ...]
Exit code 1 when any checked file has an invisible character.
"""
import sys, os, glob, unicodedata
import pypdfium2 as pdfium
import pypdfium2.raw as raw

SCALE = 3.0


def check(path):
    doc = pdfium.PdfDocument(path)
    problems = []
    checked = 0
    for pi in range(len(doc)):
        page = doc[pi]
        img = page.render(scale=SCALE, may_draw_forms=True).to_pil().convert("L")
        w, h = img.size
        px = img.load()
        tp = page.get_textpage()
        ph = page.get_height()
        for i in range(tp.count_chars()):
            ch = tp.get_text_range(i, 1)
            if not ch or ch.isspace() or unicodedata.category(ch[0]).startswith(("Z", "C", "M")):
                continue
            l, b, r, t = tp.get_charbox(i)
            x0, x1 = int(l * SCALE), int(r * SCALE) + 1
            y0, y1 = int((ph - t) * SCALE), int((ph - b) * SCALE) + 1
            x0, y0 = max(0, x0), max(0, y0)
            x1, y1 = min(w, x1), min(h, y1)
            if x1 <= x0 or y1 <= y0:
                # PDFium has no box for a glyph it could not find
                problems.append((pi + 1, ch, "no glyph box"))
                continue
            ink = sum(1 for y in range(y0, y1) for x in range(x0, x1) if px[x, y] < 160)
            checked += 1
            if ink == 0:
                problems.append((pi + 1, ch, "no ink"))
    return checked, problems


def main():
    raw.FPDF_SetSystemFontInfo(None)  # no system fonts, as on Android
    d = sys.argv[1]
    expect_fail = set()
    if "--expect-fail" in sys.argv:
        expect_fail = set(sys.argv[sys.argv.index("--expect-fail") + 1:])
    files = sorted(glob.glob(os.path.join(d, "*.pdf")))
    if not files:
        print("no PDFs in", d); return 1
    bad = 0
    for f in files:
        n, probs = check(f)
        name = os.path.basename(f)
        if name in expect_fail:
            state = "reproduces defect (expected)" if probs else "UNEXPECTED: no defect"
            if not probs: bad += 1
        else:
            state = "OK" if not probs else "MISSING GLYPHS"
            if probs: bad += 1
        print(f"{name}: {n} characters checked – {state}")
        for p in probs[:12]:
            print(f"   page {p[0]}: {p[1]!r} U+{ord(p[1][0]):04X} {p[2]}")
    print("independent renderer (PDFium, no system fonts):", "FAIL" if bad else "every character visible")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
