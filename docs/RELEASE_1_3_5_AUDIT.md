# SIGNUM PDF 1.3.5 acceptance review

Baseline `9eecb5b` (1.3.4 · build 38). Reviewed all four briefs and their reference images against the current branch.

| Area | Baseline assessment | Candidate changes |
| --- | --- | --- |
| Reader | `ReaderScreen` supports scrolling, swipe, two-page spreads, flip, brightness and page persistence. In scrolling, width was fixed to the viewport. The reduced-motion preference displayed a message, while layer positioning still used the page flip path. | Separate scale from navigation, fit pages from the measured viewport and rescale the first visible page offset. Manual swipe and book modes explain their full-page fit. Reduced motion uses ordinary swipe. |
| Enhancement | `ScanScreen` already has presets, recipe persistence, crop, rotate, brightness, contrast, strength and batch application. Tapping some presets committed immediately. | Preview before applying, compare the same crop and rotation, restore the entry recipe on reset, and show how many pages can share the adjustment. Preserve each page's original and geometry. |
| Recognition | `OcrEngine` has bundled on-device Latin OCR. `CameraScan` and `ScanScreen` already have passport and ID processing. Suggestions were missing. | In the SIGNUM preview, combine document geometry with checked passport MRZ fields or specific card headings and supporting fields. Store only whether a suggestion was reviewed in the draft. The OCR strings stay in memory during recognition. |
| Backup | `ProfileScreen` and `Backup` already handle password protection, import and compatible backups. The Backup route repeated its title and did not clearly exclude saved files. | Separate Create and Restore actions and disclose data excluded from the archive. |
| Diagnostics | `DiagnosticsScreen` already has metric cards, local recording and report controls. Only reports respected the range selector. | Dashboard metrics and report share the same record selection. Empty error counts are shown as unavailable. |
| Default PDF app | `DefaultPdfSection` already distinguishes SIGNUM, another handler, and the Android chooser and refreshes on resume. | Remove duplicate title. Keep Android as the authority over the choice. |
| About | `SettingsScreen` displays build and licence details. | Use the installed app icon and package metadata. Put technical details behind a row and surface the bundled model notices. |
| Convert | `ConvertScreen` already supports 11 routes, with conversion limits described. | Keep every route and explanation in a responsive grid with format icons. Account for the navigation bar before laying out scrolling content. |
| Security | PIN, biometrics, privacy mode and retention already work. The cleanup action ran immediately and the old text omitted update traffic. | Confirm cache cleanup, retain saved documents and drafts, keep the configured relock value when disabled, and describe network activity. |
| My signatures | Signature library, certificate management and authentication already exist. | Use matching rows and retain the existing protection switch. |
| Update row | The badge and silent route already work. The row could appear partly below the viewport. | Bring the end of the Settings list into view so both Updates and About are visible when space permits. |

Bank-card recognition needs reliable evidence and a broader local fixture set. Geometry alone is unsuitable. Mesh dewarping, crease removal and added sharpening/upscaling controls need measured visual and performance evidence. The candidate uses the existing capture, rendering, encryption and update engines.

The synthetic checks cover checked passport structure, a damaged check digit, card labels and negative cases, viewport scale, and preview-before-commit. Real-device checks still need the owner's Samsung, including mixed or faint scans, orientation and page position, independent reader controls, continuous capture latency and the grouped settings at large font size. Public activation follows the handoff's physical-test requirement.
