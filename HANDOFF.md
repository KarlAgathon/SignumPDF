# HANDOFF – SIGNUM 1.2.2

Branch: release-1.2.2-smart-workflow · version 1.2.2 (code 18) · tag v1.2.2 builds the signed Stable release.

Done in this batch (phone session, no local Android SDK available – compile and tests run in CI only):
- Pinch zoom anchored at the finger midpoint: `ui/workspace/ZoomAnchor.kt` (math + `ZoomGeo` bridge to
  LazyListState/ScrollState), gesture in `WorkspaceScreen.kt` (document box pointerInput).
- No white flashes while zooming: `PageRenderer.cachedClosest`, coalesced renders in `PageView.kt`.
- Scan preview redesign: `ui/scan/ScanPreviewUi.kt` (floating tools, bottom bar, categorized panel),
  `ScanScreen.kt` (main preview, Filters & Enhance dialog, panel wiring). Existing actions reused, none duplicated.
- Unit tests: `app/src/test/.../ZoomAnchorTest.kt`. Instrumented: `Release111Test` g/h updated for the new UI.
- CI: 1.2.0 upgrade baseline downloaded for every ref (tags included); emulator checks it for every version after 1.2.0.

Not done / next:
- Remaining Development Pack V2 sections (Smart Fill SF01–SF24, personal data, image editor, …) are NOT part of
  this release; continue from this branch on the laptop.
- Device pinch test (54-page PDF) and frame measurements: owner on 3–4 phones.
- 1.2.3 scanner calibration waits for owner samples.
- main is still 1.1.1 + manual-only CI; merge this branch into main with "[skip ci]" in the merge commit message.
- CI budget: tag run = build (~18 min) + emulator (~29 min). Manual dispatch on main = quick APK only.
