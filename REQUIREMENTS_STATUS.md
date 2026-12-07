# SIGNUM 1.2.5 – owner's "next update" list (07.12.2026), status per item

Order agreed with the owner: the easier items first and finished; the heavy ones last, after a limit estimate.

| # | Item | Status | Where / evidence |
|---|------|--------|------------------|
| 1 | Home: Open, Scan, Sign, Print; 2 x 2 without favourites, one row with favourites | DONE | ui/home/HomeScreen.kt; device test a2 |
| 2 | Bottom navigation Home, Tools, Files, Settings; no Edit on Home | DONE | HomeScreen BottomNav; a2 |
| 3 | Recents resume on the last page; remove / clear never deletes; no "Delete from Device" | DONE | Prefs.pagePosition, Session.finish |
| 4 | Tools in 5 groups + search; Home search finds tools | DONE | ui/home/ToolsScreen.kt |
| 5 | Files (folders) | EXISTING (1.1.x) | ui/home/FilesScreen.kt |
| 6 | Favourites row (star in Recents / Files / document), scrolls, unlimited | DONE | FavoritesStrip, doc_favorite |
| 7 | Document bar Edit, Sign, Save, Share, More (bigger icons) | DONE | WorkspaceBar.kt; device test b2 |
| 8 | Edit replaces the bar with the editing tools | EXISTING | showEditingTools |
| 9 | Smart Save: Save changes / Save as new copy | DONE | Dlg.Save |
| 10 | PDF fills the screen in landscape; same page after turning | DONE | WorkspaceScreen baseWidth (landscape) |
| 11 | Reading mode: scroll, page by page, two pages; original / sepia / night; brightness; full screen; remembers | DONE (without the page-turn animation) | ui/read/ReaderScreen.kt |
| 12 | Search highlights the hit; recovery | EXISTING (1.1.x / 1.2.x) | b3 device test, drafts recovery |
| 13 | Check before sending + smaller copy for large files | DONE | DocActions.checkFields / shareChecked |
| 14 | Document versions | NEXT UPDATE (owner: last, limit) | – |
| 15 | Scan and add a page into an open PDF | DONE | More › Scan and add a page |
| 16 | Date / signature suggestions | EXISTING (1.1.x) | DateHints, signature spot |
| 17 | Scan format on the start screen, last used, kept for the session, groups Pages / Documents (1:1) | DONE | ScanLayoutChip on the mode screen |
| 18–20 | Shaking hands: tolerance, 3-shot burst (sharpest kept), no 3-2-1, vibration, shutter never blocked | DONE | scan/SteadyGate.kt, NextUpdateTest |
| 21 | Glare hint, light offer when dark | DONE | CameraScan |
| 22 | Big short camera texts | DONE | CameraScan hint |
| 23 | ID card: "Turn the card over", back captured by itself | DONE | CameraScan, PageTurnCapture |
| 24 | Curved book: split, flatten, remove fingers | PARTLY (split existed); flatten + fingers NEXT UPDATE | – |
| 25 | Filters: shadow / strong light evened out, no photocopier look; Auto | DONE | OpenCvScanner.paperOf, ScanFilter.DOCUMENT_CLEAN / AUTO |
| 26–27 | Review screen: page + 4 tools; filter only by tapping the Filter button, big previews, apply to all pages | DONE | ScanScreen filter sheet |
| 28–29 | Continue, Share, Save, Export, Done; Done asks to save | DONE | ScanBottomBar |
| 30 | One tap on the page = full screen, tap again = bars back | EXISTING | scan_full_preview |
| 31 | "A bit blurry – retake?" after the capture | DONE | softPages |
| 32 | No crop step when the edges are certain | EXISTING | manual crop only when unsure |
| 33 | Readable scan names | DONE | scan/ScanNames.kt |
| 34 | Signature found on a scan → offer to save (opt-in) | DONE | sign/SigDetect.kt |
| 35 | App-icon shortcuts Scan, Sign, Last document | DONE | MainActivity.publishShortcuts |
| 36 | Share images from Gallery / WhatsApp into SIGNUM → PDF | EXISTING | ACTION_SEND image/* |
| 37 | Easy view for older users | DONE | Settings › Appearance |
| 38 | First start: 3 short screens; tips once | DONE | ui/home/Intro.kt; Prefs.hiddenTips |
| 39 | Remember last choices (format, filter, reading mode) | DONE | Prefs.scanLastFilter, ReaderPrefs |
| 40 | Basic / Advanced | ONE INTERFACE (recommended to the owner; no switch built) | – |
| 41 | 1.2.4 scope + 18 languages | DONE (73 new texts, natural translations) | tools/check_localization.py |
| – | Empty fields on scanned paper forms | NEXT UPDATE (real PDF forms are checked now) | – |
| – | Realistic page-turn animation | NEXT UPDATE | – |

# SIGNUM 1.2.4 – Revised Master Update (revision 3), status per requirement

TEST build only until every gate passes. No licensing, Play, billing, PRO, trial or ads. Synthetic data only.
Owner decisions during the work (06./07.12.2026): Google document scanner removed (only the SIGNUM scanner);
more scan filters; page size / orientation incl. real-size ID card and passport.

| ID | Requirement | Status | Implementation | Tests / evidence | Limits / blockers |
|---|---|---|---|---|---|
| 07 | P0 Unicode / PDF fonts (release blocker) | IMPLEMENTED (device confirmation pending) | Root cause reproduced: PDFium (Android PdfRenderer) has only small built-in fonts for not-embedded fonts – Š Ž kept, č ć đ / Cyrillic dropped; Adobe substitutes with full fonts. `pdf/FontFallback.kt`: the view copy gives every not-embedded simple and CID font a matching DejaVu program (encoding + widths kept; CIDToGIDMap from ToUnicode); document never changed. `FormEngine.setText`: field font only when it is embedded and has every glyph, else embedded Unicode font (size/colour kept), choice fields too; fields without appearance (NeedAppearances) are drawn in the view copy; stale appearances without /Tx section are dropped (old value stayed visible under the new one); native edits write new non-ASCII characters with an embedded font; `TextShaping`: Arabic shaping + bidi visual order for all written text; ContentScanner operator index fix (T*). | `Unicode124Test` (owner fixture fill/save/reopen/extract, U1–U5 not-embedded fixtures, all 18 locale strings + NFD in a field, native edit), `tools/verify_unicode_outputs.py` (PDFium without system fonts: ink inside every character box; unfixed fixtures must still fail), `Release124UnicodeTest` a (platform renderer vs SIGNUM view on the emulator) | Original affected PDF not available – fixtures are synthetic; Adobe comparison and real phone by owner; Arabic inside long multi-line fields that wrap: wrapping happens after visual ordering; ToUnicode-less CID fonts without embedded program cannot be mapped (left unchanged) |
| 07b | Toolbar label „Uređivanje“ broke mid-word | IMPLEMENTED | `AdaptiveLabel`: font shrinks (14→11 sp) until the longest word fits, otherwise wraps only between words | `Release124UnicodeTest` b: 18 locales × 320/360 dp × font scale 1.0/1.3 | Tablet/landscape on device by owner |
| 01 | Signature editor, five sources | IMPLEMENTED | `ui/sign/SignatureCreate.kt`: Draw (vector strokes kept, width/colour/opacity/smoothing before and after, undo/redo, clear with confirmation, reset), Type (11 OFL handwriting fonts, coverage warning per font, weight only for variable fonts), Import (bounded ±2 px raster thickness), Scan, Extract; library: edit, duplicate, rename, default, delete with confirmation; legacy signatures kept | `Release124UnicodeTest` c (drawn → transparent PNG + strokes) | Visual signature only – not a digital signature (legal note shown) |
| 02 | Smart signature scan | IMPLEMENTED | camera/gallery → candidates → 4-corner region with perspective → `sign/SigExtract.kt` (background estimate, luminance+chroma ink score, noise-based soft alpha, ruled-line removal keeping crossing strokes, speck removal keeping dots, halo-free colour, tight crop) → original/result, white/dark/checker preview, cleanup, thickness, opacity, recolour, Restore/Erase brush with undo/redo → name → atomic save | `SigExtractTest` with known masks: black/white, blue/ruled, red/shadow, blue/yellow, thin, faint pencil, patterned card + printed text, dark paper, blank, RGBA corners, candidates (numbers in build/test-output/signature/METRICS.txt) | Real camera / ink samples by owner; overlapping same-colour patterns are flagged, not solved |
| 06 | Signature extraction from documents | IMPLEMENTED | same flow from a PDF page (rendered only for the selection) or image; printed-text overlap flagged (PRINTED_OVERLAP); quality issues require “Save anyway” | as 02 | Real ID/passport tests only with the owner's own documents on the phone |
| 03 | Scanner and filters | PARTIAL | Google scanner removed (owner); 7 new looks (Document colour, No shadow, High contrast, Receipt, Handwriting, Whiteboard, Photo) + strength; page layout A4/A3/A5/Letter/Legal/As scanned/ID card/Passport, orientation, margin, real size 1:1 | `Scan124Test`, existing scanner tests | Page-turn behaviour unchanged (removing and re-inserting a page captures it again on purpose – 1.2.2 decision); real camera tests by owner |
| 04 | Memory, performance, diagnostics | PARTIAL | onTrimMemory/onLowMemory release page and signature caches; content-free codes for unsupported PDF operations; report states sampled peak and whole-device battery | emulator perf (120 pages) | Same-device comparison against the 1.2.3 baseline (154.79 MiB avg PSS) only on the owner's phone |
| 05 | Test and release gates | PARTIAL | consolidated laptop CI: unit/engine, pypdf, PDFium Unicode check, PDF/A, lint 0 errors, emulator, upgrade from 1.2.3 build 191 | runs 192–198 | Device tests, Adobe comparison, native language review, owner approval |
# SIGNUM 1.2.3 – Mandatory Completion (owner decision 06.12.2026), original IDs 01–23

Build: TEST only (`SIGNUM-PDF-v1.2.3-TEST.apk`), never Stable before all gates. 1.2.3 is free: no ads, trial, paywall,
billing SDK or licence lock. Status: **IMPLEMENTED** / **PARTIAL** / **BLOCKED** / **DEFERRED** (17 only).
Evidence: laptop runner runs 182–191 (191: all gates green), branch `ci-evidence/release-1.2.3` (build/ + emulator/), copies in
`C:\SIGNUM-evidence\run-N`. Synthetic data only; owner reference screenshots are not committed.

| ID | Item | Status | Diff (commit / files) | Test | Screenshot | Blocker / limitation |
|---|---|---|---|---|---|---|
| 01 | Scanner calibration | PARTIAL | bbdcb62 (contrast gate, per-channel paper, ambiguous edges); 7d49714 `scan/CaptureCountdown.kt`, `ui/scan/CameraScan.kt` (3-2-1, reset on motion/edge loss, one capture) | ScanCalibrationTest, Release123CompletionTest (countdown) | – (camera not available on emulator) | Real scan samples and a real phone are needed for calibration and the Adobe Scan comparison; no quality claim without them |
| 02 | Bottom navigation | IMPLEMENTED | bbdcb62 – icons 24→31 dp (+30 %), bar 68→76 dp, labels/colours kept, targets ≥48 dp | InteractionTest (nav) | emulator home screenshots | Large font scale only checked on emulator |
| 03 | Smart Update | BLOCKED (code IMPLEMENTED) | 7d49714 `update/SmartUpdate.kt`, `update/UpdateUi.kt`, Manifest REQUEST_INSTALL_PACKAGES + UpdateInstallReceiver, `UPDATE_MANIFEST_URL`/`RELEASE_CERT_SHA256` | Release123CompletionTest (https only, sha256, cert pin, package, no downgrade, minSdk, stable channel) | – | **Owner:** authorised distribution endpoint (https manifest, no token in APK). Without it the updater stays off (`configured = false`), nothing is invented. Play flavour later uses Play updates |
| 04 | Profile & Smart Fill | IMPLEMENTED | 7d49714 `ui/settings/ProfileScreen.kt` (empty state icon + Add profile + privacy text, hint Skip/Don't show again), Settings opens Profile directly | upgrade checks 1.1.1–1.2.2 (data kept) | emulator profile screenshot | – |
| 05 | Document options & info | IMPLEMENTED | 7d49714 `io/DocLocation.kt`, WorkspaceDialogs Info rows (location, Open folder only where Android allows, Copy location, content URI fallback) | Release123CompletionTest (DocLocation) | – | Open folder depends on the file provider (cloud URIs show the fallback) |
| 06 | Unified dialog | IMPLEMENTED | `Components.kt` SignumDialog icon, `HelpTipHost`, `App.helpTip`, Settings › Reset help tips | unit + device tests use SignumDialog | 60–63 | Critical warnings never hideable |
| 07 | Floating draw panel | IMPLEMENTED | `ui/workspace/DrawPanel.kt`, WsState pen prefs + opacity, `rememberPen()` | InteractionTest (draw) | emulator draw screenshot | – |
| 08 | Smart Fill floating menu | IMPLEMENTED | `SmartFillDialog.kt` (panel, right side, inset, own rows, Custom text pinned), `WorkspacePanels.kt` | Release123FormTest | 61 | – |
| 09 | Professional localization | PARTIAL | 4bfad6d (107 new strings × 18), `docs/localization-review-1.2.3.md` | check_localization.py, parity unit test | – | **Native-speaker review** missing; automated parity is not proof of natural language |
| 10 | 18 languages | IMPLEMENTED | d41df9d…7964ca1, 9334b99, 724472b (all 18 with flags, Arabic = Saudi Arabia, sr = Cyrillic, RTL) | language dropdown device test (19 entries incl. system) | language list screenshot | Native review as in 09 |
| 11 | Code quality & architecture | PARTIAL | 5b89b1a (WorkspaceScreen split: method was over the ART compiler limit), FormEngine as one form model, lint errors 4→0 | lint gate, unit tests | – | Full audit: see `docs/audit-1.2.3.md`; no rewrite of working modules |
| 12 | Document safety & recovery | PARTIAL | form changes written to a new file and checked (`FormEngine.check`) before replacing the session draft; existing draft/recovery and Save as kept; XFA/signature warnings kept | FormEngineTest, pypdf `tools/verify_form_outputs.py` | – | Storage-full / URI revoke only reviewed in code, not provoked on a device |
| 13 | Performance & memory | PARTIAL | `Release123PerfTest`, perf_app in emulator-tests.sh, bounded caches | perf (120 pages, run 191: open 0.92 s, first page 1.09 s, all pages reached, PSS unchanged after scroll/close) | – | Emulator numbers only; thresholds to be agreed with owner after a real-phone baseline |
| 14 | Privacy & security | PARTIAL | BouncyCastle 1.80 (CVE-2025-8916), network only CloudAi (consent) + SmartUpdate (off without endpoint), receiver not exported | Release110Test network audit | – | See `docs/audit-1.2.3.md`; offline test on a real phone pending |
| 15 | Tablet & accessibility | PARTIAL | 840 dp readable widths, panels with adaptive height/scroll, content descriptions on new controls, RTL | emulator only | – | No physical tablet / TalkBack test |
| 16 | Stable release validation | PARTIAL | build.yml: lint gate (0 errors), form reader gate, Stable naming only when all gates pass, debug never Stable, laptop copies when artifact storage is full | runs 182–191 (191: all gates green) | – | Physical phone test, native review, owner approval; artifact quota full (deleting old artifacts needs owner approval) |
| 17 | Licence & Google Play | DEFERRED | – | – | – | Owner decision: 1.2.4 |
| 18 | Default PDF app | IMPLEMENTED | `SettingsScreen.kt` DefaultPdfSection near Updates/About, Android settings + instructions fallback, never forced | – | settings screenshot | WhatsApp/e-mail/browser hand-off only on a real phone |
| 19 | Smart Fill continuous mode | IMPLEMENTED | WorkspaceScreen `startSmartRun/runStep/nextField`, `FormPanels.kt` SmartFillRunPanel (Apply & Next, Skip, Custom text, Done), real /V values | Release123FormTest, FormEngineTest | 61 | Unknown fields → manual or skip, never guessed |
| 20 | Text & field interaction | IMPLEMENTED | onTap routing (explicit tool > field > text object > PDF text), FieldEditor with keyboard by field type, checkbox/radio toggle, ChoicePicker, read-only refused; original text selection menu unchanged | Release123FormTest a–e, InteractionTest | 60, 62 | Signature fields open the existing signature workflow |
| 21 | Boundary protection & precision | IMPLEMENTED | `PageBounds.kt` (move/resize/rotate stay on page, resize stops at largest fitting size), PrecisionPad 0.1/1/5 mm, ±1°, hold-repeat, paste/copy-to-pages fit check (shrink/skip) | Release123CompletionTest, InteractionTest pinch/drag | 63 | "Keep inside page: off" not added (not approved) |
| 22 | Workflow / Done | IMPLEMENTED | tap next field commits, tap outside commits, new tool ends previous, Done ends session, Back closes IME/panel first | Release123FormTest | – | Done is no longer needed between fields (tap the next field) |
| 23 | Advanced PDF & form editing | IMPLEMENTED | `pdf/FormEngine.kt` Edit Form: add/remove/move/resize/duplicate fields, radio groups, properties, unique names, no orphans | FormEngineTest, pypdf check (22 fields, no orphans) | 62, 63 | XFA, signed and permission-locked forms refused unchanged; widget removal does not remove drawn page graphics |

# SIGNUM 1.2.3 – requirements status (candidate, versionCode 21)

Baseline: 1.2.2 commit b119731 (run 168, versionCode 20). 1.2.3 branch `release-1.2.3`. Status per the master package:
**PASS** = implemented and covered by automated tests · **PARTIAL** = implemented, limitation noted ·
**BLOCKED** = needs owner samples, owner decision or a real device · **AUDIT** = checked, existing behaviour kept.
Evidence: unit/engine tests and emulator run on the laptop runner (TEST_EVIDENCE.md). Synthetic data only.

| # | Requirement | Status | Evidence / notes |
|---|---|---|---|
| 1 | Baseline | PASS | 1.2.2 = b119731 / vc 20; 1.2.3 = vc 21; signing key and data kept; upgrade checks from 1.1.1–1.1.7, 1.2.0 and the delivered 1.2.2 (run 168) |
| 2 | Scanner calibration | PARTIAL | reproduced owner observations synthetically; fixes below. Real-world rate BLOCKED (owner samples) |
| 3 | Edge detection | PARTIAL | ambiguous boundaries (stacked/overlapping sheets) → crop screen with suggestion on manual shots (`CropGeometry.ambiguous`, tests). White-on-white / distant sheet detection unchanged until samples |
| 4 | Image geometry | AUDIT | existing perspective correction; no curvature model added (no evidence to tune) |
| 5 | Exposure and colour | PASS (synthetic) | per-channel paper level: flash cast R-G 17.5→0.1, G-B 44→0 (benchmark.py, ScanCalibrationTest) |
| 6 | Filters | PASS (synthetic) | contrast gate: fold black 19–56 % → 0–7 %, low-light speckle 13–27 % → 1–4 %, pale rules kept, bold strokes filled; brightness/contrast/reset/apply unchanged |
| 7 | Capture regression | AUDIT | PageTurnCapture unchanged; existing duplicate/stability unit tests pass; no AutoScan/countdown added |
| 8 | Navigation | PASS | bottom bar icons 24 → 31 dp (+30 %), bar 68 → 76 dp, labels kept |
| 9 | Design consistency | AUDIT | no new colours/branding; new UI uses existing tokens |
| 10 | Dialogs and menus | AUDIT | Document Info rows use the shared scrollable SignumDialog |
| 11 | Smart Update | BLOCKED | SIGNUM has no updater (searched source); nothing added – owner decision needed |
| 12 | Profiles | AUDIT | unchanged (package: ask owner before material changes) |
| 13 | Smart Fill | PASS | unchanged from 1.2.2 (dedicated icon, dismissible, setting) |
| 14 | Context detection | PASS | Mitarbeiter:in / Datum / Geburtsdatum / Monat/Jahr / signature – new unit test |
| 15 | Continuous Smart Fill | BLOCKED | interaction details need owner confirmation (package) |
| 16 | Direct text editing | PASS | unchanged from 1.2.2 |
| 17 | Zoom and fonts | PASS | unchanged from 1.2.2 |
| 18 | PDF forms | AUDIT | unchanged; field/signature counts now shown in Document Info |
| 19 | Document Info | PASS | metadata, dates, version, page size, protection, field and signature counts, "Unknown" |
| 20 | Performance | PARTIAL | contrast gate uses 8-bit planes (3 × 12 MB at 12 MP); no device profiling yet |
| 21 | Tablet adaptation | PARTIAL | readable 840 dp width for list/form screens; workspace/scanner already adaptive; not tested on a tablet |
| 22 | Default PDF app | PASS | unchanged from 1.2.2 |
| 23 | Localization | PARTIAL | 18 UI languages, key/placeholder parity checked for all (check_localization.py, unit test); RTL via supportsRtl; **no native-speaker review** |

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
| 23 | Release gate | see TEST_EVIDENCE.md; versionCode 20, versionName 1.2.2, original SIGNUM certificate | app/build.gradle.kts |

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

## Text editing addendum TE01–TE15
| Case | Status | Where / note |
|---|---|---|
| TE01 tap text object → caret on page, no Properties | done – first tap selects (move/resize/rotate), second tap edits in place, caret at the tapped character | WorkspaceScreen onTap, WsState.startEditOverlay, TextEditMath.caretAt |
| TE02 edit Smart Fill text, move, resize, save/reopen | done – Smart Fill values are the same text objects | – |
| TE03 select all, cut/copy/paste, delete, multiline, IME | done – Android text field with native selection handles and toolbar (multi-line for text objects, one line for PDF text) | PageView NewTextEditor / NativeEditor |
| TE04 live font/size/colour/style, undo/redo, cancel | done – text objects: font, size (pt shown), colour, bold, italic, underline; one undo step per edit session; Cancel keeps the original | WorkspaceScreen toolbar |
| TE05 automatic edit zoom | done – only when glyphs are under 20 dp, to about 24 dp, max 4×, anchored at the text; restored on exit unless zoomed by hand | TextEditMath.editZoom, ZoomGeo.focus |
| TE06 pinch / pan while editing | done – pinch handler unchanged while editing | – |
| TE07 orientation, sizes, keyboard insets | done – existing IME padding and LazyList bring-into-view; not device-tested | – |
| TE08 exact embedded font | done – "Match original font" (default) uses the engine's native replacement | PdfEngine.replaceText |
| TE09 subset missing glyphs → fallback indicated | done – engine substitutes a similar font and the app says so after saving | edit_substituted_short |
| TE10 mixed styles / rotated text | existing engine behaviour – only the edited run changes; style controls only for single-run Unicode lines | canStyle |
| TE11 scanned / unsupported text | done – honest hint, scanned text covered, not claimed native | edit_scan_hint |
| TE12 restricted / signed PDFs | done – permissions respected; existing signature warning | Dlg.SigWarn |
| TE13 no hidden old text | existing – engine replaces operators and verifies by re-extraction | PdfEngine.replaceText |
| TE14 regression | CI run | TEST_EVIDENCE.md |
| TE15 five locales | done – all new labels in EN/DE/BS/HR/SR | strings.xml |

Not supported (honest): underline of text that is part of the PDF (only for text objects); exact pre-save prediction
of whether the original font has every new glyph (the result is reported after saving).

## Smart symbols & shape editor addendum S01–S10
| Case | Status | Where / note |
|---|---|---|
| S01 all shapes with icon + label, quick marks first | done – Shapes & symbols panel: Tick, Cross, Dot S/M/L, then Rectangle, Rounded, Ellipse, Circle, Triangle, Line, Arrow (vector icons) | SymbolsUi.kt ShapesPanel |
| S02 marks inserted where tapped at any zoom | done – existing placement in page points; mark stays selected | WorkspaceScreen place / placeMark |
| S03 stroke independent of size, saved | done – thickness 0.5–12 pt + thin/normal/thick + bold (thicker line); size 25–400 % | SymbolPanel |
| S04 rotate and flip persist | done – rotation 0–359°, flip H/V via rotation/point mirroring (saved with the existing rotation/points export) | ShapeMath, flipOverlay; ShapeMathTest |
| S05 colour / opacity; filled dots | done – palette + opacity; filled dots show size/colour/opacity, no stroke controls | SymbolPanel |
| S06 duplicate, delete, undo/redo, cancel/reset | done – Done = one history step, Cancel discards, Reset returns to opening values; duplicate/delete in the object toolbar | – |
| S07 export / print / reopen | existing export path for shapes and ink (rotation, alpha) | PdfEngine overlays |
| S08 regressions | CI run | TEST_EVIDENCE.md |
| S09 locales, small screens, accessibility | done – new labels in 5 languages, 48 dp tiles, adaptive 3–5 columns, scrollable panels | strings.xml |
| S10 protected PDFs | existing restrictions (canModify) apply to placing and editing | – |

## Smart Fill 2.0 addendum (context menu on tap) – tests 1–16
Smart Fill is strictly optional: it starts only from its own icon (edit toolbar) or "Fill document"; normal Add
text / Edit text are unchanged and never show suggestions; Settings › Saving › "Smart Fill suggestions" turns every
Smart Fill entry off. One tap after the icon opens one menu; closing it changes nothing and it never reopens by itself.

| # | Status | Where / note |
|---|---|---|
| 1 German label, English UI → full name | done – Mitarbeiter:in / Arbeitnehmer / employee / zaposlenik → Full name | SmartFill.spotAt; SmartFillTest.tapRecognisesFieldFromNearbyLabel |
| 2 native field | done – tap inside a form field box: text fields are filled by name, check boxes offer marks | WorkspaceScreen smartFillAt |
| 3 date vs date of birth | done | tapRecognisesFieldFromNearbyLabel |
| 4 month/year computed | done – from today's date, never a fixed example | sfMonthYear |
| 5 signature needs its own confirmation | done – opens the signature chooser for that spot | Dlg.SignatureSpot |
| 6 check box → symbols | done – tick, cross, dot first | spotAt checkbox |
| 7 unknown field → manual fallback | done – "Field not recognised", full list, nothing inserted | SmartFillMenu |
| 8 Custom text always visible | done – pinned below the scrolling list | SmartFillMenu |
| 9 keyboard only for manual input | done – the menu does not open the keyboard; Custom text opens the inline editor | – |
| 10 custom Unicode text editable / undoable | done – normal text object (inline editing, one undo step) | – |
| 11 placement at zoom / rotation | done – page coordinates from the tap | PageView |
| 12 small screens, five locales | done – bounded height, 52 dp rows, 5 languages | strings.xml |
| 13 cancel leaves document unchanged | done | – |
| 14 nothing sent / silently saved | done – local OCR only; no automatic saving of entries (saved entries come from My personal data) | – |
| 15 bulk review + SF01–SF24 | kept | SmartFillDialog |
| 16 saved PDF | existing export of text objects / form fields | – |

Personal data gained "Vehicle registration". The horizontal personal-data chips in the text editor were removed
(replaced by the Smart Fill menu). Saving a custom entry is done in My personal data (no automatic saving).
