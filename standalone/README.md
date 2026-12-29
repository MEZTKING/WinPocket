# Building the standalone preview

Use Linux with a JDK (tested with Java 21), Python 3, curl, dpkg-deb, readelf, zip, Android platform 32 and Android build tools providing aapt, d8, zipalign and apksigner on PATH. Work in this directory.

```sh
export ANDROID_JAR="$ANDROID_HOME/platforms/android-32/android.jar"
python3 fetch.py
bash build.sh
bash test.sh
```

The APK targets API 35. Output is out/WinPocket.apk. The default preview signer is temporary. For a stable private signer supply KEYSTORE and STOREPASS. Do not commit credentials. Rebuilt signatures and archive timestamps will differ.

The app starts the packaged ARM64 ELF loader from the installed native library directory. Engine.java maps the packaged filenames to their library names, manages the virtual disk and starts swtpm and QEMU. Main.java handles ISO import, controls and startup diagnostics. Rfb.java implements local RFB 3.8. The app never downloads executable code at runtime.

## Dependencies and source

The APK includes Android-compatible glibc 2.44 from the [locked runtime package](android.lock) and unmodified Debian ARM64 programs, libraries and firmware under their respective licences. See assets/notices inside the APK for individual copyright notices, [file mapping](components.json), [binary packages](binary.lock) and [additional notice packages](notices.lock). The two extra packages supply copyright texts referenced by symlinks. The build downloads and checks each package against the locked SHA-256. Package hashes were taken from Debian trixie metadata checked against its signed InRelease.

[Corresponding sources](source.lock) lists the Debian source descriptions, upstream archives and packaging patches with download URLs and SHA-256 hashes. Download them with the following command.

```sh
python3 fetch.py --sources
```

Use dpkg-source -x on a downloaded .dsc in cache/source, then follow that source package's debian/rules and Build-Depends for ARM64. If a mirror rotates an old package, retrieve the same version from snapshot.debian.org and verify the digest before placing it in the cache.

## Test boundaries

test.sh runs host-side Java tests and checks the signed APK contents when available. Smoke.java is a separate manual RFB client test. Give it a test QEMU VNC listener on loopback port 5907 and its eight-character test password on stdin. The client sends a pointer move and Space, so use a disposable VM. Android launch, TPM connectivity and Windows Setup require a separate device test.

### Runtime change in 0.3.1

The loader, libc and libm are replaced at packaging time with the unmodified files identified in [android-runtime.txt](android-runtime.txt). See that file for the build patches and source archive. The Android package paths in components.json refer to the extracted build inputs. The APK uses its own native library directory on the device. Build on Debian with the base-files common licence texts available. No Termux installation on the phone is required.
