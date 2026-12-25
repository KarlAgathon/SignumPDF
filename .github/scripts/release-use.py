"""The released (minified) form: update from the last Stable, every class accepted by Android, then used by hand like a person would."""
import re, subprocess, sys, time
from pathlib import Path
from xml.etree import ElementTree
out, old, new = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
P = "io.github.karlagathon.signumpdf"; bad = []; log = open(out / "result.txt", "a")
def say(t): print(t, flush=True); log.write(t + "\n"); log.flush()
def adb(*a, t=240, b=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=t); return r.stdout if b else (r.stdout + r.stderr).decode(errors="replace")
def sh(*a, t=240): return adb("shell", *a, t=t)
def check(name, ok, more=""):
    say(("ok    " if ok else "FAIL  ") + name + (" " + more if more else ""));  bad.append(name) if not ok else None
def nodes():
    for _ in range(4):
        sh("uiautomator", "dump", "/sdcard/u.xml")
        try: return list(ElementTree.fromstring(sh("cat", "/sdcard/u.xml")).iter("node"))
        except ElementTree.ParseError: time.sleep(2)
    return []
def words(n): return {x.strip() for k in ("text", "content-desc") for x in n.get(k, "").splitlines() if x.strip()}
def seen(): return {w for n in nodes() for w in words(n)}
def tap(*labels):
    ns = nodes()
    for l in labels:
        for n in reversed(ns):
            if l in words(n):
                a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds"))); sh("input", "tap", str((a + c) // 2), str((b + d) // 2)); time.sleep(2.5); return l
    return None
def pic(n): (out / "screenshots" / f"rel_{n}.png").write_bytes(adb("exec-out", "screencap", "-p", b=True))
def alive(name): check(name, bool(sh("pidof", P).strip()))
def start(): sh("am", "start", "-W", "-n", P + "/.MainActivity"); time.sleep(6)
def through():
    for k in range(14):
        s = seen()
        if {"Home", "Tools", "Files", "Settings"} <= s and {"Open", "Scan"} <= s and not {"Skip", "Not now", "Later"} & s: return True
        if "Continue without protection" in s: tap("None")
        if not tap("Continue", "Skip", "Not now", "Later", "Skip for now", "Done", "OK", "Close", "Allow later", "Next"): say("   at: " + ", ".join(sorted(s))[:300]); pic(f"first_{k}"); sh("input", "keyevent", "4"); time.sleep(2)
        if not sh("pidof", P).strip(): start()
    return False
check("install 1.5.7", "Success" in adb("install", "-r", old, t=600)); sh("logcat", "-c")
start(); check("first start of 1.5.7", through()); pic("old_home")
check("update in place", "Success" in adb("install", "-r", new, t=600)); check("version", "versionName=" + re.search(r'versionName *=? *"([^"]+)"', open("app/build.gradle.kts").read()).group(1) in sh("dumpsys", "package", P))
sh("logcat", "-c"); r = sh("cmd", "package", "compile", "-m", "verify", "-f", P, t=900); say("   verify: " + r.strip()[:80])
v = [l for l in sh("logcat", "-d").splitlines() if re.search(r"VerifyError|Verifier rejected|[Vv]erification error|soft failure|hard failure|failed lock verification", l)]
(out / "verify.txt").write_text("\n".join(v)); check("every class accepted", not any("signumpdf" in l and not "lock verification" in l for l in v), f"({len(v)} notes)")
sh("pm", "grant", P, "android.permission.CAMERA"); start(); check("start after the update", through()); pic("home")
for t in ("Tools", "Files", "Home"): check(t, bool(tap(t))); pic(t.lower()); alive("alive in " + t)
tap("Files"); check("Sort", bool(tap("Sort"))); check("sort bar", {"Newest", "When", "Type"} <= seen()); pic("sort"); tap("Close"); tap("Home")
check("Settings", bool(tap("Settings"))); tap("Scanning"); check("scan settings", {"Main scanner", "ID card", "Book"} <= seen()); pic("settings"); tap("ID card"); check("no careful way any more", not {"Careful", "Fast"} & seen()); pic("card_way")
for _ in range(3): sh("input", "keyevent", "4"); time.sleep(1.5)
start(); through(); check("Scan", bool(tap("Scan"))); time.sleep(3); s = seen(); check("What are you scanning?", "What are you scanning?" in s); pic("kinds")
tap("Scan"); time.sleep(12); s = seen(); check("camera", bool({"Gallery", "Pages"} & s), ", ".join(sorted(s))[:160]); pic("camera"); alive("alive in the camera")
tap("Automatic"); time.sleep(2)
for k in range(12):
    if "Done" in seen(): break
    n = [n for n in nodes() if n.get("content-desc") in ("Scan", "Take picture", "Capture") and n.get("clickable") == "true"]
    if n: a, b, c, d = map(int, re.findall(r"\d+", n[-1].get("bounds"))); sh("input", "tap", str((a + c) // 2), str((b + d) // 2))
    time.sleep(6)
check("a page was taken", "Done" in seen()); pic("taken"); tap("Done"); time.sleep(6); s = seen(); check("scan preview", {"Filter", "Crop"} <= s); pic("preview"); alive("alive in the preview")
l = sh("logcat", "-d"); (out / "failures.txt").write_text("\n".join(x for x in l.splitlines() if re.search("FATAL|AndroidRuntime|signumpdf.*(died|crash)|OutOfMemory|VerifyError", x))[:6000]); check("no crash", "FATAL EXCEPTION" not in l)
for w, m in (("land", "1"), ("port", "0")):
    sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", m); time.sleep(4); pic("turned_" + w); alive("alive turned " + w)
say("failed: " + (", ".join(bad) or "nothing")); sys.exit(1 if bad else 0)
