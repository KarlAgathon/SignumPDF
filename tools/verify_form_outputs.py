#!/usr/bin/env python3
"""Independent-reader check (pypdf) of the form outputs written by FormEngineTest (1.2.3 items 12, 19, 23).
form-filled.pdf: real /V values and radio /AS states; form-edited.pdf: removed field gone from /Fields and /Annots,
no orphan widget, the other widgets intact."""
import sys, os
from pypdf import PdfReader

sys.stdout.reconfigure(encoding="utf-8")

d = sys.argv[1] if len(sys.argv) > 1 else "app/build/test-output"
errors = []

def fields(r):
    return {k: v for k, v in (r.get_fields() or {}).items()}

f = PdfReader(os.path.join(d, "form-filled.pdf"))
fl = fields(f)
def val(n): return fl.get(n, {}).get("/V")
if val("first_name") != "Ana": errors.append(f"first_name {val('first_name')!r}")
if val("last_name") != "Ćosić": errors.append(f"last_name {val('last_name')!r}")
if str(val("contact")) != "/Phone": errors.append(f"contact {val('contact')!r}")
if str(val("scan")) != "/Yes": errors.append(f"scan {val('scan')!r}")
if val("notes") != "Line one\nLine two": errors.append(f"notes {val('notes')!r}")
states = []
for a in f.pages[0].get("/Annots", []):
    a = a.get_object()
    p = a.get("/Parent")
    if p is not None and p.get_object().get("/T") == "contact":
        states.append(str(a.get("/AS")))
if states != ["/Off", "/Phone", "/Off"]: errors.append(f"radio /AS {states}")

e = PdfReader(os.path.join(d, "form-edited.pdf"))
el = fields(e)
if "notes" in el: errors.append("notes still in /Fields")
names_on_pages = set()
for pg in e.pages:
    for a in pg.get("/Annots", []):
        a = a.get_object()
        if a.get("/Subtype") != "/Widget": continue
        t = a.get("/T") or (a.get("/Parent").get_object().get("/T") if a.get("/Parent") else None)
        if t is None: errors.append("orphan widget without a field")
        names_on_pages.add(t)
if "notes" in names_on_pages: errors.append("notes widget still on a page")
contact = [str(a.get_object().get("/AS")) for a in e.pages[0].get("/Annots", []) if a.get_object().get("/Parent") is not None and a.get_object()["/Parent"].get_object().get("/T") == "contact"]
if len(contact) != 2: errors.append(f"contact group should keep 2 options, has {len(contact)}")
for n in ("first_name", "email", "country", "doc_type", "comments", "confirm"):
    if n not in el: errors.append(f"{n} lost")

print("form-filled.pdf:", {k: str(val(k)) for k in ("first_name", "last_name", "contact", "scan")})
print("form-edited.pdf fields:", len(el))
if errors:
    print("ERRORS:\n  " + "\n  ".join(errors)); sys.exit(1)
print("independent reader (pypdf): form values and structure OK")
