#!/usr/bin/env python3
"""
Builds synthetic Unicode regression PDFs that use NON-EMBEDDED fonts, the case where a viewer has to substitute a
font. Adobe Acrobat ships large substitution fonts; PDFium (Android PdfRenderer) only has small built-in fonts for
the standard 14 names, which lack characters such as č, ć and đ, so the glyphs can disappear.

All text is synthetic (no personal data). Usage: make_unicode_fixtures.py OUT_DIR
Writes:
  U1_type1_differences.pdf  Helvetica (Type1, not embedded) with /Differences: Č č Ć ć Đ đ Š š Ž ž
  U2_truetype_arial.pdf     Arial (TrueType, not embedded), WinAnsi + /Differences
  U3_type0_identity.pdf     ArialMT (Type0/CIDFontType2, not embedded), Identity-H with ToUnicode; Latin + Cyrillic
  U4_form_ap_helvetica.pdf  AcroForm text fields whose appearance streams use not-embedded Helvetica + /Differences
  U5_form_no_ap.pdf         AcroForm text fields with /V but no appearance stream, DA /Helv, NeedAppearances true
"""
import sys, os, zlib

LINE_LATIN = "Ana Čović, Ćatić, Đurić, Šarić, Žužić – čćđšž ČĆĐŠŽ"
LINE_CYR = "Ђорђе Ћирић, Љиљана Његић, Џони – ђћљњџчшж"

# one-byte codes for the characters outside WinAnsi (and the WinAnsi ones by glyph name, for clarity)
DIFF = [(0xC0, "Ccaron"), (0xC1, "ccaron"), (0xC2, "Cacute"), (0xC3, "cacute"), (0xC4, "Dcroat"), (0xC5, "dcroat"),
        (0xC6, "Scaron"), (0xC7, "scaron"), (0xC8, "Zcaron"), (0xC9, "zcaron"), (0xCA, "endash")]
UNI_TO_CODE = {"Č": 0xC0, "č": 0xC1, "Ć": 0xC2, "ć": 0xC3, "Đ": 0xC4, "đ": 0xC5, "Š": 0xC6, "š": 0xC7,
               "Ž": 0xC8, "ž": 0xC9, "–": 0xCA}


def enc1(s):
    out = bytearray()
    for ch in s:
        if ch in UNI_TO_CODE:
            out.append(UNI_TO_CODE[ch])
        elif ord(ch) < 128:
            out.append(ord(ch))
        else:
            raise ValueError(ch)
    return bytes(out)


def pdf_str(b):
    return b"(" + b.replace(b"\\", b"\\\\").replace(b"(", b"\\(").replace(b")", b"\\)") + b")"


def utf16(s):
    return b"<FEFF" + s.encode("utf-16-be").hex().upper().encode() + b">"


class Pdf:
    def __init__(self):
        self.objs = []

    def add(self, body):
        self.objs.append(body)
        return len(self.objs)

    def stream(self, dict_body, data, compress=True):
        if compress:
            data = zlib.compress(data)
            dict_body = dict_body + b" /Filter /FlateDecode"
        return self.add(b"<< " + dict_body + b" /Length %d >>\nstream\n" % len(data) + data + b"\nendstream")

    def write(self, path, root):
        out = bytearray(b"%PDF-1.7\n%\xe2\xe3\xcf\xd3\n")
        offs = []
        for i, o in enumerate(self.objs, 1):
            offs.append(len(out))
            out += b"%d 0 obj\n" % i + o + b"\nendobj\n"
        x = len(out)
        out += b"xref\n0 %d\n0000000000 65535 f \n" % (len(self.objs) + 1)
        for o in offs:
            out += b"%010d 00000 n \n" % o
        out += b"trailer\n<< /Size %d /Root %d 0 R /Info << /Producer (SIGNUM synthetic fixture) >> >>\nstartxref\n%d\n%%%%EOF\n" % (len(self.objs) + 1, root, x)
        open(path, "wb").write(out)


def diff_array():
    return b"[" + b" ".join(b"%d /%s" % (c, n.encode()) for c, n in DIFF) + b"]"


def page_doc(path, font_obj_builder, content_builder):
    p = Pdf()
    font = font_obj_builder(p)
    content = content_builder()
    c = p.stream(b"", content)
    pages_id = len(p.objs) + 2
    page = p.add(b"<< /Type /Page /Parent %d 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 %d 0 R >> >> /Contents %d 0 R >>" % (pages_id, font, c))
    pages = p.add(b"<< /Type /Pages /Kids [%d 0 R] /Count 1 >>" % page)
    assert pages == pages_id
    root = p.add(b"<< /Type /Catalog /Pages %d 0 R >>" % pages)
    p.write(path, root)


def simple_text(lines):
    b = b"BT /F1 16 Tf 50 760 Td 22 TL\n"
    for ln in lines:
        b += pdf_str(enc1(ln)) + b" Tj T*\n"
    return b + b"ET\n"


def u1(path):
    page_doc(path, lambda p: p.add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding << /Type /Encoding /BaseEncoding /WinAnsiEncoding /Differences " + diff_array() + b" >> >>"),
             lambda: simple_text(["U1 Type1 Helvetica (not embedded)", LINE_LATIN]))


def u2(path):
    def font(p):
        fd = p.add(b"<< /Type /FontDescriptor /FontName /Arial /Flags 32 /FontBBox [-665 -325 2000 1006] /ItalicAngle 0 /Ascent 905 /Descent -212 /CapHeight 716 /StemV 80 >>")
        widths = b"[" + b" ".join(b"600" for _ in range(32, 256)) + b"]"
        return p.add(b"<< /Type /Font /Subtype /TrueType /BaseFont /Arial /FirstChar 32 /LastChar 255 /Widths " + widths +
                     b" /FontDescriptor %d 0 R /Encoding << /Type /Encoding /BaseEncoding /WinAnsiEncoding /Differences " % fd + diff_array() + b" >> >>")
    page_doc(path, font, lambda: simple_text(["U2 TrueType Arial (not embedded)", LINE_LATIN]))


def u3(path):
    text = ["U3 Type0 ArialMT Identity-H (not embedded)", LINE_LATIN, LINE_CYR]
    chars = sorted({ch for ln in text for ch in ln})
    cid = {ch: 3 + i for i, ch in enumerate(chars)}  # arbitrary CIDs: only ToUnicode tells what they are

    def font(p):
        cmap = ["/CIDInit /ProcSet findresource begin 12 dict begin begincmap /CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def",
                "/CMapName /Adobe-Identity-UCS def /CMapType 2 def 1 begincodespacerange <0000> <FFFF> endcodespacerange",
                "%d beginbfchar" % len(chars)]
        cmap += ["<%04X> <%s>" % (cid[ch], ch.encode("utf-16-be").hex().upper()) for ch in chars]
        cmap += ["endbfchar endcmap CMapName currentdict /CMap defineresource pop end end"]
        tu = p.stream(b"", "\n".join(cmap).encode())
        fd = p.add(b"<< /Type /FontDescriptor /FontName /ArialMT /Flags 32 /FontBBox [-665 -325 2000 1006] /ItalicAngle 0 /Ascent 905 /Descent -212 /CapHeight 716 /StemV 80 >>")
        desc = p.add(b"<< /Type /Font /Subtype /CIDFontType2 /BaseFont /ArialMT /CIDSystemInfo << /Registry (Adobe) /Ordering (Identity) /Supplement 0 >> /FontDescriptor %d 0 R /DW 600 >>" % fd)
        return p.add(b"<< /Type /Font /Subtype /Type0 /BaseFont /ArialMT /Encoding /Identity-H /DescendantFonts [%d 0 R] /ToUnicode %d 0 R >>" % (desc, tu))

    def content():
        b = b"BT /F1 16 Tf 50 760 Td 22 TL\n"
        for ln in text:
            b += b"<" + "".join("%04X" % cid[ch] for ch in ln).encode() + b"> Tj T*\n"
        return b + b"ET\n"
    page_doc(path, font, content)


FIELDS = [("hr_name", "Ana Čović"), ("hr_city", "Čakovec"), ("bs_name", "Amina Ćatić"), ("bs_name2", "Đorđe Čengić")]


def form_doc(path, with_ap):
    p = Pdf()
    helv = p.add(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding << /Type /Encoding /BaseEncoding /WinAnsiEncoding /Differences " + diff_array() + b" >> >>")
    label = p.stream(b"", b"BT /F1 14 Tf 50 790 Td " + pdf_str(enc1("U4/U5 AcroForm fields (Helvetica not embedded)")) + b" Tj ET\n")
    widgets = []
    pages_id_placeholder = None
    y = 720
    for name, value in FIELDS:
        rect = b"[50 %d 545 %d]" % (y, y + 26)
        ap = b""
        if with_ap:
            s = p.stream(b"/Type /XObject /Subtype /Form /BBox [0 0 495 26] /Resources << /Font << /Helv %d 0 R >> >>" % helv,
                         b"/Tx BMC q BT /Helv 14 Tf 0 g 4 8 Td " + pdf_str(enc1(value)) + b" Tj ET Q EMC\n")
            ap = b" /AP << /N %d 0 R >>" % s
        widgets.append((name, value, rect, ap))
        y -= 50
    first_widget = len(p.objs) + 1
    page_id = first_widget + len(widgets)
    ids = []
    for name, value, rect, ap in widgets:
        ids.append(p.add(b"<< /Type /Annot /Subtype /Widget /FT /Tx /T (" + name.encode() + b") /V " + utf16(value) +
                         b" /DA (/Helv 14 Tf 0 g) /F 4 /Rect " + rect + b" /P %d 0 R" % page_id + ap + b" >>"))
    pages_id = page_id + 1
    page = p.add(b"<< /Type /Page /Parent %d 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 %d 0 R >> >> /Contents %d 0 R /Annots [%s] >>"
                 % (pages_id, helv, label, b" ".join(b"%d 0 R" % i for i in ids)))
    assert page == page_id
    pages = p.add(b"<< /Type /Pages /Kids [%d 0 R] /Count 1 >>" % page)
    need = b"false" if with_ap else b"true"
    root = p.add(b"<< /Type /Catalog /Pages %d 0 R /AcroForm << /Fields [%s] /DA (/Helv 0 Tf 0 g) /DR << /Font << /Helv %d 0 R >> >> /NeedAppearances %s >> >>"
                 % (pages, b" ".join(b"%d 0 R" % i for i in ids), helv, need))
    p.write(path, root)


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    os.makedirs(out, exist_ok=True)
    u1(os.path.join(out, "U1_type1_differences.pdf"))
    u2(os.path.join(out, "U2_truetype_arial.pdf"))
    u3(os.path.join(out, "U3_type0_identity.pdf"))
    form_doc(os.path.join(out, "U4_form_ap_helvetica.pdf"), True)
    form_doc(os.path.join(out, "U5_form_no_ap.pdf"), False)
    print("written to", out)
