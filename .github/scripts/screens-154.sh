#!/usr/bin/env bash
# Smart Read and the marking bar on the emulator: results and pictures into emu-out/
set -u
OUT=emu-out; mkdir -p "$OUT/screenshots"; DBG=io.github.karlagathon.signumpdf.debug
adb wait-for-device
adb shell settings put global hide_error_dialogs 1 || true
sleep 15; adb logcat -c || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 1500 adb shell am instrument -w -r -e class io.github.karlagathon.signumpdf.SmartRead154Test "$DBG.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/instrumentation.txt" 2>&1
tail -n 80 "$OUT/instrumentation.txt"
adb exec-out run-as "$DBG" tar -cf - -C files screens > "$OUT/s.tar" && tar -xf "$OUT/s.tar" -C "$OUT/screenshots" --strip-components=1; rm -f "$OUT/s.tar"
adb logcat -d > "$OUT/logcat.txt" || true
grep -A25 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -60
grep -q "^OK (" "$OUT/instrumentation.txt"
