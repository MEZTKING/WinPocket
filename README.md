# WinPocket Local 0.4.2

[Download the standalone ARM64 APK](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket-0.4.2.apk) · [SHA-256](SHA256SUMS) · [Source and build](standalone/) · [Corresponding third-party source archives](standalone/SOURCES.md)

An experimental on-device x64 PC for Android 10 or later on ARM64. The APK contains QEMU, UEFI firmware, a software TPM and a touchscreen viewer. Your computer can stay off. No Termux, shell commands, root, separate viewer or display password are required. The VM has its own new disk. Microsoft Windows, a licence and your existing desktop files are not included.

## Automatic setup in 0.4.2

1. From 0.4.0, stop the virtual PC and tap **Check for updates**. Confirm the download and Android installation. From an older preview, install 0.4.2 once and select your original ISO again. Each 0.3 preview has separate storage.
2. Tap **Choose ISO and start setup** and select Microsoft's [Windows 11 x64 ISO](https://www.microsoft.com/software-download/windows11). Verify it using Microsoft's checksum. Leave 90 GiB free after the private copy. The optical header check does not verify edition, architecture or authenticity.
3. Leave the viewer open. WinPocket checks QEMU and the TPM, creates a sparse 80 GiB disk when needed and boots the DVD first. Timed Space presses through the QEMU monitor stop on input, a bright setup screen, guest reset or timeout. The firmware test is optional.
4. Only on a newly created disk, the app attaches a read-only USB with Autounattend.xml. It asks Windows Setup to create EFI, reserved and Windows partitions. It does not wipe the disk or accept licence terms. Respond to any remaining prompts including language, edition, licence, network and account. Setup may still ask for a target. Use the virtual disk and avoid deleting data.
5. The main action checks the first 4 KiB of the disk. Empty with saved ISO offers **Continue setup**. A nonzero header offers **Start Windows** even if installation was interrupted. In that case **Boot saved DVD** remains available. **Boot DVD without automation** disables key presses and the answer USB.

On launch WinPocket checks GitHub for updates in the background. Successful checks are normally cached for a day. You can manually check when the VM is stopped. Android may ask for permission to install from WinPocket. Allow only when updating, then confirm the installation. Keep the app installed to preserve its data.

## Verification

A custom x64 EFI guest on desktop QEMU waited 22 seconds, discarded queued input, then received the new keyboard command. A guest reset stopped further input. Tests also cover manual takeover, disk routing, update validation, APK signing and packaged files. Windows Setup, answer file processing and the update prompt still need a device test.

## Limitations and recovery

This preview has two emulated cores, 4 GiB of guest RAM and basic VGA. Expect slow installation, heat and battery drain. Audio, 3D acceleration and seamless access to host files are unavailable. Windows compatibility, guest networking, Android background survival and vendor-specific process restrictions need device testing.

Keep the app in the foreground. Disconnecting leaves the VM running. Use **Show desktop** to reconnect. Shut down within Windows before leaving the app. A force stop may corrupt the disk. Local display traffic uses an ephemeral password on loopback. Guest networking uses user-mode NAT. No public VNC port is configured.

**Use only disposable test data.** The virtual disk, ISO, firmware variables and TPM live in private app storage. Clearing data or uninstalling deletes them. There is no export function in this preview. Builds signed with another key cannot update it in place.

