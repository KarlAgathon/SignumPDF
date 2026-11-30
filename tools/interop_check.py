#!/usr/bin/env python3
"""Opens files written by Signum's engine tests with independent software and reports the result.

Usage: python3 tools/interop_check.py <dir with engine outputs (build/test-output)>
Checks: python-docx / openpyxl read the DOCX/XLSX; LibreOffice converts DOCX/XLSX to PDF headlessly;
poppler (pdftotext/pdfinfo) opens every PDF; the redacted PDF contains no secret anywhere (qpdf --qdf).
"""
import os, subprocess, sys, tempfile, shutil

d = sys.argv[1]
ok = True
def res(name, good, info=""):
    global ok
    ok &= bool(good)
    print(("PASS " if good else "FAIL ") + name + ((" – " + info) if info else ""))

def run(cmd):
    p = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
    return p.returncode, p.stdout + p.stderr

for f in sorted(os.listdir(d)):
    p = os.path.join(d, f)
    if f.endswith(".pdf"):
        rc, out = run(["pdfinfo", p]); pages = [l for l in out.splitlines() if l.startswith("Pages:")]
        rc2, txt = run(["pdftotext", "-layout", p, "-"])
        res(f"poppler opens {f}", rc == 0 and rc2 == 0, (pages[0] if pages else "") + f", {len(txt.split())} words")
if os.path.exists(os.path.join(d, "recon.docx")):
    import docx
    doc = docx.Document(os.path.join(d, "recon.docx"))
    t = "\n".join(p.text for p in doc.paragraphs)
    res("python-docx reads recon.docx", "Quarterly Report Heading" in t, f"{len(doc.paragraphs)} paragraphs")
if os.path.exists(os.path.join(d, "table.xlsx")):
    import openpyxl
    wb = openpyxl.load_workbook(os.path.join(d, "table.xlsx"))
    ws = wb.worksheets[0]
    vals = [[c.value for c in r] for r in ws.iter_rows()]
    flat = [v for r in vals for v in r if v is not None]
    res("openpyxl reads table.xlsx", "Rent" in flat and 950.5 in flat and 1200 in flat, str(vals[:4]))
soffice = shutil.which("soffice") or shutil.which("libreoffice")
if soffice:
    tmp = tempfile.mkdtemp()
    for f in ("recon.docx", "table.xlsx"):
        src = os.path.join(d, f)
        if not os.path.exists(src): continue
        rc, out = run([soffice, "--headless", "--convert-to", "pdf", "--outdir", tmp, src])
        pdf = os.path.join(tmp, f.rsplit(".", 1)[0] + ".pdf")
        rc2, txt = run(["pdftotext", pdf, "-"]) if os.path.exists(pdf) else (1, "")
        res(f"LibreOffice opens and renders {f}", os.path.exists(pdf) and len(txt.strip()) > 0, f"{len(txt.split())} words")
else:
    print("SKIP LibreOffice not installed")
red = os.path.join(d, "redacted.pdf")
if os.path.exists(red) and shutil.which("qpdf"):
    tmp = tempfile.mktemp(suffix=".pdf")
    run(["qpdf", "--qdf", "--object-streams=disable", red, tmp])
    raw = open(tmp, "rb").read()
    res("redacted.pdf: secret absent from all uncompressed objects (qpdf --qdf)", b"TOPSECRET" not in raw)
print("RESULT:", "PASS" if ok else "FAIL")
sys.exit(0 if ok else 1)
