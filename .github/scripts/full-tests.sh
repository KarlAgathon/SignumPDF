#!/usr/bin/env bash
# every device test on its own: one that hangs or fails does not take the others with it
set -u
NAME=$1; OUT=emu-out; mkdir -p "$OUT/screenshots"; FAIL=0; A="timeout 90 adb"
DBG=io.github.karlagathon.signumpdf.debug
adb wait-for-device
$A shell settings put system screen_off_timeout 1800000; $A shell input keyevent 82; $A shell settings put global hide_error_dialogs 1
$A shell settings put secure immersive_mode_confirmations confirmed; sleep 15
if [ "$NAME" = release ]; then timeout 2400 python3 .github/scripts/release-use.py "$OUT" "$RUNNER_TEMP/rel/old.apk" "$RUNNER_TEMP/rel/new.apk"; exit $?; fi
timeout 300 adb install -r app/build/outputs/apk/debug/app-debug.apk; timeout 300 adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
M=$(mktemp); if curl -fLsS --retry 2 'https://github.com/pynicolas/fairscan-segmentation-model/releases/download/v1.2.0/fairscan-segmentation-model.tflite' > "$M" && echo "96e14d7e610dd0c27b768b228fbc553b4ec119ebe68f3a3594029a25400691d2  $M" | sha256sum -c -; then
  $A push "$M" /data/local/tmp/f.tflite; $A shell -T "cat /data/local/tmp/f.tflite | run-as $DBG sh -c 'mkdir -p files && cat > files/fairscan-test.tflite'"; fi
for G in $2; do
  C=${G%%:*}; P=""; case "$G" in *:*) P=${G#*:};; esac
  F=app/src/androidTest/java/io/github/karlagathon/signumpdf/$C.kt
  LIST=$(grep -A1 "@Test" "$F" | grep -oE "@Test fun +[A-Za-z0-9_]+" | awk '{print $3}')
  N=$(echo "$LIST" | wc -l); H=$(((N + 1) / 2))
  case "$P" in 1) LIST=$(echo "$LIST" | head -$H);; 2) LIST=$(echo "$LIST" | tail -n +$((H + 1)));; ?*) LIST=$(echo "$LIST" | grep -E "^[$P]_");; esac
  case "$C" in Release123PerfTest) LIST="$LIST $LIST $LIST $LIST $LIST $LIST";; Update158Test) LIST="$LIST b_sortBar b_sortBar b_sortBar";; esac
  for T in $LIST; do
    $A logcat -c
    timeout 900 adb shell am instrument -w -e requireFairScan true -e class "io.github.karlagathon.signumpdf.$C#$T" "$DBG.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/one.txt" 2>&1
    if grep -q "^OK (" "$OUT/one.txt"; then echo "ok    $C#$T" | tee -a "$OUT/result.txt"; else
      FAIL=1; echo "FAIL  $C#$T" | tee -a "$OUT/result.txt"; { echo "== $C#$T"; grep -vE "^\s+at (androidx|java|org|kotlin|android|dalvik)" "$OUT/one.txt" | head -c 2500; grep -B2 -A45 "Detected multithreaded" "$OUT/one.txt" | cut -c1-240 | head -120; $A logcat -d -s SIGNUMTEST:I | cut -c1-420 | tail -90; $A logcat -d | grep -A45 -E "FATAL EXCEPTION|Fatal signal|OutOfMemory" | head -70; } >> "$OUT/failures.txt"
      I=$((${I:-0} + 1)); cp "$OUT/one.txt" "$OUT/raw-$I-$T.txt"; timeout 60 adb logcat -d -v threadtime | grep -E "SIGDIAG|AndroidRuntime|SIGNUMTEST" | head -400 > "$OUT/log-$I-$T.txt"
      timeout 60 adb exec-out screencap -p > "$OUT/screenshots/$C-$T.png"; $A shell am force-stop "$DBG"
      $A shell true || { echo "the emulator is gone" | tee -a "$OUT/result.txt"; exit 1; }
    fi
  done
done
timeout 120 adb exec-out run-as "$DBG" tar -cf - -C files screens > "$OUT/s.tar" && tar -xf "$OUT/s.tar" -C "$OUT/screenshots" --strip-components=1; rm -f "$OUT/s.tar" "$OUT/one.txt"
exit $FAIL
