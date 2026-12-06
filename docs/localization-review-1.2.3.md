# SIGNUM 1.2.3 – localization review (item 09 / 10)

Owner decision 06.12.2026: all 18 UI languages are complete for 1.2.3; naturalness must be documented honestly.

## What was done

| Step | Result |
|---|---|
| Key / placeholder parity | 1317 strings + 1 array in every one of the 18 locales (`tools/check_localization.py`, `Release111UnitTest` parity test). |
| New 1.2.3 completion strings | 107 strings (forms, Smart Fill run, Edit Form, precision pad, draw panel, Smart Update, default PDF app, profile, document location, help tips) written in English and translated into all 17 other languages; placeholder parity checked by `l10n/v2/apply.py` before writing. |
| Plurals | Count messages use the form "Label: N" (e.g. "Required fields still empty: 3") so no language needs plural rules for them. Existing 1.2.2 strings with counts are unchanged. |
| Terminology | Kept consistent with the existing translations of each language (Smart Fill and Smart Update stay product names; Done/Gotovo/Fertig etc. reuse the existing word). Serbian UI is Cyrillic, ekavian, like the existing file; Bosnian is ijekavian, Latin; Croatian uses Croatian standard words (datoteka, mapa, pohrana, spremiti). |
| RTL | Arabic text written right-to-left; numbers and product names (SIGNUM, PDF, SHA-256) stay left-to-right inside it. `android:supportsRtl="true"`; new panels use start/end alignment from Compose, so they mirror. |
| Smart Fill recognition | Unchanged: field meaning is still recognised in EN, DE, BS, HR, SR (Latin + Cyrillic) labels. The 13 additional UI languages are UI only – no OCR, TTS or Smart Fill parity is claimed for them. |

## Who reviewed

| Language | Translation | Review |
|---|---|---|
| English | source | Claude (grammar, consistency) |
| Deutsch, Bosanski, Hrvatski, Српски | Claude | Claude self-review; owner speaks BS/DE – **owner review pending** |
| Türkçe, العربية, Español, Русский, Italiano, Български, Română, Français, Polski, Slovenščina, Dansk, Suomi, Svenska | Claude | Claude self-review only – **no native-speaker review** |

No native-speaker review has taken place for any language. This document does not claim one.

## Known limitations / what a native reviewer should look at first

- Long German, Finnish and Russian labels in the bottom bar and in the draw panel (clipping checked only on the
  emulator in English and at font scale 1.0).
- Arabic: mixed-direction sentences with "SIGNUM", file names and "Settings → Updates" arrows.
- Polish / Slovenian / Russian: case endings after the inserted field or app name (`%1$s`) – sentences were built
  so the name stands alone after a colon where possible.
- Release notes are English/Bosnian only (they are not shown in the app).
