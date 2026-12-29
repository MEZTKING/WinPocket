# WinPocket Local 0.3.2

[Download the standalone ARM64 APK](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket-0.3.2.apk) · [SHA-256](SHA256SUMS) · [Source and build](standalone/) · [Corresponding third-party source archives](standalone/SOURCES.md)

An experimental on-device x64 PC for Android 10 or later on ARM64. The APK contains QEMU, UEFI firmware, a software TPM and a touchscreen viewer. Your computer can stay off. No Termux, shell commands, root, separate viewer or display password are required. The VM has its own new disk. Microsoft Windows, a licence and your existing desktop files are not included.

## First boot

1. Install **WinPocket 0.3.2**. It coexists with the [older Termux edition](TERMUX.md) and uses separate storage. Let any old test finish first.
2. Tap **Run firmware test**. The app should open the display automatically. TianoCore, a missing hard disk boot entry and PXE are expected on the empty test disk. The test stops after 90 seconds. If no firmware screen appears, open **Diagnostics** before proceeding.
3. Download Microsoft's [Windows 11 x64 ISO](https://www.microsoft.com/software-download/windows11). Verify it using Microsoft's checksum. Save it anywhere accessible to Android's file picker. Keep at least 90 GiB free after the app copies the ISO.
4. Tap **Choose ISO and boot**. The app checks for optical media, copies the ISO, creates a sparse 80 GiB disk and launches the VM. It cannot verify edition, CPU architecture or authenticity from the optical header. Press **Space** at the first DVD prompt. Use **Boot saved DVD** to retry without copying it again.
5. Complete Windows Setup on the virtual disk and supply your own licence. Use landscape and scroll the keyboard toolbar sideways. **Type** sends printable US keyboard characters. Let Windows handle its reboots. After a normal Windows shutdown use **Start Windows**.

## Limitations and recovery

This preview has two emulated cores, 4 GiB of guest RAM and basic VGA. Expect slow installation, heat and battery drain. Audio, 3D acceleration and seamless access to host files are unavailable. Windows compatibility, guest networking, Android background survival and vendor-specific process restrictions need device testing.

Keep the app in the foreground. Disconnecting leaves the VM running. Use **Show desktop** to reconnect. Shut down within Windows before leaving the app. A force stop may corrupt the disk. Local display traffic uses an ephemeral password on loopback. Guest networking uses user-mode NAT. No public VNC port is configured.

**Use only disposable test data.** The virtual disk, ISO, firmware variables and TPM live in private app storage. Clearing data or uninstalling deletes them. There is no export function in this preview. Builds signed with another key cannot update it in place.

## 0.3.2 compatibility preview

On an OPPO Find X9 Pro the previous build exited with code 159 during the QEMU version check. This edition replaces the GNU runtime and Linux programs with Android ARM64 binaries using the device's system linker. It bundles QEMU 11.1.4 and swtpm 0.10.2. The TPM uses a private Unix socket. The optional second Linux syscall filter inside swtpm is disabled because it stopped the Android build during testing. The Android app sandbox and system security settings remain in force.

Install alongside earlier versions. Each app has a separate private disk. Keep the existing ISO and select it only after the firmware test displays TianoCore or PXE. If startup fails, tap **Diagnostics** and note the first failing check and exit code. This preview has no migration or export feature.

## Test coverage

The signed APK passed signature and byte comparison checks. An ARM64 Linux VM with Android 14 linker and system libraries launched both packaged executables together. QEMU reported an attached emulated TPM, an authenticated loopback display and a running VM. A separate viewer test received a frame and sent input. These tests do not reproduce the phone's Android process policy. Windows Setup and the complete app on the phone remain unverified.
