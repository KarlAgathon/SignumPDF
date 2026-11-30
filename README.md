# Signum PDF

Offline-first Android PDF editor (phone and tablet). Kotlin · Jetpack Compose · PdfBox-Android · Android Print Framework · ML Kit (bundled, offline OCR).

Build reports, install steps and the feature matrix are in `docs/` and `BUILD_AND_TEST_REPORT.txt`.

```
gradle assembleRelease          # needs Android SDK 35, JDK 17, Gradle 8.9
gradle testReleaseUnitTest      # JVM + Robolectric engine tests on generated PDFs
```
Signing: CI writes `app/release.keystore` from the secrets `LEAD_KEYSTORE_B64` / `LEAD_KEY_PASSWORD` (alias `lead`, override with `LEAD_KEY_ALIAS`). The keystore is never committed.
