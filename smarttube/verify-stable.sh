#!/usr/bin/env bash
# Compatibility probe only. No signing key, deployment or write access to GitHub.
set -euo pipefail
d=$(cd "$(dirname "$0")" && pwd)
tools=$(realpath "$1")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
curl -fsSL --retry 2 https://api.github.com/repos/yuliskov/SmartTube/releases/latest -o release.json
python3 - <<'PY'
import json,re,hashlib,subprocess
release=json.load(open('release.json'))
tag=release['tag_name']
assert re.fullmatch(r'[0-9]+\.[0-9]+s',tag)
version=tag[:-1]
name=f'SmartTube_stable_{version}_universal.apk'
asset,=[a for a in release['assets'] if a['name']==name]
url=f'https://github.com/yuliskov/SmartTube/releases/download/{tag}/{name}'
assert url==asset['browser_download_url']
subprocess.run(['curl','-fsSL','--retry','2',url,'-o','upstream.apk'],check=True)
digest=hashlib.sha256(open('upstream.apk','rb').read()).hexdigest()
assert asset['digest']=='sha256:'+digest
print(name,digest)
PY
apksigner verify --print-certs upstream.apk >cert
grep -Fx 'Signer #1 certificate SHA-256 digest: 109735aa24fe85e2e1623ebb3b1ecc4bf4263f4c6374e4411d646bfa2eda482a' cert
"$d/build.sh" "$tools" "$tmp/check.mpp"
java -jar "$tools/morphe.jar" patch -p check.mpp --exclusive -e "SmartTube Visual Segments" \
    --unsigned -f -o checked.apk -r patch.json upstream.apk
python3 - <<'PY'
import json
r=json.load(open('patch.json'))
assert r['packageName']=='org.smarttube.stable' and r['success'] and not r['failedPatches']
assert r['appliedPatches']==['SmartTube Visual Segments']
PY
javac -cp "$tools/morphe.jar" -d . "$d/tests/CheckDex.java"
java -cp ".:$tools/morphe.jar" CheckDex checked.apk
echo 'Structural checks passed. Run playback tests before expanding the version list.'
