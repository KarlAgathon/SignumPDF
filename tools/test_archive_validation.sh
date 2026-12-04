#!/usr/bin/env bash
set -euo pipefail
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
base=https://software.verapdf.org/releases/1.28
curl -fsSL --retry 3 "$base/verapdf-greenfield-1.28.2-installer.zip" -o "$work/installer.zip"
(cd "$work" && echo 'd1693a5f0bf0997180f6d97e8a5568b0cf39e27eee338d439c8adb58435c1e89  installer.zip' | sha256sum -c)
unzip -q "$work/installer.zip" -d "$work"
printf '%s\n' 1 "$work/cli" O 1 N N N 1 N | bash "$work/verapdf-greenfield-1.28.2/verapdf-install" -console
python3 tools/validate_archive_fixtures.py "$work/cli/verapdf" app/build/test-output
