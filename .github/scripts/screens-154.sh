#!/usr/bin/env bash
# Smart Read and the marking bar on the emulator: results and pictures into emu-out/. Each test runs alone.
set -u
OUT=emu-out; mkdir -p "$OUT/screenshots"; DBG=io.github.karlagathon.signumpdf.debug; FAIL=0
A="timeout 90 adb"
$A wait-for-device
$A shell settings put global hide_error_dialogs 1 || true
$A shell settings put secure immersive_mode_confirmations confirmed || true
sleep 15; $A logcat -c || true
timeout 300 adb install -r app/build/outputs/apk/debug/app-debug.apk
timeout 120 adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -v time > "$OUT/logcat.txt" 2>/dev/null &
for T in Update163Test#a_camera Update163Test#b_fourPoints Update163Test#c_smallPictures BIG:Update163Test#a_camera TAB:Update163Test#a_camera L_de:Update163Test#a_camera L_bs:Update163Test#a_camera Update158Test#c_scannerSettings Update158Test#d_whatAreYouScanning Update158Test#e_takePictures Update160Test#e_afterTheShot Update160Test#f_settings Update160Test#h_theButtonAlwaysTakes; do
  # the size of a 10 inch tablet: 800 x 1280 dp
  case "$T" in TAB:*) $A shell wm size 1200x1920; $A shell wm density 240; T=${T#TAB:};; *) $A shell wm size reset; $A shell wm density reset;; esac
  case "$T" in L_*) $A shell cmd locale set-app-locales "$DBG" --locales "$(echo "${T%%:*}" | cut -c3-)"; T=${T#*:};; *) $A shell cmd locale set-app-locales "$DBG" --locales "";; esac
  sleep 3
  case "$T" in BIG:*) $A shell settings put system font_scale 1.3; T=${T#BIG:};; *) $A shell settings put system font_scale 1.0;; esac
  # the page turns only when the phone has its animations on
  case "$T" in *turningPages*) V=1.0;; *) V=0;; esac
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do $A shell settings put global $k $V; done
  echo "== $T" | tee -a "$OUT/instrumentation.txt"
  # when a test hangs: where the threads of the app are
  ( sleep 600; adb exec-out screencap -p > "$OUT/screenshots/HANG.png"; adb root; sleep 4; P=$(adb shell pidof "$DBG"); adb shell debuggerd -j "$P" 2>&1 | grep -A40 -E "\"main\"|Instr" | head -150 > "$OUT/hang.txt" ) &
  H=$!
  timeout 900 adb shell am instrument -w -e class "io.github.karlagathon.signumpdf.$T" "$DBG.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/one.txt" 2>&1
  kill $H 2>/dev/null
  cat "$OUT/hang.txt" >> "$OUT/one.txt" 2>/dev/null; rm -f "$OUT/hang.txt"
  cat "$OUT/one.txt" >> "$OUT/instrumentation.txt"; head -c 3000 "$OUT/one.txt"; grep -q "^OK (" "$OUT/one.txt" || FAIL=1
  $A exec-out run-as "$DBG" tar -cf - -C files screens > "$OUT/s.tar" && tar -xf "$OUT/s.tar" -C "$OUT/screenshots" --strip-components=1
  rm -f "$OUT/s.tar"
done
tail -40 "$OUT/logcat.txt" > "$OUT/last.txt"; grep -E "S154|OutOfMemory|Fatal signal|signumpdf.*died" "$OUT/logcat.txt" | tail -60 > "$OUT/notes.txt"
grep -A25 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -60 | tee "$OUT/crashes.txt"; rm -f "$OUT/logcat.txt" "$OUT/one.txt"; kill %1 2>/dev/null
exit $FAIL
