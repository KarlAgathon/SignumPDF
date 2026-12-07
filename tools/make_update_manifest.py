#!/usr/bin/env python3
"""Writes stable.json for the public update repo (KarlAgathon/SignumPDF-updates) from a SIGNED, APPROVED release APK.

usage: make_update_manifest.py APK VERSION_CODE VERSION_NAME NOTES_DIR OUT_JSON
NOTES_DIR holds <lang>.txt release notes (en required). The APK must be the Stable build the owner approved;
a TEST build is never published. The app checks: https, channel, package, SHA-256, size, signing certificate,
versionCode strictly greater than the installed one — then Android asks the user to confirm the install.
"""
import hashlib, json, os, sys, datetime

apk, code, name, notes_dir, out = sys.argv[1:6]
CERT = "c62672aa3282d152ccdc62426bce3e01822f7ed0a68ce8ee831bf7baf600929b"  # SIGNUM release key (BuildConfig.RELEASE_CERT_SHA256)
data = open(apk, "rb").read()
notes = {f[:-4]: open(os.path.join(notes_dir, f), encoding="utf-8").read().strip() for f in sorted(os.listdir(notes_dir)) if f.endswith(".txt")}
assert "en" in notes, "English notes required"
manifest = {
    "channel": "stable",
    "packageName": "io.github.karlagathon.signumpdf",
    "versionCode": int(code),
    "versionName": name,
    "apkUrl": f"https://github.com/KarlAgathon/SignumPDF-updates/releases/download/v{name}/SIGNUM-PDF-v{name}.apk",
    "sha256": hashlib.sha256(data).hexdigest(),
    "sizeBytes": len(data),
    "certSha256": CERT,
    "minSdk": 26,
    "published": datetime.date.today().isoformat(),
    "notes": notes,
}
open(out, "w", encoding="utf-8").write(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
print(json.dumps({k: manifest[k] for k in ("versionCode", "versionName", "sha256", "sizeBytes")}))
