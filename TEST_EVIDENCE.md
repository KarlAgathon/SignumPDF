# SIGNUM 1.2.4 evidence (run 200, commit b2b09ba, laptop runner)

| Gate | Result |
|---|---|
| Unit / engine tests (incl. Unicode124Test, SigExtractTest, Scan124Test) | PASS |
| Independent PDFium check, no system fonts (tools/verify_unicode_outputs.py) | every character visible in all SIGNUM outputs; unfixed U1/U3 still show the defect (check is sensitive) |
| pypdf form reader check | PASS |
| Lint | 0 errors |
| Emulator API 34 | 45 / 46 – the one failure is Release111Test.g ("Failed to inject touch input", emulator input flake; same code passed in run 199) |
| Android PdfRenderer on the emulator (Release124UnicodeTest a) | U1 8/21, U2 14/21, U3 47/54 characters blank without SIGNUM's fallback; 0 blank in SIGNUM's view; owner fixture 0/61 |
| Toolbar labels, 18 locales × 320/360 dp × font 1.0/1.3 | 0 mid-word breaks (run 193 found 4 in ru/bg, fixed) |
| Drawn signature → library | real RGBA PNG, transparent corners, strokes kept |
| Upgrade 1.2.3 (run 191 TEST build) → 1.2.4 | OK, plus all older baselines |
| Performance (emulator) | 120 pages open 945 ms, jump through all 1743 ms; cold start 1.2.3 ≈1.08–1.16 s vs 1.2.4 ≈1.02–1.13 s, PSS ≈33 MB both |
| APK | `C:\SIGNUM-builds\run-200\SIGNUM-PDF-v1.2.4-TEST.apk`, SHA-256 0f375c2b686006cb0de3b70002b81b979d7a05c6d6edd63658bb2dc5eef053a7 |

# SIGNUM 1.2.3 – Mandatory Completion evidence (run 191, commit 0827877, laptop runner)

| Gate | Result |
|---|---|
| Build + unit tests (release) | PASS |
| Lint | 0 errors, 340 warnings (`build/LINT_SUMMARY.txt`) |
| Independent form reader (pypdf) | PASS – filled: first_name Ana, last_name Ćosić, contact /Phone, scan /Yes; edited form 22 fields, no orphans |
| Emulator (API 34, x86_64) instrumented | **OK (43 tests)** incl. Release123FormTest a–e, Release123PerfTest, InteractionTest, Release111Test |
| Upgrade 1.1.1–1.1.7, 1.2.0, 1.2.2 → 1.2.3 | PASS (data kept, same SIGNUM key) |
| Performance (emulator, synthetic 120 pages) | open 923 ms, first page 1094 ms, all 120 pages reached, PSS 337→338 MB during scroll, back after close |
| Cold start 1.2.2 vs 1.2.3 (same emulator, 3×) | 1.2.2: 1638/1157/1156 ms, PSS ≈31 MB · 1.2.3: 1102/1208/1096 ms, PSS ≈34 MB |
| APK | `C:\SIGNUM-builds\run-191\SIGNUM-PDF-v1.2.3-TEST.apk` (TEST – not Stable) |
| Screenshots | 43 language list, 44 profile empty, 54 settings bottom, 60 field keyboard, 61 dropdown, 62 edit form, 63 precision pad (`ci-evidence/release-1.2.3`, `C:\SIGNUM-evidence\run-191`) |

Runs 185–190 failed only in the form device tests. Run 187 had a laptop network drop. The other failures were in the
tests: the virtual test clock was not advanced while polling, so a tap stayed pending (double-tap timeout) or two taps
became a double tap. Run 190 debug logs proved it; fixed in the test. Real bug found and fixed on the way: after
Duplicate in Edit Form the selection could still point at the original field (Delete would remove the original).

Not covered by CI (needs owner / device): real phone and tablet, TalkBack, real scanner samples, native-speaker
language review, update channel.

# 1.2.3 candidate – test evidence

Run 178 on the laptop self-hosted runner (Windows 10, no GitHub minutes):
https://github.com/KarlAgathon/SignumPDF/actions/runs/47629182867 – artifact `signum-pdf-178`
(SIGNUM-PDF-v1.2.3-TEST.apk, versionCode 21).

- Build job: **passed** – 173 unit/engine tests passed, 0 failed (incl. ScanCalibrationTest 6/6, ScanCoreTest,
  SmartFillTest with the 1.2.3 context labels, 18-language parity test), localization check for 18 languages,
  synthetic PDF/A positive/negative controls (veraPDF 1.28.2), release assembled, one signer, pinned SIGNUM
  certificate c62672aa…929b, scanner ABI / 16 KB ELF alignment check.
- Emulator job: **not run** – the laptop has no hypervisor for the Android emulator yet (Windows Hypervisor
  Platform off, emulator driver not installed). Device tests, screenshots and upgrade checks
  (1.1.1–1.1.7, 1.2.0, 1.2.2 → 1.2.3) are therefore still open.
- Real phone / tablet: not tested (owner).
- Scanner: synthetic benchmark only (docs/scanner-benchmark/MANIFEST.md); owner samples pending.

# SIGNUM 1.2.2 – test evidence

## Local (phone session, no Android SDK available here)
- Pure Kotlin unit tests compiled with the Kotlin 2.0.21 compiler from the Gradle distribution and run with JUnit 4.13.2:
  `SmartFillTest` (13), `ZoomAnchorTest` (7), `CenteredZoomTest` (3), `DoubleTapAnchorTest` (1), `ScanAdjustTest` (5)
  → **OK (36 tests)** (incl. TextEditMathTest, ShapeMathTest) after fixing three matching bugs they found (first name vs full name, German genitive forms,
  "Ich willige … ein").
- `python3 tools/check_localization.py` → all 5 locales pass.

## FINAL – CI run 168 (47601494146, commit b119731) – all release gates passed
- build: success – compile, all unit/engine tests (incl. SmartFillTest, ZoomAnchorTest, TextEditMathTest,
  ShapeMathTest, ScanAdjustTest), localization (5 locales), PDF/A controls, signed release APK:
  versionCode 20, versionName 1.2.2, one signer = original SIGNUM certificate, zipalign, scanner ABI.
- emulator: success – all instrumented tests (DeviceSmokeTest, InteractionTest incl. on-page text editing and
  anchored double tap, Release111Test incl. new scan preview, scanner chooser, document menu, filters),
  upgrades from 1.1.1, 1.1.2, 1.1.3, 1.1.4, 1.1.5, 1.1.6, 1.1.7 and 1.2.0 OK, release smoke (offline scanner,
  first-run language) OK – "emulator checks failed=0".
- evidence job (publishing screenshots to a branch, not a gate) was not started: GitHub reported the Actions
  spending limit reached. The APK artifact signum-pdf-168 was already uploaded.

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

## Run 181 (laptop runner, emulator API 34 x86_64, WHPX enabled)
- https://github.com/KarlAgathon/SignumPDF/actions/runs/47646874040 — artifact `signum-pdf-181` (SIGNUM-PDF-v1.2.3-TEST.apk, TEST label, not Stable).
- Build + 173 unit/engine tests: PASS. Signature: single SIGNUM certificate.
- Instrumented device tests (DeviceSmokeTest, InteractionTest, Release111Test): PASS.
- Upgrade in place with data kept: 1.1.1, 1.1.2, 1.1.3, 1.1.4, 1.1.5, 1.1.6, 1.1.7, 1.2.0, 1.2.2 → 1.2.3: all OK.
- Release APK smoke: cold start, ACTION_VIEW via MediaStore, first-run language prompt: PASS (`emulator checks failed=0`).
- Job marked failed only because the emulator screenshot artifact could not be uploaded (GitHub artifact storage quota full); test results above come from the job log.
- Still open: real-phone test, scanner owner samples, native language review.
