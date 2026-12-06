# SIGNUM 1.2.2 – test evidence

## Local (phone session, no Android SDK available here)
- Pure Kotlin unit tests compiled with the Kotlin 2.0.21 compiler from the Gradle distribution and run with JUnit 4.13.2:
  `SmartFillTest` (10), `ZoomAnchorTest` (7), `CenteredZoomTest` (3), `DoubleTapAnchorTest` (1), `ScanAdjustTest` (5)
  → **OK (26 tests)** after fixing three matching bugs they found (first name vs full name, German genitive forms,
  "Ich willige … ein").
- `python3 tools/check_localization.py` → all 5 locales pass.

## CI (GitHub Actions, one consolidated run)
See the run linked in HANDOFF.md: build, unit/engine tests (incl. the tests above), localization, signed release
APK, emulator instrumentation (DeviceSmokeTest, InteractionTest, Release111Test updated for the new scan preview,
scanner chooser and document menu), upgrade from 1.1.1–1.1.7 and 1.2.0, release smoke.

## Not executed (owner on real phones)
Pinch/double-tap feel on 3–4 phones, 54-page PDF, TalkBack, real scanned forms with Smart Fill.
