"""Check the veraPDF 1.28.2 machine verdict for both synthetic PDF/A controls."""
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

cli, folder = sys.argv[1], Path(sys.argv[2])
for stem, expected in (("archive-candidate", True), ("archive-negative", False)):
    run = subprocess.run([cli, "--flavour", "2b", "--format", "xml", str(folder / (stem + ".pdf"))],
                         stdout=subprocess.PIPE, check=False)
    (folder / (stem + ".xml")).write_bytes(run.stdout)
    root = ET.fromstring(run.stdout)
    reports = root.findall(".//validationReport")
    if len(reports) != 1:
        raise ValueError(f"{stem}: missing or ambiguous validation verdict")
    report = reports[0]
    details = report.find("details")
    if (report.get("jobEndStatus") != "normal" or report.get("profileName") != "PDF/A-2B validation profile"
            or report.get("isCompliant") != str(expected).lower() or details is None
            or (int(details.attrib["failedRules"]) == 0) != expected
            or (int(details.attrib["failedChecks"]) == 0) != expected):
        raise ValueError(f"{stem}: unexpected conformance result")
    print(f"{stem}: {report.attrib['statement']}")
