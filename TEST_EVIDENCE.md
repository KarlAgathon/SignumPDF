# SIGNUM 1.2.2 – test evidence

## Local (phone session, no Android SDK available here)
- Pure Kotlin unit tests compiled with the Kotlin 2.0.21 compiler from the Gradle distribution and run with JUnit 4.13.2:
  `SmartFillTest` (11), `ZoomAnchorTest` (7), `CenteredZoomTest` (3), `DoubleTapAnchorTest` (1), `ScanAdjustTest` (5)
  → **OK (34 tests)** (incl. TextEditMathTest, ShapeMathTest) after fixing three matching bugs they found (first name vs full name, German genitive forms,
  "Ich willige … ein").
- `python3 tools/check_localization.py` → all 5 locales pass.

## CI run 163 (47587382266, commit 95aa4ad)
- build: success – compile, all unit/engine tests, localization, signed release APK (SIGNUM certificate verified).
- emulator: 36 of 37 instrumented tests passed (new scan preview, scanner chooser, document menu, filters incl.);
  upgrades from 1.1.1–1.1.7 and 1.2.0 OK; release smoke OK.
- 1 failure: `InteractionTest.f_selectionHitsTheTouchedLineAfterZoom` double-tapped at (300, 400) and then touched
  the first line, assuming the old top-left zoom. With the new anchored double tap the first line correctly scrolls
  out of view. Test changed to double-tap on the first line (commit after 95aa4ad); needs one more CI run.

## CI (GitHub Actions, one consolidated run)
See the run linked in HANDOFF.md: build, unit/engine tests (incl. the tests above), localization, signed release
APK, emulator instrumentation (DeviceSmokeTest, InteractionTest, Release111Test updated for the new scan preview,
scanner chooser and document menu), upgrade from 1.1.1–1.1.7 and 1.2.0, release smoke.

## Not executed (owner on real phones)
Pinch/double-tap feel on 3–4 phones, 54-page PDF, TalkBack, real scanned forms with Smart Fill.
