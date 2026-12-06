#!/usr/bin/env bash
# Laptop (Windows self-hosted runner) version of the emulator step: installs the API 34 x86_64 image if
# missing, boots a headless Pixel 6 emulator, runs the same emulator-tests.sh as GitHub, then shuts it down.
# Needs Android SDK Command-line Tools and a hypervisor (WHPX or the Android Emulator Hypervisor Driver).
set -u
SDK=$(cygpath -u "$ANDROID_HOME")
export PATH="$SDK/platform-tools:$SDK/emulator:$PATH"
SDKM=$(ls "$SDK"/cmdline-tools/*/bin/sdkmanager.bat 2>/dev/null | sort | tail -1)
if [ -z "$SDKM" ]; then
  # Android Studio installs without the command-line tools by default: fetch Google's official package once.
  tmp=$(mktemp -d)
  if curl -fsSL --retry 3 https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip -o "$tmp/clt.zip"; then
    mkdir -p "$SDK/cmdline-tools" && unzip -q "$tmp/clt.zip" -d "$tmp" && rm -rf "$SDK/cmdline-tools/latest" && mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
  fi
  SDKM=$(ls "$SDK"/cmdline-tools/*/bin/sdkmanager.bat 2>/dev/null | sort | tail -1)
fi
if [ -z "$SDKM" ]; then
  echo "::error::Android SDK Command-line Tools missing. Android Studio > Settings > Android SDK > SDK Tools > Android SDK Command-line Tools (latest)"
  exit 1
fi
IMG="system-images;android-34;google_apis;x86_64"
yes | "$SDKM" --licenses > /dev/null 2>&1 || true
"$SDKM" --install emulator platform-tools "$IMG" | tail -3
AVDM="$(dirname "$SDKM")/avdmanager.bat"
echo no | "$AVDM" create avd -n signum34 -k "$IMG" -d pixel_6 --force > /dev/null
if ! emulator.exe -accel-check; then
  echo "::error::No hypervisor for the Android emulator. Once, in an administrator PowerShell: Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -All  (then restart Windows)"
  exit 1
fi

adb kill-server > /dev/null 2>&1 || true
emulator.exe -avd signum34 -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -no-snapshot \
  -camera-back emulated -memory 3072 -cores 4 > emulator.log 2>&1 &
EMU=$!
stop() { adb emu kill > /dev/null 2>&1 || true; sleep 5; kill "$EMU" 2> /dev/null || true; }
trap stop EXIT

timeout 600 adb wait-for-device || { echo "::error::Emulator did not start"; tail -40 emulator.log; exit 1; }
booted=0
for _ in $(seq 1 120); do
  if [ "$(adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = "1" ]; then booted=1; break; fi
  sleep 5
done
[ "$booted" = 1 ] || { echo "::error::Emulator did not finish booting"; tail -40 emulator.log; exit 1; }
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$k" 0
done

# Git Bash would rewrite device paths like /sdcard/... into C:/Program Files/Git/sdcard/...
MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL="*" bash .github/scripts/emulator-tests.sh
