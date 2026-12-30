# WinPocket 0.10.1 • Android build

Use Linux with JDK 21, Python 3, curl, dpkg-deb, readelf, zip, Android SDK platform 32 and Android build tools providing aapt, d8, zipalign and apksigner. Work from this directory.

```sh
export ANDROID_JAR="$ANDROID_HOME/platforms/android-32/android.jar"
python3 fetch.py
bash build.sh
bash test.sh
```

The target is API 35. The output is out/WinPocket.apk. By default the preview key is temporary. For update continuity use a private KEYSTORE and STOREPASS. Keep the key and its password out of version control.

The build fetches pinned packages, verifies SHA-256 and collects the native library closure. The APK contains unmodified Android ARM64 PIE executables, supporting libraries and firmware. The Termux package paths in components.json refer to build inputs. No Termux app, root access or separate viewer is required. The executable interpreter is /system/bin/linker64. Android supplies libc, libm, libdl and liblog. The child processes use app-private links to libraries installed in nativeLibraryDir. No executable files are fetched at app startup.

See [runtime sources](SOURCES.md), [binary package hashes](binary.lock), [path mapping](components.json) and the APK's assets/notices. The two build checks are host-side unit tests and APK content/signature verification. Smoke.java can exercise an isolated QEMU RFB listener on loopback port 5907 using a test password on stdin. It sends Space and a pointer event. Test with a blank VM.

## Publishing an update

Use the original private release KEYSTORE and STOREPASS. The temporary preview signer cannot update the public build. Verify the SHA-256 certificate fingerprint with apksigner verify --print-certs. The release fingerprint is 0c011d30d7910e9cbeb02056aafee8b3effa1bf06a26ca371db230905098546b.

Keep package io.meztking.winpocket.local and the provider authority unchanged. Increase versionCode, change versionName and the visible version labels, then build and test. Copy the signed APK to downloads/WinPocket-X.Y.Z.apk. With Android build tools on PATH, run the following from the repository root with the actual name.

```sh
python3 standalone/manifest.py downloads/WinPocket-X.Y.Z.apk >update.tmp && mv update.tmp update.txt
sha256sum downloads/*.apk >SHA256SUMS
```

Publish the APK before or together with update.txt. The updater fetches this file over HTTPS only on request. The fields are version code, version name, byte count and SHA-256. It accepts a newer version only after checking the download and matching the installed package and signing certificate. A private content provider shares only the staged APK with Android's installer. A denied permission or dismissed confirmation leaves the current installation in place.

### Backup download

To support a second download route, split the same signed APK into 4 MiB pieces named with sequential suffixes .part0, .part1, etc. Publish a matching update-parts.txt alongside these pieces. The updater chooses the higher version from the two manifests and verifies the assembled APK against the complete hash, package, version and signer. Always publish the full APK before updating update.txt for older clients.
