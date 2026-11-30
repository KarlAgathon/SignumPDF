import sys, io
from docx import Document
from docx.shared import Pt, RGBColor, Inches
from openpyxl import Workbook
from openpyxl.styles import Font
from pptx import Presentation
from pptx.util import Inches as PI, Pt as PPt
from PIL import Image, ImageDraw
import datetime
out = sys.argv[1]

img = Image.new("RGB", (240, 120), (40, 90, 160)); ImageDraw.Draw(img).rectangle([20,20,220,100], outline=(255,255,255), width=4)
buf = io.BytesIO(); img.save(buf, "PNG"); buf.seek(0)

d = Document()
d.add_heading("Signum Fixture Report", 0)
d.add_heading("Section One Überblick", level=1)
p = d.add_paragraph("Plain paragraph with "); r = p.add_run("bold text"); r.bold = True
p.add_run(" and "); r = p.add_run("italic text"); r.italic = True; p.add_run(". Diacritics: čćšđž ÄÖÜß.")
r = d.add_paragraph().add_run("Red twelve point line"); r.font.size = Pt(12); r.font.color.rgb = RGBColor(0xC0, 0, 0)
d.add_paragraph("First bullet item", style="List Bullet")
d.add_paragraph("Second bullet item", style="List Bullet")
d.add_paragraph("Numbered one", style="List Number")
d.add_paragraph("Numbered two", style="List Number")
t = d.add_table(rows=3, cols=3); t.style = "Table Grid"
for i in range(3):
    for j in range(3): t.cell(i, j).text = f"R{i+1}C{j+1}"
d.add_picture(buf, width=Inches(2))
d.add_page_break()
d.add_heading("Second Page Heading", level=1)
d.add_paragraph(" ".join(["Long wrapping paragraph text number %d." % i for i in range(60)]))
d.save(f"{out}/sample.docx")

wb = Workbook(); ws = wb.active; ws.title = "Budget"
ws.append(["Item", "Amount", "Date"]); [setattr(c, "font", Font(bold=True)) for c in ws[1]]
ws.append(["Rent", 950.5, datetime.date(2026, 1, 15)])
ws.append(["Insurance", 120, datetime.date(2026, 2, 1)])
ws.append(["Total", "=B2+B3", None])
ws["B4"].value = "=B2+B3"
ws2 = wb.create_sheet("Notes"); ws2["A1"] = "Second sheet čćž"; ws2["C5"] = 42
for r in range(6, 90): ws2.cell(row=r, column=1, value=f"Row {r}")
wb.save(f"{out}/sample.xlsx")
# cached values for the formula: let LibreOffice recalc on save
