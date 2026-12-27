# Signum PDF

A free PDF app for Android phones and tablets: read, edit, sign, fill in and scan documents. Everything works on the phone itself.
No ads, no account, no tracking. Your documents stay on the phone unless you share them.

- Android 8.0 and newer, 64-bit phones (arm64) and a separate file for older 32-bit phones
- 18 languages
- The newest version: [Releases](https://github.com/KarlAgathon/SignumPDF/releases/latest)

The internet is used only for: checking for updates, downloading a language pack for translation when you ask for it, pages you open yourself, and the optional cloud AI summary if you set it up with your own key (Signum asks before sending any text).

## Install on the phone

1. Download the file `SIGNUM-PDF-v…-STABLE.apk` from the newest release on the phone.
2. Open it. If Android asks, allow installing from this app (browser or file manager).
3. Already have Signum? Install the new file over it. **Do not uninstall the old one first**, otherwise saved signatures and drafts are gone.

## Support

Signum PDF is free and stays free. If you like, you can support the developer with a voluntary tip of 3, 5 or 10 euros (the coffee cup on the first screen). It unlocks nothing extra.

## Build

Requirements: JDK 17, Android SDK 35 (build-tools 35+), Gradle 8.9.

```
gradle testReleaseUnitTest          # engine tests on real PDFs and Office fixtures (Robolectric)
gradle assembleRelease              # signed with the SIGNUM key if provided, otherwise debug-signed
gradle assembleDebug assembleDebugAndroidTest   # on-device smoke tests (DeviceSmokeTest)
```

Release signing reads `app/signum-release.p12` (PKCS12, alias `signum`) and the password from the environment
variable `SIGNUM_KEY_PASSWORD`. In GitHub Actions these come from the secrets `SIGNUM_KEYSTORE_B64` and
`SIGNUM_KEY_PASSWORD`; the keystore file is written only during the build and deleted afterwards. Keystores
(`*.p12`, `*.jks`, `*.keystore`) are git-ignored and never committed.

Keep an offline backup of the keystore and its password: without it no update of the installed app is possible.

## CI

`.github/workflows/build.yml` runs on every push: engine tests, release build, lint, apksigner verification,
SHA-256, permission check (fails if `INTERNET` is requested), then an Android 14 emulator job with on-device
tests (real PdfRenderer, ML Kit OCR, Android print spooler) and real screenshots, plus a smoke test of the signed
release APK. Evidence is pushed to the branch `ci-evidence/<branch>`. A GitHub Release is created only for a
`v*` tag when all of that passed and the APK is verified as signed with the SIGNUM key.

`tools/` contains the scripts that produced the Office fixtures (python-docx, openpyxl + LibreOffice,
python-pptx) and `interop_check.py`, which opens Signum's outputs with LibreOffice, python-docx, openpyxl,
poppler and qpdf.
