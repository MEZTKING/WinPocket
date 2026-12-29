# WinPocket Local 0.4.0

[Download the standalone ARM64 APK](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket-0.4.0.apk) · [SHA-256](SHA256SUMS) · [Source and build](standalone/) · [Corresponding third-party source archives](standalone/SOURCES.md)

An experimental on-device x64 PC for Android 10 or later on ARM64. The APK contains QEMU, UEFI firmware, a software TPM and a touchscreen viewer. Your computer can stay off. No Termux, shell commands, root, separate viewer or display password are required. The VM has its own new disk. Microsoft Windows, a licence and your existing desktop files are not included.

## In-app updates from 0.4.0

Install 0.4.0 manually once. It has separate storage from the 0.3 previews. Keep the original ISO and select it once in the new app. Previous disks stay with their respective apps.

Shut down the virtual machine and tap **Check for updates**. Confirm the download if a newer build is available. Android may ask you to allow WinPocket to install apps. Return to WinPocket and confirm the update. Keep the app installed to retain your virtual disk. You can turn the permission off afterwards. Update checks are manual and send no VM files to GitHub.

The release and a local higher-version test APK shared a signing certificate. Host checks covered checksums, truncation, version checks and mismatches. Android installation and permission prompts still need device verification. The DVD helper is unchanged from 0.3.3 and can still miss the Windows prompt.

## First boot

1. Install **WinPocket 0.4.0**. It coexists with the [older Termux edition](TERMUX.md) and uses separate storage. Let any old test finish first.
2. Tap **Run firmware test**. The app should open the display automatically. TianoCore, a missing hard disk boot entry and PXE are expected on the empty test disk. The test stops after 90 seconds. If no firmware screen appears, open **Diagnostics** before proceeding.
3. Download Microsoft's [Windows 11 x64 ISO](https://www.microsoft.com/software-download/windows11). Verify it using Microsoft's checksum. Save it anywhere accessible to Android's file picker. Keep at least 90 GiB free after the app copies the ISO.
4. Tap **Choose ISO and boot**. The app checks for optical media, copies the ISO, creates a sparse 80 GiB disk and launches the VM. It cannot verify edition, CPU architecture or authenticity from the optical header. Leave the viewer open and untouched. The first TianoCore splash triggers automatic Space presses for up to 20 seconds. Manual input cancels them. Use **Boot saved DVD** to retry without copying it again.
5. Complete Windows Setup on the virtual disk and supply your own licence. Use landscape and scroll the keyboard toolbar sideways. **Type** sends printable US keyboard characters. Let Windows handle its reboots. After a normal Windows shutdown use **Start Windows**.

## Limitations and recovery

This preview has two emulated cores, 4 GiB of guest RAM and basic VGA. Expect slow installation, heat and battery drain. Audio, 3D acceleration and seamless access to host files are unavailable. Windows compatibility, guest networking, Android background survival and vendor-specific process restrictions need device testing.

Keep the app in the foreground. Disconnecting leaves the VM running. Use **Show desktop** to reconnect. Shut down within Windows before leaving the app. A force stop may corrupt the disk. Local display traffic uses an ephemeral password on loopback. Guest networking uses user-mode NAT. No public VNC port is configured.

**Use only disposable test data.** The virtual disk, ISO, firmware variables and TPM live in private app storage. Clearing data or uninstalling deletes them. There is no export function in this preview. Builds signed with another key cannot update it in place.

## Automatic DVD boot in 0.3.3

This preview installs alongside 0.3.2 and cannot read its private disk or ISO. Select your original x64 ISO once. The viewer watches for the bundled firmware logo for up to two minutes on explicit DVD launches only. Reconnecting and Windows restarts do not rearm the helper. If the prompt is missed, use Boot saved DVD again. Start Windows and the firmware test send no keys.

## 0.3.2 compatibility preview

On an OPPO Find X9 Pro version 0.3.1 exited with code 159 during the QEMU version check. This edition replaces the GNU runtime and Linux programs with Android ARM64 binaries using the device's system linker. It bundles QEMU 11.1.4 and swtpm 0.10.2. The TPM uses a private Unix socket. The optional second Linux syscall filter inside swtpm is disabled because it stopped the Android build during testing. The Android app sandbox and system security settings remain in force.

Install alongside earlier versions. Each app has a separate private disk. Keep the existing ISO and select it only after the firmware test displays TianoCore or PXE. If startup fails, tap **Diagnostics** and note the first failing check and exit code. This preview has no migration or export feature.

## Test coverage

The signed APK passed signature and byte comparison checks. An ARM64 Linux VM with Android 14 linker and system libraries launched both packaged executables together. QEMU reported an attached emulated TPM, an authenticated loopback display and a running VM. A separate viewer test received a frame and sent input. These tests do not reproduce the phone's Android process policy. Windows Setup and the complete app on the phone remain unverified.

For 0.3.3 the Java checks cover launch modes, delayed splash detection, cancellation, timeout and one-shot behavior. A custom x64 UEFI test ISO booted on host QEMU 10.0.13 and reported receiving automatic Space presses through the viewer. This test used fresh firmware variables for the unsigned test application. The APK retains the Microsoft firmware variables. This is a keyboard integration test only. Windows installation remains unverified.
