# SIGNUM 1.2.3 – code, performance and privacy audit (IDs 11, 13, 14, 15)

Scope: source review of branch `release-1.2.3` plus laptop CI evidence. This is not a third-party security audit.

## 11 Code quality & architecture
- WorkspaceScreen was too large for the ART compiler (one method about 27 000 instructions, so it was interpreted and slow).
  The bottom bar (`WorkspaceBar.kt`), floating panels (`WorkspacePanels.kt`, `FormPanels.kt`, `DrawPanel.kt`) are now separate composables. No behaviour change, and the device tests are unchanged.
- Forms have one model (`pdf/FormEngine.kt`) for fill, Smart Fill run and Edit Form. Values are real AcroForm /V and /AS with regenerated appearances, never an overlay.
- Tap routing has one priority order: explicit tool, then form field, then text object, then PDF text. The original text selection menu is untouched.
- Lint: 0 errors (was 4). About 340 warnings remain, mostly StaticFieldLeak on the app singleton and unused resources. They are documented here and do not block.
- Dependencies: BouncyCastle 1.78.1 → 1.80 (CVE-2025-8916). R8 release build, minSdk/targetSdk unchanged, 16 KB alignment checked by CI.

## 13 Performance & memory
- Page bitmap cache is a bounded LRU of `maxMemory/6`. Renders are coalesced per revision, and a display copy is kept per revision (no white flashes).
- `Release123PerfTest` uses a synthetic 120-page document on the emulator. Opening took ≈0.8 s, the first page ≈1.1 s, and jumping through all 120 pages ≈1.9 s.
- Cold start, 1.2.2 vs 1.2.3, on the same emulator: the results vary from run to run (about 0.9–1.9 s). No regression was seen. Real-phone numbers are still missing, and thresholds will be agreed with the owner after that baseline.

## 14 Privacy & security
- Permissions:
  - INTERNET / ACCESS_NETWORK_STATE: used only by the optional Cloud AI (explicit consent, the user's own key) and by Smart Update.
  - MANAGE_EXTERNAL_STORAGE: existing optional "all files" access, requested by the user only.
  - CAMERA, READ_MEDIA_IMAGES, USE_BIOMETRIC.
  - REQUEST_INSTALL_PACKAGES (new): used for the Android-confirmed update install.
- Network endpoints in code:
  - api.anthropic.com, api.openai.com and generativelanguage.googleapis.com: Cloud AI only, after consent.
  - The Smart Update manifest URL: empty by default, https only, so it is off without an owner endpoint.
  - There are no analytics, ads or trackers.
- Exported components: only the launcher/open-PDF activity. The FileProvider and UpdateInstallReceiver are `exported=false`.
- Backup: `allowBackup=false`, with data extraction rules. The profile remains encrypted locally.
- Update safety:
  - The download must match the manifest's SHA-256, the package id and the release certificate (`RELEASE_CERT_SHA256`).
  - It must be a higher versionCode and on the stable channel.
  - Android always asks the user before installing.

## 15 Tablet & accessibility
- Screens:
  - List and form screens are limited to a readable 840 dp width.
  - Floating panels have adaptive height and scroll, and stay clear of the keyboard (IME insets).
  - New controls have content descriptions and touch targets of at least 48 dp. RTL works through `supportsRtl` (Arabic).
- Not yet tested: a physical tablet, TalkBack on a device, and font scale above 1.3 on a phone.
