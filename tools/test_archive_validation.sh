#!/usr/bin/env bash
set -euo pipefail
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
base=https://software.verapdf.org/releases/1.28
curl -fsSL --retry 3 "$base/verapdf-greenfield-1.28.2-installer.zip" -o "$work/installer.zip"
(cd "$work" && echo 'd1693a5f0bf0997180f6d97e8a5568b0cf39e27eee338d439c8adb58435c1e89  installer.zip' | sha256sum -c)
unzip -q "$work/installer.zip" -d "$work"
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*)
    # Windows laptop runner: the interactive console installer waits for a real console, so use the
    # documented unattended IzPack installation (CLI pack only).
    cat > "$work/auto-install.xml" <<XML
<AutomatedInstallation langpack="eng">
  <com.izforge.izpack.panels.htmlhello.HTMLHelloPanel id="welcome"/>
  <com.izforge.izpack.panels.target.TargetPanel id="install_dir">
    <installpath>$(cygpath -w "$work/cli")</installpath>
  </com.izforge.izpack.panels.target.TargetPanel>
  <com.izforge.izpack.panels.packs.PacksPanel id="sdk_pack_select">
    <pack index="0" name="veraPDF GUI" selected="true"/>
    <pack index="1" name="veraPDF CLI" selected="true"/>
    <pack index="2" name="veraPDF Documentation" selected="false"/>
    <pack index="3" name="veraPDF Sample Plugins" selected="false"/>
  </com.izforge.izpack.panels.packs.PacksPanel>
  <com.izforge.izpack.panels.install.InstallPanel id="install"/>
  <com.izforge.izpack.panels.finish.FinishPanel id="finish"/>
</AutomatedInstallation>
XML
    # An interrupted earlier install can leave its installer running and its lock file behind.
    powershell -NoProfile -NonInteractive -Command "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -like '*verapdf*' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force }" || true
    rm -f "$(cygpath -u "${TEMP:-$TMP}")"/iz-*.tmp 2>/dev/null || true
    timeout 600 "$work/verapdf-greenfield-1.28.2/verapdf-install.bat" "$(cygpath -w "$work/auto-install.xml")" < /dev/null
    cli="$work/cli/verapdf.bat" ;;
  *)
    printf '%s\n' 1 "$work/cli" O 1 N N N 1 N | bash "$work/verapdf-greenfield-1.28.2/verapdf-install" -console
    cli="$work/cli/verapdf" ;;
esac
python3 tools/validate_archive_fixtures.py "$cli" app/build/test-output
