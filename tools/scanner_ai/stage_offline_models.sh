#!/usr/bin/env bash
# Stage official model bytes for a licensed test build. No weights are committed to Git.
set -euo pipefail

assets_dir="${1:?Pass the Android assets directory}"
mkdir -p "$assets_dir/models"
stage() {
  local name="$1" digest="$2" url="$3" temp
  temp=$(mktemp "$assets_dir/models/.download.XXXXXX")
  if curl --proto '=https' --proto-redir '=https' --fail --location --silent --show-error \
      --connect-timeout 15 --max-time 120 --retry 2 "$url" > "$temp" &&
     printf '%s  %s\n' "$digest" "$temp" | sha256sum -c -; then
    mv -f "$temp" "$assets_dir/models/$name"
  else
    rm -f "$temp"
    return 1
  fi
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
