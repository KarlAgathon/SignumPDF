#!/bin/bash
# fetches the signed builds named in runs.txt (new180=<run>, next=<run>) and writes the manifest the app will be shown
set -e
. .github/scripts/runs.txt; S=$PWD/.github/scripts
get() { mkdir -p /tmp/$2; gh run download $1 -R KarlAgathon/SignumPDF -D /tmp/$2; find /tmp/$2 -name "*.apk" | grep -vi "debug\|armeabi\|androidTest" | head -1; }
B=$(get $next b); echo "next: $B"; curl -sL -o /tmp/old.apk https://github.com/KarlAgathon/SignumPDF/releases/download/v1.8.0/SIGNUM-PDF-v1.8.0-STABLE.apk; cp "$B" /tmp/new.apk; V=1.8.1; C=176
echo $V > /tmp/want; ls -l /tmp/old.apk /tmp/new.apk
curl -sL -o /tmp/stable.json https://raw.githubusercontent.com/KarlAgathon/SignumPDF-updates/main/stable.json
python3 - $V $C $S/upd-stable.json <<'P'
import json,sys,hashlib,os
v,c,o=sys.argv[1:]; d=json.load(open('/tmp/stable.json')); b=open('/tmp/new.apk','rb').read(); h=hashlib.sha256(b).hexdigest(); u=f'https://github.com/KarlAgathon/SignumPDF/releases/download/v{v}/SIGNUM-PDF-v{v}-STABLE.apk'
d.update(versionCode=int(c),versionName=v,apkUrl=u,sha256=h,sizeBytes=len(b)); d['abis']={'arm64-v8a':dict(apkUrl=u,sha256=h,sizeBytes=len(b))}; json.dump(d,open(o,'w')); print(v,c,len(b),h)
P
