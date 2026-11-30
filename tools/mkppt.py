import sys, io
from pptx import Presentation
from pptx.util import Inches, Pt
from pptx.dml.color import RGBColor
from PIL import Image
out=sys.argv[1]
p = Presentation()
s = p.slides.add_slide(p.slide_layouts[0]); s.shapes.title.text = "Signum Slide Title"; s.placeholders[1].text = "Subtitle placeholder text"
s2 = p.slides.add_slide(p.slide_layouts[1]); s2.shapes.title.text = "Agenda Points"
tf = s2.placeholders[1].text_frame; tf.text = "First bullet point"; tf.add_paragraph().text = "Second bullet point"
tb = s2.shapes.add_textbox(Inches(5), Inches(6), Inches(4), Inches(1)); r = tb.text_frame.paragraphs[0].add_run(); r.text = "Free text box čćž"; r.font.size = Pt(20); r.font.bold = True
img = Image.new("RGB", (200,100), (200,50,50)); b = io.BytesIO(); img.save(b, "PNG"); b.seek(0)
s3 = p.slides.add_slide(p.slide_layouts[6]); s3.shapes.add_picture(b, Inches(1), Inches(1), Inches(4))
sh = s3.shapes.add_shape(1, Inches(6), Inches(1), Inches(2), Inches(1)); sh.fill.solid(); sh.fill.fore_color.rgb = RGBColor(0x20,0x60,0xA0); sh.text = "Shape text"
p.save(f"{out}/sample.pptx")
