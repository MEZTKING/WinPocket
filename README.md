# WinPocket for Android

[Download the signed preview APK](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket.apk) · [SHA-256](SHA256SUMS) · [Launcher source](assets/WinPocket.sh)

**Experimental 0.2.0.** The app sets up a local x64 virtual PC through Termux and displays it on the phone. The desktop PC can stay off. This is a new installation with a separate disk. There is no automatic copy of your PC, apps, files or Windows licence.

## Start here

1. Install the APK and [Termux from F-Droid](https://f-droid.org/packages/com.termux/). Open Termux once and wait for its initial setup.
2. In WinPocket tap **Prepare and test**. Long-press in Termux, paste the copied command and hit Enter. The long string is the compressed copy of the bundled shell script. The command writes it to ~/.winpocket/launch.sh, installs Debian and its packages, then runs the firmware test. Allow storage access when prompted. Keep Termux running.
3. Return to WinPocket, tap **Connect to local display** and type the eight-character password shown in Termux. A firmware or PXE screen is expected during this 90-second test. If it times out, tap **Repeat 90-second test** and paste again. Resolve any errors before downloading Windows.
4. Save the [official Microsoft x64 ISO](https://www.microsoft.com/software-download/windows11) as **Download/Win11.iso** in internal storage. Verify the download with Microsoft's published hash. Leave at least 90 GiB free after the download. Use your own Windows licence. Internet is needed for downloads and may be required by Windows setup.
5. Tap **Boot installation DVD**, paste in Termux, then connect with the new password. Press **Space** on the first DVD prompt only. If missed, use Esc and the firmware Boot Manager to select the DVD. Install on the 80 GiB virtual disk. Complete Microsoft's setup yourself. Do not start a second VM during reboots.
6. Shut down inside Windows. For later sessions use **Start installed Windows**, paste and connect. The toolbar scrolls sideways. Use landscape, tap or drag, and use **Type** for printable US keyboard text. The viewer can be disconnected without powering down the VM.

## What runs where

The APK includes the launcher and a loopback-only Java RFB viewer. QEMU, OVMF, swtpm and Debian are downloaded into Termux. The app copies commands for you to run explicitly. No root, external PC, separate viewer, GitHub Actions or public VNC port is needed. The Android INTERNET permission enables the viewer socket. The guest has outbound networking through QEMU user networking. Avoid untrusted apps on the same device. VNC is local and unencrypted.

The guest uses two emulated cores, 4 GiB RAM, standard VGA, USB tablet and a sparse disk that can grow to 80 GiB. Expect very slow installation and high battery use. No accelerated 3D, sound, camera forwarding or desktop performance guarantee. Windows installation, driver support, Android process survival and the OPPO Find X9 Pro have not been verified. This is not a native Windows port.

## Recovery

- Connection refused means the VM is offline or still starting. Read the Termux error and retry the viewer. If setup failed, repeat Prepare and test. Check that the Termux package and proot-distro are current.
- A TPM socket error stops startup. Save the exact error and Android version. Do not delete the TPM directory or firmware variables.
- If the phone is low on storage or getting too hot, shut down the guest. Keep Termux active while running. Android can kill background processes.
- Back up the entire ~/.winpocket directory privately after Windows shuts down, including disk.qcow2, nvram.fd and tpm. Keep any BitLocker recovery key separately. Clearing Termux data or uninstalling Termux can destroy your VM. Never publish your backup.
- The APK uses a disposable preview signing key. A later build signed with a different key requires removing only the WinPocket viewer. Leave Termux installed.

## Build and verification

With JDK 17 or 21, Android SDK build tools (aapt, d8, zipalign, apksigner), zip and the API 32 platform on Linux, put build tools on PATH and run:

```sh
export ANDROID_JAR="$ANDROID_HOME/platforms/android-32/android.jar"
bash build.sh
sha256sum -c SHA256SUMS
bash test.sh
```

The build produces out/WinPocket.apk with a temporary preview key by default. For repeat signing set KEYSTORE and STOREPASS privately. The checksum verifies the tracked download, not a fresh build. The test needs qemu-system-x86_64 and a free local port 5907. It checks shell parsing, authentication, frame reception and sending input. It does not install Windows or emulate Android.

Development checks included a Linux QEMU firmware boot and a mock DVD attachment with the TPM omitted because the test environment denied Unix sockets. A complete on-device test is outstanding.
