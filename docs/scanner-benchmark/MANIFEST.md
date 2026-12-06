# SIGNUM scanner benchmark manifest (1.2.3)

Version 1 · 2026-12-06 · synthetic pages only (no patient data, IDs or confidential forms).

The 1.2.3 package sets a target of about 95 % successful captures on an agreed representative benchmark.
That is a target, not a measured result: **owner photo samples are pending**, so no real-world success rate
is claimed. The numbers below are synthetic reproductions of the owner-reported observations.

## How to reproduce

```
pip install opencv-python-headless numpy
python tools/scanner_benchmark/benchmark.py                 # synthetic table below (OpenCV pipeline model)
python tools/scanner_benchmark/benchmark.py a.jpg b.jpg      # before/after images next to owner photos
gradle testReleaseUnitTest --tests '*ScanCalibrationTest*'   # the same cases on the Kotlin pipeline (ScanEnhance)
```

`benchmark.py` models `OpenCvScanner.enhance` (SIGNUM camera, recipe 1). `ScanCalibrationTest` runs the
Kotlin `ScanEnhance` pipeline (Google scanner pages and fallbacks). Both use the same contrast gate.

## Synthetic results (OpenCV pipeline, 900 × 1200 px)

| case | version | ink kept | 1 px rules kept | fold black | speckle | paper R-G / G-B |
|---|---|---|---|---|---|---|
| flat | 1.2.2 | 100.0% | 100.0% | - | 0.0% | 0.0 / 0.0 |
| flat | 1.2.3 | 100.0% | 100.0% | - | 0.0% | 0.0 / 0.0 |
| warm flash + fold | 1.2.2 | 100.0% | 100.0% | 0.0% | 0.0% | 17.5 / 44.2 |
| warm flash + fold | 1.2.3 | 100.0% | 100.0% | 0.0% | 0.0% | 0.1 / -0.0 |
| low light, wrinkles, fold | 1.2.2 | 100.0% | 100.0% | 19.2% | 13.0% | 0.0 / 0.0 |
| low light, wrinkles, fold | 1.2.3 | 100.0% | 100.0% | 5.4% | 1.0% | 0.0 / 0.0 |
| low light, warm, fold | 1.2.2 | 100.0% | 100.0% | 22.7% | 15.9% | 17.8 / 42.0 |
| low light, warm, fold | 1.2.3 | 100.0% | 99.9% | 6.5% | 1.1% | 0.9 / 1.6 |
| pale table rules | 1.2.2 | 100.0% | 100.0% | - | 0.0% | 0.0 / 0.0 |
| pale table rules | 1.2.3 | 99.9% | 99.8% | - | 0.0% | 0.0 / 0.0 |
| low light, pale rules | 1.2.2 | 99.7% | 98.8% | 19.1% | 13.1% | 0.0 / 0.0 |
| low light, pale rules | 1.2.3 | 98.8% | 94.8% | 5.5% | 1.0% | 0.0 / 0.0 |

Kotlin `ScanEnhance` pipeline (600 × 800 px, `ScanCalibrationTest`): fold black 56 % → under 3 % in normal
light; low-light speckle 24–27 % → under 4 %; automatic black-and-white no longer falls back to grayscale on a
clean page; bold strokes are filled instead of hollow.

**Known trade-off:** in very low light, pale 1 px rules that are barely above the sensor noise are kept less
often (98.8 % → 94.8 %). A fold that is as narrow and as dark as a printed line is still drawn as a line.

## What changed in 1.2.3

1. **Warm / peach flash cast** (SIGNUM camera, colour "Scan" look): every colour channel is now divided by its
   own paper level. 1.2.2 divided all three by the gray level, which left the paper peach.
2. **Black-and-white contrast gate** (`ScanEnhance.ContrastGate`, used by both pipelines): ink must be a narrow
   valley (darker than the paper on both sides) or deep. Folds, creases, wrinkles and low-light noise stay white.
3. **Bold strokes** darker than half of white are always black (no hollow letters).
4. **Stacked / overlapping sheets**: when a clearly different boundary scores almost as well as the best one
   (`CropGeometry.ambiguous`), a manual shot opens the crop screen with the suggestion instead of silently
   picking one sheet. Continuous capture is unchanged (no new AutoScan in 1.2.3).

## Owner test matrix (pending, record per case)

Columns: case · device · lighting · mode (SIGNUM / Google, B&W / Scan / Gray) · distance · expected · actual ·
original photo · detected boundary screenshot · final SIGNUM scan · Adobe Scan comparison · manual crop if
needed · optional 20–30 s recording · diagnostic TXT.

| # | case | expected | status |
|---|---|---|---|
| 1 | flat page, daylight | full page, sharp text | pending |
| 2 | bound / sealed document, hidden upper-left corner | manual crop offered, no invented corner | pending |
| 3 | folded corner | crop on the visible paper | pending |
| 4 | curled / wrinkled page | text readable, no heavy fold lines in B&W | pending |
| 5 | angled photo (≈30°) | perspective corrected | pending |
| 6 | book, two pages | split into two pages | pending |
| 7 | shadow / glare | paper white, text kept | pending |
| 8 | low light | little speckle, fine text kept | pending |
| 9 | white page on white desk | page found or manual crop, never half a page | pending |
| 10 | stacked sheets / overlapping brochures | crop screen with suggestion (manual shot) | pending |
| 11 | long receipt | full length | pending |
| 12 | finger covering a corner | manual crop offered | pending |
| 13 | thin lines, tables, small text | kept in B&W | pending |
| 14 | distant sheet on gray floor | page found or manual crop | pending |
| 15 | flash, peach cast | white paper, strong text | pending |
| 16 | continuous: 10 distinct pages | 10 pages, no duplicates | pending |
| 17 | continuous: near-identical forms | each form once | pending |
| 18 | continuous: same page held 15 s | one page | pending |
| 19 | continuous: remove and return same page | page again only after removal | pending |
| 20 | continuous: motion without page turn, blank page | no capture | pending |

Rules: no raw sensitive material in the repository; tune thresholds on separate validation samples; report
denominators and device conditions; no claim of automatic self-learning.
