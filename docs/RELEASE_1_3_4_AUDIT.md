# SIGNUM PDF 1.3.4 design and scanner review

The baseline is published 1.3.3, source commit `f3064cd`. The two ZIPs contain concept references. The photographs supplied in chat show the scanner in use.

| Area | Baseline | Work in 1.3.4 |
| --- | --- | --- |
| Theme and Home | Existing theme tokens, adaptive labels, navigation, recents and actual version in `SignumTheme`, `Components.kt` and `HomeScreen`. | Reused the shared controls and colors. |
| Settings | Category rows and a silent Updates badge are present in `SettingsScreen`. The highlighted row can be near the system bar. | Scroll farther to reveal the row and retain the category list position when leaving a subsection. |
| Update check | `SmartUpdate.checkWith` validates the manifest, throttles automatic checks and preserves confirmed availability when offline. It has no durable last-success timestamp or installed notes. | Record successful checks, localize the stored timestamp and show notes only for the offered or matching installed build. |
| Update download and installation | The signed APK is checked in `UpdateRules`, with native confirmation through `PackageInstaller`. Session and version were only tracked in memory. | Distinguish download, verification, staging, confirmation and verified completion. Persist the target and session. Reconcile outcomes against the installed package version. Android controls confirmation and installation. |
| PDF editor | `WorkspaceBar` already has the primary toolbar and contextual actions. `DocumentMenu` supplies shortcuts and grouped actions. | Existing controls already cover the proposed main actions. Retained the same routes. |
| Draw and markup | `DrawPanel` already includes the pen, marker, brush, preview, opacity, and persistent choices. The eraser belongs to the editor toolbar. | Thickness selectors show the stroke and have spoken labels. Done uses the primary style. |
| Signature library | `SignatureLibraryScreen` already uses protected storage, five creation paths, and neutral preview surfaces. | Place saved signatures above creation buttons. Give previews a full-width surface and keep the exported bitmap transparent. |
| Files, Tools and preview | `FilesScreen` already displays date and size and suppresses numeric folder metadata. `ToolsScreen` and `ScanPreviewUi` use the established tool controls and flows. | Reused the existing navigation and actions. |
| Scanner | `CameraScan` shows a stable outline. The final crop in `ScanScreen` previously detected corners independently. On fabric and puzzle pieces, previews could disagree with the outline. | Cross-check the still image with the stable outline in the shared viewport. Use consistent color transitions during full-resolution refinement and retain a narrower margin on cards. A four-corner crop cannot fully flatten a curled sheet. Keep the original available for corrections. |
| Other routes | Print, conversion, reader, profile, lock, backup, permissions, and system dialogs were reviewed for shared components and app entry points. | Changes are confined to the screens and flows above. |

The Android tests use synthetic documents and a mocked update manifest. The supplied personal documents are used as visual references and are excluded from test artifacts.
