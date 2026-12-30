#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" Engine.java Resolver.java ResolverTest.java RepairTest.java Provision.java Storage.java Touch.java MobileTest.java Archive.java AutoProfile.java ProfileTest.java TransferTest.java DvdBoot.java DesktopInput.java UpdateInfo.java UpdateStream.java UpdateTest.java EngineTest.java Rfb.java Smoke.java
java -cp "$tmp" io.meztking.winpocket.ResolverTest
java -cp "$tmp" io.meztking.winpocket.RepairTest "$tmp"
python3 repairtest.py "$tmp"
java -cp "$tmp" io.meztking.winpocket.ProfileTest
java -cp "$tmp" io.meztking.winpocket.MobileTest
java -cp "$tmp" io.meztking.winpocket.TransferTest ${TPM_SAMPLE:+"$TPM_SAMPLE"}
java -cp "$tmp" io.meztking.winpocket.EngineTest "$PWD/native/lib/arm64-v8a"
java -cp "$tmp" io.meztking.winpocket.UpdateTest
if [[ -f out/WinPocket.apk ]]; then
    apksigner verify out/WinPocket.apk
    python3 - <<'PY'
from pathlib import Path
from zipfile import ZipFile
with ZipFile('out/WinPocket.apk') as apk:
    for f in Path("native/lib/arm64-v8a").glob("*.so"):
        assert apk.read(str(f.relative_to('native')))==f.read_bytes()
    for f in Path('assets').rglob('*'):
        if f.is_file():assert apk.read(str(f))==f.read_bytes()
    print('APK runtime and assets match staging files.')
PY
fi
