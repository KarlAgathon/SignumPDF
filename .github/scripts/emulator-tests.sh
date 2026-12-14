#!/usr/bin/env bash
# Runs on the CI emulator (Android 14, x86_64). Produces emu-out/: instrumentation results, real screenshots,
# release-APK smoke results and logcat crash scan. Exits non-zero if any check failed.
set -u
OUT=emu-out; mkdir -p "$OUT/screenshots"
FAIL=0
# phase times, so a run that runs out of time still shows where the time went
phase() { echo "$(date -u +%H:%M:%S) $*" | tee -a "$OUT/phases.txt"; }
phase start
DBG=io.github.karlagathon.signumpdf.debug
REL=io.github.karlagathon.signumpdf

adb wait-for-device
adb shell settings put system screen_off_timeout 1800000 || true
adb shell input keyevent 82 || true
# the software-rendered CI emulator's launcher often shows ANR dialogs over everything; hide system error dialogs
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global anr_show_background 0 || true
sleep 20
adb logcat -c || true

# ---------------------------------------------------------------- 1) instrumented end-to-end tests (debug variant)
phase instrumented-tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# The GPLv3 weights are transient test data in the unsigned debug app only.
MODEL=$(mktemp ./fairscan-device-XXXXXX)
MODEL_HASH='96e14d7e610dd0c27b768b228fbc553b4ec119ebe68f3a3594029a25400691d2'
DEVICE_MODEL=/data/local/tmp/signum-fairscan-test.tflite
if curl -fLsS --retry 2 'https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite' > "$MODEL" &&
   printf '%s  %s\n' "$MODEL_HASH" "$MODEL" | sha256sum -c - &&
   adb push "$MODEL" "$DEVICE_MODEL" &&
   adb shell -T "cat $DEVICE_MODEL | run-as $DBG sh -c 'mkdir -p files && cat > files/fairscan-test.tflite'" &&
   adb shell -T "run-as $DBG sha256sum files/fairscan-test.tflite" | tr -d '\r' | grep -q "^$MODEL_HASH "; then
  echo "Provisioned checksum-verified FairScan fixture in the debug app"
else
  echo "::error::Could not provision FairScan device test fixture"
  FAIL=1
fi
adb shell -T "rm -f $DEVICE_MODEL" || true
rm -f "$MODEL"
# beta.27: a stuck test must not eat the whole 90-minute job — stop after 45 minutes and keep what ran
timeout 2700 adb shell am instrument -w -r -e requireFairScan true -e class io.github.karlagathon.signumpdf.DeviceSmokeTest,io.github.karlagathon.signumpdf.InteractionTest,io.github.karlagathon.signumpdf.Release111Test,io.github.karlagathon.signumpdf.Release123FormTest,io.github.karlagathon.signumpdf.Release123PerfTest,io.github.karlagathon.signumpdf.Release124UnicodeTest,io.github.karlagathon.signumpdf.ReaderSyncTest,io.github.karlagathon.signumpdf.Release1210b29ScannerTest,io.github.karlagathon.signumpdf.ScannerBuild30DeviceTest,io.github.karlagathon.signumpdf.Beta137ScannerTest,io.github.karlagathon.signumpdf.Beta137DetectionBenchmark,io.github.karlagathon.signumpdf.Beta137EditTest \
  "$DBG.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/instrumentation.txt" 2>&1
tail -n 100 "$OUT/instrumentation.txt"
if ! grep -q "^OK (" "$OUT/instrumentation.txt"; then echo "::error::Instrumented device tests failed"; FAIL=1; fi
adb exec-out run-as "$DBG" tar -cf - -C files screens > "$OUT/screens.tar" 2>/dev/null && tar -xf "$OUT/screens.tar" -C "$OUT/screenshots" --strip-components=1 || echo "no screenshots pulled"
rm -f "$OUT/screens.tar"
adb logcat -d > "$OUT/logcat-debug.txt" || true
if grep -E "FATAL EXCEPTION" -A3 "$OUT/logcat-debug.txt" | grep -q "signumpdf"; then echo "::error::Crash in debug run"; FAIL=1; fi
adb uninstall "$DBG.test" >/dev/null 2>&1 || true
adb uninstall "$DBG" >/dev/null 2>&1 || true

# ---------------------------------------------------------------- 2) release APK (minified, SIGNUM-signed) smoke test
phase release-and-upgrades
RAPK=$(ls dist/*.apk 2>/dev/null | head -1)
# ---------------------------------------------------------------- 1b) in-place update from the previous stable APK (same key)
TARGET_VERSION=$(sed -n "s/.*versionName='\([^']*\)'.*/\1/p" dist/PACKAGE_INFO.txt | head -1)
check_upgrade() {
  local baseline="$1" old_version="$2" log="$3"
  adb uninstall "$REL" >/dev/null 2>&1 || true
  if ! adb install "$baseline" > "$log" 2>&1 ||
     ! adb shell dumpsys package "$REL" | grep -m1 -F "versionName=$old_version" >> "$log"; then
    echo "::error::Upgrade baseline $old_version did not install"
    FAIL=1
    return
  fi
  adb shell am start -W -n "$REL/.MainActivity" >> "$log"
  sleep 6
  adb shell input keyevent 3
  if ! adb install -r "$RAPK" >> "$log" 2>&1 ||
     ! adb shell dumpsys package "$REL" | grep -m1 -Fx "    versionName=$TARGET_VERSION" >> "$log"; then
    echo "::error::In-place update from $old_version failed"
    FAIL=1
    return
  fi
  adb shell am start -W -n "$REL/.MainActivity" >> "$log"
  sleep 6
  adb exec-out screencap -p > "$OUT/screenshots/19_after_update_from_$old_version.png"
  if adb shell pidof "$REL" >/dev/null; then
    echo "update from $old_version: OK" | tee -a "$log"
  else
    echo "::error::Updated app did not launch after upgrading $old_version"
    FAIL=1
  fi
}
if [ -n "$RAPK" ]; then
  if git fetch -q origin apk-drop-out 2>/dev/null; then
    rm -f "$OUT/prev.apk"
    for p in $(git ls-tree --name-only FETCH_HEAD | sort); do
      case "$p" in *.apk) git show "FETCH_HEAD:$p" > "$OUT/prev.apk" ;; *.apk.part*) git show "FETCH_HEAD:$p" >> "$OUT/prev.apk" ;; esac
    done
    check_upgrade "$OUT/prev.apk" 1.1.1 "$OUT/upgrade.txt"; rm -f "$OUT/prev.apk"
  else
    echo "::error::SIGNUM 1.1.1 upgrade baseline unavailable"
    FAIL=1
  fi
  check_upgrade baseline-112/SIGNUM-PDF-v1.1.2-TEST.apk 1.1.2 "$OUT/upgrade-112.txt"
  check_upgrade baseline-113/SIGNUM-PDF-v1.1.3-TEST.apk 1.1.3 "$OUT/upgrade-113.txt"
  check_upgrade baseline-114/SIGNUM-PDF-v1.1.4-TEST.apk 1.1.4 "$OUT/upgrade-114.txt"
  check_upgrade baseline-115/SIGNUM-PDF-v1.1.5-TEST.apk 1.1.5 "$OUT/upgrade-115.txt"
  check_upgrade baseline-116/SIGNUM-PDF-v1.1.6-TEST.apk 1.1.6 "$OUT/upgrade-116.txt"
  if [ "$TARGET_VERSION" != "1.2.0" ]; then   # every release after 1.2.0 must update in place from the accepted 1.2.0
    check_upgrade baseline-120/SIGNUM-PDF-v1.2.0-TEST.apk 1.2.0 "$OUT/upgrade-120.txt"
  fi
  check_upgrade baseline-117/SIGNUM-PDF-v1.1.7-TEST.apk 1.1.7 "$OUT/upgrade-117.txt"
  if [ "$TARGET_VERSION" != "1.2.2" ] && [ -f baseline-122/SIGNUM-PDF-v1.2.2-TEST.apk ]; then   # 1.2.3+: update from installed 1.2.2
    check_upgrade baseline-122/SIGNUM-PDF-v1.2.2-TEST.apk 1.2.2 "$OUT/upgrade-122.txt"
  fi
  if [ -f baseline-123/SIGNUM-PDF-v1.2.3-TEST.apk ]; then   # 1.2.4: signed update from the 1.2.3 build
    check_upgrade baseline-123/SIGNUM-PDF-v1.2.3-TEST.apk 1.2.3 "$OUT/upgrade-123.txt"
  fi
  if [ -f baseline-124/SIGNUM-PDF-v1.2.4-TEST.apk ]; then   # 1.2.5: signed update from the 1.2.4 build
    check_upgrade baseline-124/SIGNUM-PDF-v1.2.4-TEST.apk 1.2.4 "$OUT/upgrade-124.txt"
  fi
  if [ -f baseline-125/SIGNUM-PDF-v1.2.5-TEST.apk ]; then   # 1.2.6: signed update from the 1.2.5 build
    check_upgrade baseline-125/SIGNUM-PDF-v1.2.5-TEST.apk 1.2.5 "$OUT/upgrade-125.txt"
  fi
  if [ -f baseline-126/SIGNUM-PDF-v1.2.6-TEST.apk ]; then   # 1.2.7: signed update from the 1.2.6 Stable build
    check_upgrade baseline-126/SIGNUM-PDF-v1.2.6-TEST.apk 1.2.6 "$OUT/upgrade-126.txt"
  fi
  if [ -f baseline-127/SIGNUM-PDF-v1.2.7-TEST.apk ]; then   # 1.2.8: signed update from the 1.2.7 Stable build
    check_upgrade baseline-127/SIGNUM-PDF-v1.2.7-TEST.apk 1.2.7 "$OUT/upgrade-127.txt"
  fi
  if [ "$TARGET_VERSION" = "1.3.0" ]; then
    check_upgrade baseline-1211/SIGNUM-PDF-v1.2.11-TEST.apk 1.2.11 "$OUT/upgrade-1211.txt"
  fi
fi
phase cold-start
# ---------------------------------------------------------------- 1c) 1.2.3 item 13: cold start + memory, 1.2.2 baseline vs now
perf_app() {
  local label="$1" apk="$2"
  adb uninstall "$REL" >/dev/null 2>&1 || true
  if ! adb install "$apk" >/dev/null 2>&1; then echo "$label: install failed" | tee -a "$OUT/perf.txt"; return; fi
  adb shell am start -W -n "$REL/.MainActivity" >/dev/null; sleep 6; adb shell input keyevent 3
  for i in 1 2 3; do
    adb shell am force-stop "$REL"; sleep 2
    t=$(adb shell am start -W -n "$REL/.MainActivity" | tr -d '\r' | sed -n 's/^TotalTime: *//p')
    sleep 5
    pss=$(adb shell dumpsys meminfo "$REL" | tr -d '\r' | sed -n 's/^ *TOTAL PSS: *\([0-9]*\).*/\1/p; s/^ *TOTAL *\([0-9][0-9]*\) .*/\1/p' | head -1)
    echo "$label cold start #$i: ${t} ms, total PSS ${pss} KB" | tee -a "$OUT/perf.txt"
  done
}
if [ -n "$RAPK" ]; then
  [ -f baseline-122/SIGNUM-PDF-v1.2.2-TEST.apk ] && perf_app "1.2.2 (baseline)" baseline-122/SIGNUM-PDF-v1.2.2-TEST.apk
  [ -f baseline-123/SIGNUM-PDF-v1.2.3-TEST.apk ] && perf_app "1.2.3 (baseline)" baseline-123/SIGNUM-PDF-v1.2.3-TEST.apk
  [ -f baseline-124/SIGNUM-PDF-v1.2.4-TEST.apk ] && perf_app "1.2.4 (baseline)" baseline-124/SIGNUM-PDF-v1.2.4-TEST.apk
  [ -f baseline-125/SIGNUM-PDF-v1.2.5-TEST.apk ] && perf_app "1.2.5 (baseline)" baseline-125/SIGNUM-PDF-v1.2.5-TEST.apk
  [ -f baseline-126/SIGNUM-PDF-v1.2.6-TEST.apk ] && perf_app "1.2.6 (baseline)" baseline-126/SIGNUM-PDF-v1.2.6-TEST.apk
  [ -f baseline-127/SIGNUM-PDF-v1.2.7-TEST.apk ] && perf_app "1.2.7 (baseline)" baseline-127/SIGNUM-PDF-v1.2.7-TEST.apk
  perf_app "$TARGET_VERSION" "$RAPK"
fi
if [ -n "$RAPK" ]; then
  adb logcat -c || true
  adb install -r "$RAPK" > "$OUT/release-install.txt" 2>&1; cat "$OUT/release-install.txt"
  grep -q Success "$OUT/release-install.txt" || { echo "::error::Release APK install failed"; FAIL=1; }
  adb shell am start -W -n "$REL/.MainActivity" | tee "$OUT/release-start.txt"
  sleep 8
  adb shell input keyevent 4 >/dev/null 2>&1; adb shell am start -W -n "$REL/.MainActivity" >/dev/null; sleep 4
  adb exec-out screencap -p > "$OUT/screenshots/20_release_home.png"
  # open a real PDF through Android's MediaStore content URI (ACTION_VIEW), as another app would
  adb push app/src/androidTest/assets/sample.docx /sdcard/Download/smoke.docx >/dev/null 2>&1 || true
  cp "$OUT/../dist/engine-output/docx.pdf" "$OUT/smoke.pdf" 2>/dev/null || cp app/build/test-output/docx.pdf "$OUT/smoke.pdf" 2>/dev/null || true
  if [ -f "$OUT/smoke.pdf" ]; then
    adb push "$OUT/smoke.pdf" /sdcard/Download/smoke.pdf >/dev/null
    sleep 4
    ID=$(adb shell content query --uri content://media/external/file --projection _id --where "_display_name=\'smoke.pdf\'" | grep -o "_id=[0-9]*" | head -1 | cut -d= -f2)
    echo "media id: $ID"
    if [ -n "$ID" ]; then
      adb shell am start -W -a android.intent.action.VIEW -t application/pdf -d "content://media/external/file/$ID" --grant-read-uri-permission -n "$REL/.MainActivity" | tee "$OUT/release-view.txt"
      sleep 7
      adb exec-out screencap -p > "$OUT/screenshots/21_release_open_via_view_intent.png"
    else
      echo "release VIEW-intent check skipped: file not indexed by MediaStore" | tee -a "$OUT/release-notes.txt"
    fi
  fi
  PID=$(adb shell pidof "$REL" | tr -d '\r')
  echo "release pid: ${PID:-none}" | tee -a "$OUT/release-notes.txt"
  [ -n "$PID" ] || { echo "::error::Release app not running after launch"; FAIL=1; }
  adb logcat -d > "$OUT/logcat-release.txt" || true
  if grep -E "FATAL EXCEPTION" -A3 "$OUT/logcat-release.txt" | grep -q "signumpdf"; then echo "::error::Crash in release run"; FAIL=1; fi
  adb shell dumpsys package "$REL" | grep -E "versionName|versionCode|targetSdk|minSdk|requested permissions" -A0 > "$OUT/release-package.txt" || true
  # This is the disposable CI emulator. Start with empty app data for the first-run language prompt.
  adb shell pm clear "$REL" > "$OUT/fresh-install-language.txt"
  adb shell am start -W -n "$REL/.MainActivity" >> "$OUT/fresh-install-language.txt"
  sleep 5
  adb shell uiautomator dump /sdcard/signum-language.xml >> "$OUT/fresh-install-language.txt" 2>&1
  adb exec-out cat /sdcard/signum-language.xml > "$OUT/fresh-install-language.xml"
  if grep -Fq 'text="Language"' "$OUT/fresh-install-language.xml" &&
     grep -Fq 'text="Bosanski"' "$OUT/fresh-install-language.xml" &&
     grep -Fq 'text="Deutsch"' "$OUT/fresh-install-language.xml" &&
     grep -Fq 'text="System"' "$OUT/fresh-install-language.xml"; then
    echo "first-run language prompt: OK" >> "$OUT/fresh-install-language.txt"
  else
    echo "::error::First-run language prompt was not visible"
    FAIL=1
  fi
  adb exec-out screencap -p > "$OUT/screenshots/22_first_run_language.png"
  if ! python3 .github/scripts/scanner-release-smoke.py "$OUT" > "$OUT/release-opencv-offline.txt" 2>&1; then
    cat "$OUT/release-opencv-offline.txt"
    FAIL=1
  fi
else
  echo "::warning::release APK not available for smoke test"; FAIL=1
fi

echo "emulator checks failed=$FAIL"
exit $FAIL
