# SIGNUM 1.3.7 redesign — agreed with the owner, part by part (built only when everything is packed)

## 1.1 Home screen (agreed 13.12.2026)
- Header H2: "Signum" white, "PDF" red badge (#C8102E) with white border; below a gold line "── ver. 1.3.7 ──". No logo, no "PREMIUM".
- Search field under the header: "Search documents and tools" (results: documents and tools).
- Four tiles C2-d, always in this order: Open, Scan, Sign, Print. Dark surface #171717, soft gold border, thicker gold
  line on top, large gold icon, label + short description (description hides at very large system font).
- Favorites: starred documents as a row of page thumbnails, always visible when at least one exists.
- Recently opened: page thumbnail, name, date · pages · size, star, ⋮ (same menu as today). If no favorites, recents
  come right under the tiles; if nothing at all, the space stays empty until filled.
- Draft recovery card only when unsaved work exists (existing function, new look).

### Bottom navigation (part of 1.1, agreed 13.12.2026)
- N2: Home, Tools, Files, Settings; active item gold with a gold bar above it; 24 dp icons, labels always visible.
- Small gold dot on Settings when an update is available. Hidden inside documents (as today).

## 1.2 Tools screen (agreed 13.12.2026)
- Same C2-d style as the home tiles. Search field on top (finds any tool directly).
- Six group tiles: Create & edit, Pages, Convert, Security, Reading, More files (batch, compare, compress, flatten).
- Tapping a group opens only its tools, also as C2-d tiles — simple, nothing shown all at once.
- Every tool of the app is reachable here (also watermark, batch, extract images, images to PDF, bookmarks,
  flatten, share smaller, certificate sign / verify under Security).

## 1.3 Files screen (agreed 13.12.2026) — variant F1
- Title "Files" with two clear icons top right: new folder, select several (selection bar: share, move, batch, delete).
- Large search field "Search PDF by name".
- Tabs All PDFs / Folders / Favourites with the same gold bar under the active tab as the bottom navigation.
- Count + visible sort ("Newest"; tap: name, size).
- Rows: first-page thumbnail, name, date · size · source (Downloads, WhatsApp, SIGNUM), star, ⋮.
- Empty: "No PDFs. Scan paper or open a PDF" with those two buttons.

## 1.4 Settings (agreed 13.12.2026) — variant S1, cleaned of duplicates
- No back arrow (it is a tab). Profile card on top: name, photo, email, My data (no backup, no certificates there).
- Groups, each one card with a soft gold border and gold line on top, rows = gold icon in tinted square, title, true
  description, chevron:
  - App: Appearance and language (theme, night view, larger text, language, tips) · Scanner · Editing (remembered
    font, Smart Fill, signatures stay editable)
  - Signatures and security: Signatures and certificates (one place) · Security and privacy (lock, PIN/biometrics,
    privacy mode, permissions, clear temporary files)
  - Data: Backup (only here) · AI summary and translation
  - System: Default PDF app and printing · Updates (gold dot when a new version exists) · Diagnostics · About
- 11 rows instead of 12; no option removed, each has exactly one place.
- Scrolling (agreed 13.12.2026): the list is longer than the screen, so it scrolls. Scrolling up or down (also hard
  flings and overscroll at top/bottom) must NEVER leave Settings or an opened section, open a row by accident, or
  jump to another tab — this happened before. Only a deliberate tap on a row, the system back gesture, or the bottom
  bar may change screen. Returning from a section restores the previous scroll position (rememberSaveable).
  Emulator test: fling up/down 5× in Settings and in every section, then assert the same screen is still shown.

## 1.5 Diagnostics (agreed 13.12.2026) — modern, informative, report to phone
- Same design (gold-border cards, gold top line, gold icons); scroll never leaves the screen. Recording indicator in
  the top bar; period chips Session / 24 h / 7 days / 30 days.
- Cards: App health (crashes, freezes/ANR, max RAM) · Scanner (scans, average search time, auto vs manual bar,
  reasons for manual capture) · AI and detectors (FairScan / YOLO / OpenCV fallback / OCR / translate / summary:
  started, failed to load, fell back) · Timeline (events with time) · Resources (heaviest operations by time, RAM,
  CPU, battery, temperature). Each card opens details.
- Recorded per scan: detector that found the document, search duration, document type (A4/card/book/receipt),
  auto/manual, measured reason for manual (white background, too dark, blurred, out of frame, shaking) + seconds
  searched before. Crashes/errors with the screen where they happened.
- Report: Short TXT / Detailed TXT / ZIP (TXT + JSON + selected images); period; include crashes, device info,
  images of failed scans (OFF by default, warning "may contain personal data"; kept only on the phone, deleted
  after 7 days). Save to Downloads/SIGNUM/Diagnostics or Share.

## 1.4.1 Profile (agreed 13.12.2026, PNG mockups v2) — style v2: less gold, more white, minimal red
- Style v2 (applies from now on): white icons on soft grey squares, white titles/numbers, gold only for the thin
  gradient line on top of cards, avatar ring, progress bar, primary button and selected state; red only for missing
  items ("fali"); green dot only for a valid certificate.
- Profile: hero card (photo with gold ring + white camera button, name, email · job, badge "only on this phone ·
  encrypted", counters scanned / signed / filled – counted from this version), "Ready for Smart Fill" % bar + red
  chips of missing fields (tap → that field), big row My data (me + family, for forms), tiles Signatures (count,
  initials) and Certificate (valid until, warning 30 days before expiry).
- My data: person chips Me / Spouse / Son / Daughter / + (one list per person; no separate "People" tile), primary
  button "Fill from ID card" (reads only the MRZ on the back: names, birth date; nothing saved before confirming;
  document number not stored unless typed), groups Personal / Address / Contact / Work / Vehicle / Other with count.
- Smart Fill: when other people exist, sheet "Who are you filling for?" over the open document; detected fields get
  a dashed gold frame; a person without own address uses the address of "Me". Mockup shows the dark (night) page view.

## 1.4.2 Appearance and language (agreed 13.12.2026, PNG mockups)
- Theme: 3 preview cards Dark (default) / Light / Like phone; selected = gold border.
- Dark document pages: segmented Off / With theme / Always — view only, saved/shared/printed PDF stays white.
- Text size: 4 steps, words never break mid-word; switch "Bigger buttons and stronger contrast" (old easy view).
- Language row shows the current flag → own screen: search, round flags (existing drawables, made round), selected
  row gold ring + soft gold background + check; order: Like phone, BS, DE, EN, HR, SR (Cyrillic), then "Other
  languages". Tips row: number of hidden tips, one tap restores.

## Numbering plan (13.12.2026)
Done: 1.1 Home + bottom bar · 1.2 Tools · 1.3 Files · 1.4 Settings · 1.4.1 Profile · 1.4.2 Appearance and language
· 1.5 Diagnostics. Next in Settings order: 1.4.3 Scanner · 1.4.4 Editing · 1.4.5 Signatures and certificates ·
1.4.6 Security and privacy · 1.4.7 Backup · 1.4.8 AI summary and translation · 1.4.9 Default PDF app and printing ·
1.4.10 Updates · 1.4.11 About. Then 1.6 Open document (top bar, ⋮ menu, toolbar), 1.7 Scanner camera, 1.8 Scan
review, 1.9 Floating edit menu.

## 1.4.3 Scanner (agreed 14.12.2026, PNG mockups) — Google scanner stays
- Scanner choice: 3 cards with coloured icon squares — Smart (gold, "RECOMMENDED"), SIGNUM (blue), Google (green).
- Shaking hand: slider 0–10 (green → orange), default 6; 0 ≈ 1.5 % frame movement, 10 ≈ 6 % max; burst of 3, keep
  sharpest. Replaces the on/off switch.
- Auto capture switch, sound and vibration switch, image quality (Smaller file / High / Highest), scan format
  (remembers last).
- Initial filter per type: Document, ID card, Book, Whiteboard, Receipt, Photo; expanded row shows a horizontal
  strip with all 12 existing filters (Auto, Document, B/W, Document colour, Enhanced, Shadow-free, Gray, Whiteboard,
  Receipt, Handwriting, Photo, Original). Defaults: Document B/W, ID Colour, Book B/W, Whiteboard Whiteboard,
  Receipt Gray, Photo Original.
- When applied: SIGNUM/Smart right after capture (review already shows it); Google: in Signum's review only if no
  Google filter was chosen (never double-filter). Type from chosen format / card detection / narrow receipt; add
  Whiteboard and Photo to the scan format chooser; otherwise Document.
- Open book: segmented 2 pages (default) / 1 image / Ask (replaces "ask again for open books").

## 1.4.4 Editing (agreed 14.12.2026, PNG mockups)
- Text format card: live preview (with čćšžđ) + "Default" reset; option C toolbar: Font ▾ (opens Fonts screen),
  size ▾, colour "A" with colour bar (bottom sheet: 12 colours + custom, recent), B / I / U toggles. Remembered
  forever until changed. Same toolbar is reused in the floating text palette.
- Fonts screen: search; chips All / Regular / Serif / Handwriting / Mono / ★ Favourites; "Recently used" (3); each
  row shows the font name in itself + sample "Čć Šš Žž Đđ · Ђђ Љљ Џџ"; selected = gold check + soft gold row; star =
  favourite. 26 families (60 files).
- Smart Fill: main switch + offer today's date, offer signature, check empty fields before save/share.
- Saving: segmented Same file / New copy / Ask (original never lost); switch "Signatures stay editable".
- Printing moved to System (1.4.9).

## 1.4.5 Signatures and certificates (agreed 14.12.2026, PNG mockups 1–6)
- Tabs Signatures / Stamps / Certificates. Person chips (Me · n, Spouse · n, Son · n, Daughter, + Person) — same
  people as My data; each person has own signatures and own default.
- New signature: Draw (gold) / Type (blue) / From image (purple) / Scan (green) / From PDF (orange). Cards show the
  signature on white paper; default = gold border + "DEFAULT"; ⋮ rename, duplicate, set default, delete.
  Switch "Protect signatures" (fingerprint/PIN before placing).
- When signing: sheet "Whose signature?" grouped by person; one tap places; note "Place someone else's signature
  only with that person's permission".
- Draw: large pad with live preview, undo / redo / eraser; pen type Ballpoint / Fountain pen / Marker / Pencil
  (with stroke samples); thickness slider (px); size in document Small / Medium / Large; colours black, blue, dark
  blue, red, green, gray, custom; switches "Stylus only (S Pen) — palm and finger ignored" and "Pressure changes
  thickness"; rotate screen; Save. Type: same, handwriting font list instead of pen type.
- From image: transparent preview on checkerboard, Before/After, "No background" badge; try-on backgrounds (white,
  yellow, blue, gray, transparent); remove background switch; recolour (Original, black, dark blue, blue, red, white,
  custom); sliders brightness, contrast, cleaning (specks/shadows), thickness (dilate/erode); crop tight; Export PNG
  (transparent) / Save signature.
- Stamps: CHECKED, PAID, COPY, RECEIVED, DRAFT, CONFIDENTIAL (localized), initials, + own stamp; switch add date.
- Certificates: certificate card (name, type, valid until green chip, email, used on n documents); Import .p12/.pfx;
  Create own; switch "Warn before expiry" (30 days); eIDAS note.

## 1.4.6 Security and privacy (agreed 14.12.2026, PNG mockups) — every option must work and have a purpose
- Status card (green "App is locked" + method chips; gray with "Turn on" when off).
- How to unlock: tiles Fingerprint (green) / Face (blue) / PIN (gold), any combination; face unlocks at once, PIN
  always fallback (AppLock: bio, bioWeak, fingerprint, pin — existing).
- Relock after: chips Immediately / 30 s / 2 / 5 / 15 min / 1 h / When closed (RelockTimeout — existing).
- Extra protection: My data (unlock every time — existing), Signatures (Prefs.signatureLock — existing).
- Privacy: remember recents (Prefs.keepHistory), hide content = FLAG_SECURE (MainActivity.setSecure exists; expose
  as switch), "What uses the internet": update check (GitHub), Google scanner module first time (Google),
  translation language download (ML Kit, once), AI with own key sends the selected text (CloudAi — amber), PDF/scan
  files never (green). Must stay true: re-check this list against the code before release.
- Clear temp files with real size (cache dirs); Permissions → Android app settings; red "Turn off lock" at bottom.

## 1.4.7 Backup and restore (agreed 14.12.2026, PNG mockups)
- Card: last backup date, size, "encrypted with password" (amber "No backup yet" when none); "Back up now".
- What is included with real counts (signatures, stamps, people, certificates, settings, toolbar); note: not PDFs,
  PIN, AI keys. Save to folder (SAF, default Downloads/SIGNUM/Kopije). Switch "Remind me" every 30 days without a
  new backup (no automatic backup — it would need the password stored).
- Restore: file card (name, size, device, app version); password verified before anything changes ("password
  correct · backup valid"); contents with counts; segmented "Add to existing" (merge, no duplicate signatures) /
  "Replace all"; Restore.

## 1.4.8 AI summary — owner 14.12.2026: remove Gemini/ChatGPT cloud keys; current on-device summary is too weak.
Better local model with bullet-point summary + copy + export PDF, otherwise remove the feature.
Owner chose (14.12.2026): test Qwen3 1.7B Q4 GGUF (Apache-2.0, verify license at source) via llama.cpp on the laptop
runner with synthetic BS/DE/HR documents (no personal data), send sample summaries; he decides keep or remove.
Plan if kept: optional "Download AI package" (~1.3 GB) in Settings, offline after download, chunked per section →
bullet summary (sections + key facts: dates, amounts, deadlines, to-dos), copy, export PDF; hide on weak devices.
Translation (ML Kit) stays. Cloud keys (Gemini/ChatGPT) removed in any case.

## 1.4.9 About hub (agreed 14.12.2026, PNG mockups) — replaces group "System"
- Settings group System becomes one row "About" (gold dot when an update exists). About: app card (Signum + red
  PDF badge, ── VER. x ──, build, Stable/Beta chip), 4 colour tiles with live status: Updates (green, new-version
  badge), Default PDF app (blue, "Signum is default" green), Printing (purple, current defaults), Diagnostics
  (orange, 1.5); rows What's new in this version, Licences.
- Updates: "You have x → New y" cards (size, date); progress bar with %, MB done/total, speed, time left; steps
  Check ✓ → Download → Security (SHA-256 + SIGNUM cert, existing verifyArchive) → Install (Android confirms, never
  silent); Cancel; What's new: one sentence per line with tags NEW / FIXED / FASTER (stable.json notes written one
  item per line, prefix tag), scrollable; switch auto check daily (Prefs.updateCheck).
- Printing: default paper A4/A5/Letter, colour/B&W, two-sided No/Long/Short edge, margins Normal/None — passed as
  PrintAttributes; printer itself is chosen in Android's print dialog (remembers last) + "Add or configure printer"
  (Settings.ACTION_PRINT_SETTINGS).
- Settings list therefore: App (Appearance, Scanner, Editing), Signatures and security, Data (Backup, AI), About.

## 1.6 Open document (proposed 14.12.2026, PNG mockups — awaiting owner OK)
- View: top bar back, name + pages · size, ☆ favourite (gold), search, reading mode; page pill "1 / 3"; bottom bar
  Edit / Sign (gold, primary) / Save / Share / More. Undo/redo only in edit mode.
- Edit: top "Done" (white) · "Editing" · undo/redo; bottom tool strip (swipe): Smart Fill, Text, Highlight, Draw,
  Shapes, Note, Image, Eraser — active tool gold; tool options in the floating palette (1.9).
- More: bottom sheet — quick row Print / Export / Search / Add scan; colour group tiles Pages, Convert, Reading
  (OCR, translate), Security (password, redact), Forms, Reduce size, Watermark, Details.

## 1.7 Scan start (agreed 14.12.2026, PNG mockups) — like Adobe Scan, camera opens at once
- Remove "Choose scanner" screen, "Scan mode" screen, "Scan format" dialog and the PREMIUM header.
- Camera: top ✕, flash, "Auto" (auto capture), paper chip "A4 ▾" (A4/A5/A3/Letter/Legal/Auto); status pill
  (green "Document found · capturing"); green quad per 1.3.7 frame rule; bottom swipe carousel of types Whiteboard ·
  Book · Document · ID card · Receipt · Photo (+ Passport) — selected gold with dot, remembered.
- Every scan is continuous: after each capture a short "Page n ✓", thumbnail stack with count bottom-left (tap =
  review), camera stays live for the next page; Done → review. One page = capture + Done. Auto capture waits for a
  new page (duplicate-request/same-page blocking already exists) so it never shoots the same sheet twice.
- ID card / passport: dashed card/passport-shaped guide, chips "1 · Front → 2 · Back", asks for back automatically.
- Scanner choice (Smart/SIGNUM/Google) only in Settings 1.4.3; margin moves to Scanner settings.

## 1.6 Edit — agreed 14.12.2026 (PNG mockups "Uredi 1–10", "Dokument 4–7")
- All menus floating, draggable, dockable to the left edge; pushed to an edge → icon; tap icon → menu returns
  (position remembered per orientation). Left tool rail: Smart, Text, Mark, Draw, Shapes, Signature, Stamp, Image,
  Note, Eraser, Hide. Contextual fly-out per tool; contextual bars for selected text / signature / image / vector.
- Every selection has a "Remove" block: Erase (part / text really removed), Remove (whole object), Cover (shape
  rect/rounded/ellipse/lasso, free or locked ratio, mm or drag, page colour by eyedropper or any colour, border),
  Redact (text / area / search word, auto-find ID no./IBAN/email/phone/dates, red dashed preview with count,
  black/white/grey bar, optional [UKLONJENO] label, irreversible warning, saved as new copy).
- Vector recolour (fill/line) and line width are new — test on real PDFs before claiming it works.
- Smart Fill uses the remembered text format and shows the same floating format menu (font, size, colour A▾, B/I/U).

## 1.8 Scan review — agreed 14.12.2026 (PNG "Pregled 1–4")
- Top ✕ / "Page 2 / 3" / ⋮ (rename, OCR on request, export). Thumbnails (tap, long-press drag to reorder, camera+).
- Tools capsule: Crop, Rotate, Filter, Adjust, Remove page. Bottom: round "Još" (scan more), round "Podijeli",
  big gold "✓ Spremi" (opens Save-as: name, folder, PDF/images). Tap page centre → full screen.
- Crop: corner handles + loupe, Auto edges (green), Full image, Free / locked A4 / Card, −90°, +90°, Mirror,
  Straighten. Filter & colours: 12-filter strip, brightness, contrast, colours B/W · Gray · Colour, apply to all.
- Exit with unsaved pages: Save and exit (gold) / Keep editing / Discard all pages (red).

## 1.10 Save sheet — agreed 14.12.2026 (PNG "Spremi 1–2")
- Smart name + chips; formats strip left-right: PDF, JPG, PNG, Word, Excel, PowerPoint, TXT (coloured file icons).
- Folder chips; full / smaller size with MB; searchable text only if switched on; password; gold Save.
- After save: "Saved" card with Open / Share / Folder.
- Convert screen (Tools): tabs "From PDF" (docx, xlsx, pptx, JPG, PNG, TXT, searchable PDF) and "To PDF"
  (Word, Excel, PowerPoint, JPG/PNG/WEBP, TXT, HTML). PDF→Word/Excel is a reconstruction; .doc/.xls/.ppt unsupported.

## 1.11 Edit pages — agreed 14.12.2026 (PNG "Stranice 1–3")
- Page grid with select circles, "N selected / All / Clear", drag to reorder (gold drop slot), + Add (blank, scan, from PDF).
- Floating bar for selection: Rotate, Extract, Duplicate, Print selected, Share selected, Delete (red); undo.
- Split: each page / by ranges (multiple) / every N pages / selected only; "You will get" file preview.
- Merge: ordered list with drag handles, + add file or scan, name, gold "Merge · N pages".

## 1.12 Scan quality — owner 14.12.2026: biggest problem
- Zoomed scans must stay sharp like Adobe Scan: full-resolution capture, no early downscale, higher JPEG/PDF
  image quality, edge-aware sharpening; measure against owner's Adobe/Signum test files.
- Capture immediately once corners are stable (green frame) — no extra searching.
- Optional multi-frame merge (3 frames aligned → 1, HDR/denoise) for "super scan"; burst-sharpest stays.

## 1.13 Smart selection — owner 14.12.2026
- Tap selects exactly the object under the finger: text run, image, logo, signature, vector — not the whole page image.
- Signum recognises type (image / text / logo / signature) and offers Edit / Remove / Overwrite / Cover.
- Image-only page: ask "Run OCR?" with % progress before text can be selected.
- Long press = Smart focus: that area zooms to centre (~30%).

## 1.14 Live editing — owner 14.12.2026
- Text change visible immediately; the edited area zooms slightly; text format menu opens at once (option C).
- "Done" button appears only after a real change.

## 1.15 Background OCR — owner 14.12.2026
- Automatic OCR for scanned/image text documents with % progress; can be hidden to the left rail and recalled.
  (Respects rule: OCR never forced — shown with progress, can be cancelled/turned off in settings.)

## 1.16 Smart reflow — owner 14.12.2026 (experimental, up to 10 pages)
- Word-like: moving/growing content on page 1 pushes following elements proportionally, to the next page if needed;
  no overlaps. Honest: works for simple text PDFs; complex layouts may not reflow perfectly — needs real-file tests.

## 1.17 Export images — owner 14.12.2026
- Grid of all images in the PDF; select one by one or all; export as PNG (folder choice, share).

## 1.18 Watermark — owner 14.12.2026
- Live preview on the page; text or user image; colour, size, opacity, rotation, position; pages by numbers/ranges.

## 1.12 Scan quality — analysis of owner test shots 14.12.2026 (images kept local only)
Causes found in code:
- ID sheet: renderIdSheet draws the card onto an A4 bitmap 2339 px high (~200 dpi) → card is only ~675 px wide; sides capped at 2000 px. Adobe keeps ~300+ dpi. Fix: ID sheet ≥ 300 dpi (3508 px), sides full resolution.
- Review preview capped at 2000 px (ScanScreen ~1079) → zoom looks soft. Fix: tiled/region decoding at full res when zoomed.
- Auto capture needs goodQuality && !ambiguous && gate.ready; the hint falls back to "Hold still and let the camera focus" for every other reason (misleading). Visible outline (live detector) can exist while trusted quad is null → "No page found yet" with corners on the page. Fix: one detector decides; when corners are stable ~300 ms → capture; hint names the real reason.
- Card back prompt shows "Turn the card over" without a card in view: OK, but must not capture/skip until a card appears.
- Wrong quad on forms (header box instead of paper): prefer the largest page-like quad / FairScan mask.
- Whiteness: Adobe output has white paper + black text; Signum stays grey/beige → new "Document clean" pipeline: illumination flattening, white balance to paper, adaptive contrast, unsharp mask, punch-hole removal.
- Filter sheet thumbnails too small/blurry, two labels cut off → bigger live thumbnails in the 1.8 strip.
- Optional 3-frame merge (align + median) for low light / "super scan".
