# SIGNUM 1.2.2 – requirements status

Legend: **done** = implemented in this release · **existing** = was already in the app, reused · **partial** = works with
the limitation noted · **deferred** = agreed for 1.2.3 (scanner calibration) · **not done** = missing.
"Verified" below means unit tests / emulator tests in CI run for this commit (see TEST_EVIDENCE.md); real-phone
checks are done by the owner.

## 23 sections (01_RELEASE_1.2.2.md)
| # | Section | Status | Where |
|---|---|---|---|
| 01 | Scanner core (capture, edges, dewarp) | existing; tuning **deferred 1.2.3** | scan/*, ui/scan/CameraScan.kt |
| 02 | Scanner selection | **done** – two cards, original logo, new outline icons, plain texts, no third-party logo | ui/scan/ScanScreen.kt, ScanPreviewUi.kt `ScannerCard`, res/drawable/ic_scanner_*.xml |
| 03 | Scan modes | existing (Document, Book, Card, Whiteboard, Business, continuous); passport/licence modes **deferred 1.2.3** | ScanKind |
| 04 | Camera quick settings | existing controls audited; new camera capabilities **deferred 1.2.3** | CameraScan.kt |
| 05 | Filters | **done (UI)** – existing filters + Brightness/Contrast (-100..100), Reset/Cancel/Apply, apply to all on request; filter quality **deferred 1.2.3** | ScanScreen.kt filter dialog, scan/ScanAdjust.kt |
| 06 | Post-scan preview | **done** – document-first preview, Share/Save/+Scan, three-dot tools, Edit/Enhance/Manage/Export panel | ScanScreen.kt, ScanPreviewUi.kt |
| 07 | Contextual floating tools / document menu | **done** – grouped Document options panel (3 groups, adaptive grid); object tools appear only on selection (existing) | DocumentMenu.kt, WorkspaceScreen.kt |
| 08 | Fill & Sign | **done** – Text, Signature, Date, Stamp, Rectangle, Circle existing; graphical Tick ✓ / Cross ✗ added | WorkspaceScreen.kt `placeMark` |
| 09 | Smart Fill | **done / partial** – see SF table | pdf/SmartFill.kt, ui/workspace/SmartFillDialog.kt |
| 10 | My personal data | **done** – 11 fields, legacy rows kept, Keystore-encrypted file, app-lock gate (fingerprint/face/PIN via existing lock), delete all, unreadable file kept aside | data/MyData.kt, ui/settings/ProfileScreen.kt |
| 11 | Signatures | existing vault/library (saved, draw, import); used by Smart Fill only via separate confirmation | sign/*, Dlg.SignatureSpot |
| 12 | Image editor | **done** – inserted pictures: move, resize, rotate, layer order, delete (existing) + Replace, Flip H/V, Opacity (new); pictures inside the PDF: move, resize, delete (existing) + Replace, Flip H/V, Opacity 75/50/25 % written into the PDF content (new) | DocActions.kt `flipImage`, `replaceImage`, `editNativeImage`; PdfEngine.transformImage |
| 13 | Annotation | existing (pen, highlight, underline, strike, note, text, eraser, shapes, palette, undo/redo) | WorkspaceScreen.kt |
| 14 | ID / passport | existing ID card front/back on A4; passport/licence presets **deferred 1.2.3** | ScanEnhance.idCardPage |
| 15 | Image to PDF | existing (ConvertScreen); format support unchanged | ui/tools/ConvertScreen.kt |
| 16 | Organize PDF | existing (reorder, duplicate, extract, rotate, delete, thumbnails) | ui/tools/PagesScreen.kt |
| 17 | Compression | existing three levels (lossless / balanced / strong) with result size | PdfTools CompressLevel |
| 18 | Default PDF app | **done** – Settings entry opens Android's own default-app settings with an explanation; never silent | ui/settings/SettingsScreen.kt |
| 19 | Security / privacy | existing (password, permanent redaction, sanitize); new features are offline, no network | – |
| 20 | Global design | **done** for all new screens (black / matte gold #C6A66B, 48 dp targets, no glow) | – |
| 21 | Localization | **done** – every new string in EN, BS, HR, DE, SR (Cyrillic); automated parity check passes. Native-speaker review of the new texts still recommended | res/values*/strings.xml |
| 22 | Technical audit | pinch + double-tap zoom anchored (ZoomAnchor), no white page flashes (cached bitmap fallback, coalesced renders) | ZoomAnchor.kt, PageRenderer.kt, PageView.kt |
| 23 | Release gate | see TEST_EVIDENCE.md; versionCode 19, versionName 1.2.2, original SIGNUM certificate | app/build.gradle.kts |

## Smart Fill contract SF01–SF24
| Case | Status | Evidence |
|---|---|---|
| SF01 native form fields | done – filled by name, read-only skipped | SmartFillTest.nativeFieldsWinAndKeepValues |
| SF02 flat text PDF | done – labels + free space as target | SmartFillTest.flatTextLabelsGetTargetsRightOfLabel |
| SF03 scanned form | done – local OCR (Latin; Cyrillic when the Cyrillic OCR option is on) | SmartFillTest.ocrSource |
| SF04 all locales independent of UI | done – EN/DE/BS/HR/SR synonyms | SmartFillTest.multilingualSynonyms |
| SF05 mixed language + Cyrillic | done | multilingualSynonyms |
| SF06 ambiguous / third-party | done – "Name" alone unresolved, spouse/child/witness excluded | ambiguityAndThirdParties |
| SF07 prefilled unchanged | done – existing text kept unless explicitly selected; confirmation states how many replace text | prefilledIsNotSuggested |
| SF08 missed / false field | done – exclude per row, change meaning, Add field manually | UI |
| SF09 edit value and type after apply | done – inserted values are normal text objects (edit, retype) | existing edit model |
| SF10 drag/resize/rotate/font/colour/delete | done – existing object tools | existing edit model |
| SF11 zoom/pan/rotation/reorder | done – values stored in page coordinates | existing model |
| SF12 undo/redo item and batch | done – batch is one history step; each item has its own later steps | Session.setOverlays |
| SF13 signature never silent | done – signatures excluded from batch, own button + signature picker | SmartFillTest (native signature not suggested) |
| SF14 cancel without change | done – nothing written before Apply | UI |
| SF15 editable copy / flatten warning | existing – objects stay editable until save; existing "keep signatures editable" setting | Settings |
| SF16 original unchanged | existing – edits live in the session draft until Save as | Session |
| SF17 offline, no sensitive logs | done – no network, no values logged | code review |
| SF18 long names / Unicode / overflow | done – text shrinks to 7 pt, never cut, overflow reported | valuesFromPersonalData |
| SF19 TalkBack / small screen | done – every control labelled, 48 dp targets, list scrolls on small screens; TalkBack not tested on a device | UI |
| SF20 malformed / encrypted / read-only / signed | done – password documents are opened first; read-only: only form fields; digitally signed: warning; analysis errors shown, no crash | UI |
| SF21 process death / rotation | done – rotation keeps the review (activity handles configuration changes); values are inserted once on Apply, so nothing is duplicated after a restart | UI |
| SF22 counts and next/previous | done | UI |
| SF23 no automatic consent | done | consentIsNeverSuggested |
| SF24 fixed native widget overlay fallback | done – each form field row can be switched to "write as text on the page" in the field's box; the field stays empty, so no duplicate value | SmartFillTest.nativeFieldCarriesItsBox |
