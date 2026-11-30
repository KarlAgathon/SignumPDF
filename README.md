# Signum PDF

Offline-first PDF editor for Android phones and tablets. Kotlin · Jetpack Compose · PdfBox-Android ·
Android Print Framework · ML Kit text recognition (bundled model, offline). No ads, no accounts, no tracking,
no network permission.

- Package: `io.github.karlagathon.signumpdf` · version 1.0.0 (versionCode 1)
- Android 8.0+ (minSdk 26), target SDK 35
- Universal APK: arm64-v8a, armeabi-v7a, x86, x86_64

Feature matrix, test evidence and known limitations: `BUILD_AND_TEST_REPORT.txt` and `RELEASE_NOTES.txt`.

## Install on the phone

1. Download `SIGNUM-PDF-v1.0.0-STABLE.apk` from the GitHub release on the phone.
2. Open it from the Downloads notification or a file manager. If Android asks, allow installing from that
   app (browser / file manager) – you can turn that permission off again afterwards.
3. Install and open Signum PDF.

Updates must be signed with the same SIGNUM key and keep the package name; otherwise Android refuses the update.
Never uninstall to "fix" a signature conflict without checking first: uninstalling deletes the app's saved
signatures and drafts.

## First test (about 10 minutes)

1. Home → **Open** a PDF → check scrolling, zoom, search.
2. **Edit** → tap a line of existing text → change it → Replace. Save As → open the copy in another PDF app and
   check the old text is gone and the new text is searchable.
3. **Sign** → Import your transparent PNG signature → place, move, resize → Save As. Check there is no white box.
4. Home → **Print** → pick a PDF → the Android print dialog opens directly. Choose your printer (or Save as PDF).
   Then print from inside an open, edited document (Print uses the current edited version).
5. **Share** from the document actions (swipe the bottom handle up).
6. Try **OCR** on a scanned PDF, **Smart Read** on a long text PDF, Convert a DOCX, and switch Dark/Light in Settings.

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
