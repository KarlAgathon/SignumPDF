#!/usr/bin/env bash
# Stage official model bytes for a licensed test build. No weights are committed to Git.
set -euo pipefail

assets_dir="${1:?Pass the Android assets directory}"
mkdir -p "$assets_dir/models"
# 1.5.9: a model that is already there with the right digest stays. When its own server does not answer (504 of the
# host on 23.12.2026), the same bytes come from the last published SIGNUM release; the digest is checked in every case.
OWN_APK=https://github.com/KarlAgathon/SignumPDF/releases/download/v1.5.7/SIGNUM-PDF-v1.5.7-STABLE.apk
own=""
right() { [ -s "$2" ] && printf '%s  %s\n' "$1" "$2" | sha256sum -c - >/dev/null 2>&1; }
get() { curl --proto '=https' --proto-redir '=https' --fail --location --silent --show-error --connect-timeout 15 --max-time "$1" --output "$2" "$3"; }
stage() {
  local name="$1" digest="$2" url="$3" temp try
  if right "$digest" "$assets_dir/models/$name"; then echo "$name: already here"; return 0; fi
  temp=$(mktemp "$assets_dir/models/.download.XXXXXX")
  for try in 1 2 3; do
    if get 120 "$temp" "$url" && right "$digest" "$temp"; then mv -f "$temp" "$assets_dir/models/$name"; echo "$name: OK"; return 0; fi
    sleep $((try * 5))
  done
  echo "$name: its server does not answer, taking it from the published release"
  if [ -z "$own" ]; then own=$(mktemp); get 600 "$own" "$OWN_APK" || true; fi
  if unzip -p "$own" "assets/models/$name" > "$temp" 2>/dev/null && right "$digest" "$temp"; then mv -f "$temp" "$assets_dir/models/$name"; echo "$name: OK (release)"; return 0; fi
  rm -f "$temp"; echo "$name: not available" >&2
  return 1
}
stage fairscan-v1.2.0.tflite \
  96e14d7e610dd0c27b768b228fbc553b4ec119ebe68f3a3594029a25400691d2 \
  https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite
stage yolo_doc_v1.onnx \
  ff0764cfadd1b69c9eabb9a60b99e0e78532e73299b220ae10b7f5f1fcee5083 \
  https://huggingface.co/7rplus/pagescan-weights/resolve/6ffde6ba734b1036b3f2a88deae76324fcd7e01b/yolo_doc_v1.onnx
# 1.3.7 beta.23: DocAligner corner model (DocsaidLab, Apache-2.0 repository), the authors' own download.
# Optional: a failed download leaves the app on its other detectors instead of failing the build.
stage docaligner_fastvit_t8.onnx \
  950070fd4a46e25d46db7c35d0ed77612d9063f70d4543c7c504f0da6a943a89 \
  "https://drive.usercontent.google.com/download?id=1W88oOkHjMza6xXbDxrG8k_C-Tf2aYKJ4&export=download&confirm=t" \
  || echo "DocAligner model not staged (download failed); the app runs without it"
# 1.4.6 item 7 (owner 21.12.2026): the two ATLAS detectors from his Neural Engine lab — required, so a release can
# never ship without them. LEAN: scanic (MIT). SA24: DocAligner 1.1.1 release (Apache-2.0).
stage doccornernet_lean.onnx \
  4882f465e4fc57b6b1ade4d50efe0f245fd73e5bb294f74f2d97256ca4fcf48c \
  https://raw.githubusercontent.com/marquaye/scanic/480193b724fd2f2ad523a1cc279a3c65ce37dc2c/scripts/ml-spike/model/doccornernet_lean.onnx
stage docaligner_fastvit_sa24.onnx \
  7f9f5a8935b2eb22b3ee0245d34996063f54562df390d34714af2d76928695bc \
  https://github.com/DocsaidLab/DocAligner/releases/download/1.1.1/fastvit_sa24_h_e_bifpn_256_fp32.onnx
# 1.7.3 test: Signum D = DocRes (MIT, licence beside the file) made small by this project — required.
stage signumd.onnx \
  1b24859a7129d3a2ced99f3ca7aaad1d02c6d096a10fc88a3537f94b11cdb1f0 \
  https://raw.githubusercontent.com/KarlAgathon/SignumPDF/c64d035bac09e9dc3196b9069cef3dbcd0ef5e1a/signumd.onnx
# 1.7.4: UVDoc (MIT, licence beside the file) lays a bent page flat, only when asked — required.
stage uvdoc.onnx \
  9e15ad6fc0a598d4e71e8e4066ef803cfdac5582e5a08e463d075b44e456849c \
  https://raw.githubusercontent.com/KarlAgathon/SignumPDF/ffa51ebe333fb50bc2fab7f032655aa9e3dc0bde/uvdoc.onnx
