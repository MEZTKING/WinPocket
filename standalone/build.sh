#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?Set ANDROID_JAR to the Android 32 platform android.jar}"
mkdir -p out
python3 setup.py
python3 resolver.py
temp=$(mktemp -d)
trap 'rm -rf "$temp"' EXIT
javac -source 8 -target 8 -classpath "$ANDROID_JAR" -d "$temp" Rfb.java Main.java Engine.java Resolver.java Provision.java Storage.java Touch.java Archive.java AutoProfile.java DvdBoot.java DesktopInput.java UpdateInfo.java UpdateStream.java UpdateFile.java Updater.java
d8 --min-api 29 --lib "$ANDROID_JAR" --output "$temp" "$temp"/io/meztking/winpocket/*.class
aapt package -f -M AndroidManifest.xml -I "$ANDROID_JAR" -S res -A assets -F "$temp/app.apk"
(cd "$temp" && zip -q app.apk classes.dex)
(cd native && zip -q "$temp/app.apk" lib/arm64-v8a/*.so)
zipalign -f 4 "$temp/app.apk" "$temp/aligned.apk"
if [[ -z "${KEYSTORE:-}" ]]; then
    KEYSTORE="$temp/preview.p12"
    export STOREPASS="$(head -c 24 /dev/urandom | base64)"
    keytool -genkeypair -keystore "$KEYSTORE" -storepass:env STOREPASS -alias preview -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=WinPocket Preview"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out out/WinPocket.apk "$temp/aligned.apk"
apksigner verify --verbose out/WinPocket.apk
