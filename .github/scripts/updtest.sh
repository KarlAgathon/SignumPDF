#!/bin/bash
# not -e: every step is written down
O=$PWD/out; echo "mode $MODE $FROM"; W=$(cat /tmp/want); mkdir -p $O; P=io.github.karlagathon.signumpdf; S=$PWD/.github/scripts
exec > >(tee $O/steps.txt) 2>&1
$(command -v mitmdump || ls /opt/pipx_bin/mitmdump ~/.local/bin/mitmdump 2>/dev/null | head -1) -p 8088 -s $S/upd_mitm.py > $O/mitm.txt 2>&1 &
ls -l /tmp/old.apk
adb root; sleep 3; adb wait-for-device; adb shell getprop ro.product.cpu.abilist; adb shell getprop ro.build.version.release
C=$HOME/.mitmproxy/mitmproxy-ca-cert.pem; for i in $(seq 20); do [ -f $C ] && break; sleep 1; done
H=$(openssl x509 -inform PEM -subject_hash_old -in $C | head -1); cp $C /tmp/$H.0; adb push /tmp/$H.0 /data/local/tmp/
cat > /tmp/ca.sh <<X
A=/apex/com.android.conscrypt/cacerts; D=/system/etc/security/cacerts; T=/data/local/tmp/cc; rm -rf \$T; mkdir -p \$T
if [ -d \$A ]; then cp \$A/* \$T/; else cp \$D/* \$T/; fi
cp /data/local/tmp/$H.0 \$T/
mount -t tmpfs tmpfs \$D; cp \$T/* \$D/; chown root:root \$D/*; chmod 644 \$D/*; chcon u:object_r:system_file:s0 \$D \$D/*
if [ -d \$A ]; then mount --bind \$D \$A; for z in \$(pidof zygote64 zygote); do nsenter --mount=/proc/\$z/ns/mnt -- /bin/mount --bind \$D \$A; done; fi
ls \$D | wc -l
X
adb push /tmp/ca.sh /data/local/tmp/ca.sh; adb shell sh /data/local/tmp/ca.sh
adb shell settings put global http_proxy 10.0.2.2:8088
adb shell settings put global verifier_verify_adb_installs 0
adb install --abi arm64-v8a /tmp/old.apk; adb shell dumpsys package $P | grep -E "versionName|primaryCpuAbi" | head -3
adb shell pm grant $P android.permission.POST_NOTIFICATIONS; adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
adb logcat -c; adb logcat -v time > $O/logcat_all.txt &
n=0; look() { n=$((n+1)); adb exec-out screencap -p > $O/$(printf %02d $n)_$1.png; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > /tmp/u.xml; echo "[$(date +%T)] $1: $(grep -oE 'text="[^"]+"' /tmp/u.xml | cut -d'"' -f2 | head -45 | tr '\n' '|' | cut -c1-600)"; }
tap() { XY=$(python3 - "$1" "$2" <<'Y'
import re,sys
t=open('/tmp/u.xml',errors='ignore').read(); found=None
for m in re.finditer(r'<node [^>]*>',t):
    s=m.group(0)
    if re.search(r'(text|content-desc)="(?:%s)"'%sys.argv[1],s):
        a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s).groups())); found=((a[0]+a[2])//2,(a[1]+a[3])//2)
        if sys.argv[-1]!='last': break
if found: print(*found)
Y
); echo "tap $1 -> $XY"; [ -n "$XY" ] && adb shell input tap $XY; }
A=$(adb shell cmd package resolve-activity --brief $P | tail -1 | tr -d '\r'); adb shell am start -n $A --ez open_updates true; sleep 25; look start
tap "Continue"; sleep 5; look settings
for i in 1 2 3 4 5; do grep -q 'text="Updates"' /tmp/u.xml && break; adb shell input swipe 540 1900 540 400 $((120+i*60)); sleep 3; look scroll; done
tap "Updates"; sleep 6; look updates
[ "$MODE" = saver ] && { adb shell cmd battery unplug; adb shell cmd battery set level 40; adb shell settings put global low_power 1; adb shell cmd power set-mode 1; adb shell settings get global low_power; }
state() { adb shell "ls -l /data/data/$P/cache/updates; cat /data/data/$P/shared_prefs/stable_availability.xml | grep -vE 'manifest|notes' | tr -d '\n'"; echo; }
tap "Check for updates|Retry"; sleep 10; look checked; state; grep -q "Update now" /tmp/u.xml || { echo "NO OFFER"; tail -5 $O/mitm.txt; pkill -f "logcat -v time"; exit 0; }
tap "Update now"; T=$(date +%s)
for i in $(seq 1 60); do sleep 4; look run; [ $((i%4)) = 1 ] && state
  grep -q 'com.google.android.packageinstaller\|com.android.packageinstaller' /tmp/u.xml && { state
    if [ "$MODE" = slow ]; then for q in $(seq 1 40); do adb shell "while true; do :; done" >/dev/null 2>&1 & done; sleep 4; fi
    if [ "$MODE" = home ]; then adb shell input keyevent HOME; sleep 5; look home; adb shell am start -n $A; for q in 1 2 3; do sleep 2; look back; done; for q in $(seq 1 12); do grep -q packageinstaller /tmp/u.xml && break; tap "Show Android.*" last; sleep 4; look again; done; fi
    if [ "$MODE" = twice ]; then tap "Cancel"; sleep 4; look cancelled; tap "Install|Update now|Retry" last; for q in 1 2 3 4; do sleep 3; look second; grep -q packageinstaller /tmp/u.xml && break; done; fi
    tap "Update|Install"; for q in 1 2 3 4 5 6 7 8; do sleep 1; adb exec-out screencap -p > $O/q$q.png; done; look question; break; }
  grep -q "could not be completed" /tmp/u.xml && { echo "FAILED after $(( $(date +%s)-T )) s"; state; break; }
done
for i in $(seq 1 24); do sleep 5; V=$(adb shell dumpsys package $P | grep -m1 versionName); echo "$V"; case "$V" in *$W*) echo "UPDATED OK"; break;; esac; done; look end; state
adb shell dumpsys package $P | grep -m1 versionName
grep -E "PackageInstaller|PackageManager|signumpdf|AndroidRuntime|InstallRepository|installd" $O/logcat_all.txt | tail -400 > $O/logcat.txt; rm $O/logcat_all.txt; [ $(ls $O/*.png | wc -l) -gt 30 ] && ls $O/*_run.png | awk 'NR%3' | xargs rm -f
exit 0
