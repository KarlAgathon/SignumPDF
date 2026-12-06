# HANDOFF – SIGNUM 1.2.2 (final)

Branch: release-1.2.2-smart-workflow · version 1.2.2 (code 20).
Status per requirement: REQUIREMENTS_STATUS.md · tests: TEST_EVIDENCE.md.

This release (on top of the tested 511626c baseline):
- Scanner chooser redesign (icons, simple texts), brightness/contrast, double-tap zoom anchored,
  My personal data (11 fields, encrypted, lock), Smart Fill (detect → review → apply, SF table), grouped
  Document options panel, Tick/Cross marks, picture Replace/Flip/Opacity (also inside the PDF), default PDF app
  setting, inline text editing with smart edit zoom and Match original font (TE01–TE15), Shapes & symbols
  panel and symbol properties (S01–S10), optional Smart Fill on tap with context menu (addendum tests 1–16).

Next:
- 1.2.3 scanner calibration (owner samples, local laptop build).
- Release tag: this session cannot push git tags. If a GitHub Release is wanted, push tag v1.2.2 from the laptop
  (costs one full CI run) – the APK from the CI run of this commit is the same signed build.
- main is still 1.1.1 + manual-only CI; merge with "[skip ci]" in the merge message.

## Final state (06.12.2026)
- Verified candidate: CI run 168 (47601494146), commit b119731, artifact `signum-pdf-168`
  (SIGNUM-PDF-v1.2.2-TEST.apk – "TEST" only because the STABLE file name is given on tag builds; same signed build).
  https://github.com/KarlAgathon/SignumPDF/actions/runs/47601494146
- GitHub Actions minutes are used up (evidence job refused by the spending limit). No more cloud builds until the
  monthly reset or a self-hosted runner on the laptop.
- Not yet: git tag v1.2.2 / GitHub Release (this session cannot push tags), merge into main ("[skip ci]"),
  real-phone checks (gestures, keyboard, TalkBack, Smart Fill on real forms).
