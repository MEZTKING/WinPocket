# WinPocket 0.3.2 • Android build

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
