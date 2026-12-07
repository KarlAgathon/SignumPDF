"""Open the installed, minified APK's offline scanner through the actual onboarding screens."""
import re
import subprocess
import sys
import time
from pathlib import Path
from xml.etree import ElementTree

output = Path(sys.argv[1])
package = "io.github.karlagathon.signumpdf"


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], timeout=20).decode()


def elements():
    shell("uiautomator", "dump", "/sdcard/signum-scanner.xml")
    data = shell("cat", "/sdcard/signum-scanner.xml")
    return list(ElementTree.fromstring(data).iter("node"))


def labels_for(node):
    return {part.strip() for key in ("text", "content-desc")
            for part in node.get(key, "").splitlines() if part.strip()}


def tap(nodes, label):
    for node in nodes:
        if label not in labels_for(node):
            continue
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))
        return True
    return False


shell("pm", "grant", package, "android.permission.CAMERA")
shell("cmd", "connectivity", "airplane-mode", "enable")
try:
    selected = False
    for attempt in range(24):
        nodes = elements()
        labels = {label for node in nodes for label in labels_for(node)}
        if selected and {"Book", "Document", "Auto"} & labels and "Whiteboard" in labels:
            (output / "screenshots/120_release_internal_offline.png").write_bytes(
                subprocess.check_output(["adb", "exec-out", "screencap", "-p"]))
            print("Release OpenCV initialized offline and the camera controls opened.")
            break
        if "SIGNUM Scanner" in labels:
            (output / "screenshots/120_release_scanner_chooser.png").write_bytes(
                subprocess.check_output(["adb", "exec-out", "screencap", "-p"]))
            selected = tap(nodes, "SIGNUM Scanner")
        elif "Skip" in labels and "Next" in labels:
            # next update: the first-start introduction (Open, Scan, Sign)
            tap(nodes, "Skip")
        elif "Single Scan" in labels and "Continuous Scan" in labels:
            selected = True
            (output / "screenshots/121_release_scan_mode.png").write_bytes(
                subprocess.check_output(["adb", "exec-out", "screencap", "-p"]))
            tap(nodes, "Single Scan")
        elif "Language" in labels:
            tap(nodes, "Continue")
        elif "Permissions" in labels:
            tap(nodes, "Done")
        elif "Local diagnostics" in labels:
            tap(nodes, "Not now")
        elif "None" in labels:
            shell("input", "keyevent", "4")
        elif not selected:
            tap(nodes, "Scan")
        time.sleep(1)
    else:
        (output / "scanner-last-screen.xml").write_text(shell("cat", "/sdcard/signum-scanner.xml"))
        raise RuntimeError("Release did not reach the offline camera")
finally:
    shell("cmd", "connectivity", "airplane-mode", "disable")
