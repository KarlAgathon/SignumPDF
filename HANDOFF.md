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
