# WinPocket Local 0.12.0

[Download the standalone ARM64 APK](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket-0.12.0.apk) · [SHA-256](SHA256SUMS) · [Source and build](standalone/) · [Corresponding third-party source archives](standalone/SOURCES.md)

An experimental on-device x64 PC for Android 10 or later on ARM64. The APK contains QEMU, UEFI firmware, a software TPM and a touchscreen viewer. Your computer can stay off. No Termux, shell commands, root, separate viewer or display password are required. The VM has its own new disk. Microsoft Windows, a licence and your existing desktop files are not included.
 
## Ubuntu desktop recovery

For an existing WinPocket Ubuntu 24.04 installation that reached a text login, shut down Ubuntu, update in place, then choose **Repair & open Ubuntu desktop** and **Repair & start**. This refreshes the NoCloud setup volume and runs cloud-init again. Keep the phone online. The installer retries failed package downloads and sets up Xfce with LightDM auto-login as pocket. Anyone with access to the VM can open the desktop. Ubuntu tries Cloudflare DNS if normal resolution fails. New automatic Ubuntu installations include this setup. Debian and manual ISOs are unchanged.

Run test.sh with Python 3 and PyYAML for the simulated recovery tests. A full desktop boot on hardware remains unverified.

## Fullscreen and networking

Tap Full to hide Android bars and the toolbar. Long-press the menu handle to hide it. Back exits fullscreen. The side menu includes Stretch to fill screen and Guest DNS. Automatic guest DNS uses the active network’s IPv4 DNS servers, refreshed while running. If none are available, use Wi-Fi or explicitly select Cloudflare. Guest DNS queries use regular DNS and may differ from Android Private DNS.

## Updating to 0.12.0

Shut down your virtual machine, then select **Check for updates**. Accept the download and confirm the Android installer. Keep WinPocket installed to preserve your virtual disks. The .part files are for automatic fallback. For a manual update use the complete APK above.

Windows and Linux have separate disks. Linux supports manual x64 ISOs and experimental Debian 13 and Ubuntu 24.04 Xfce setup. Guest downloads and first login still need physical testing. Use **CPU and RAM** to change allocation and **Export VM** before resizing a disk.

## Desktop side panel

Tap the right edge menu while viewing the PC. You can send Windows Start, Ctrl Alt Del or a shutdown request, disconnect just the viewer, hide the keyboard strip, rotate the screen or adjust brightness. Android shortcuts open Wi-Fi, sound, Bluetooth or Developer options. Leaving the viewer can put WinPocket in the background. Android may reclaim its memory. Keep the app visible during Windows Setup.

Use the Windows Start menu for normal shutdown. The panel power request simulates the PC power button. Windows Setup may ignore it. Force restart and force off are separate recovery controls for a frozen PC. They may cause data loss. Confirmations are required.

## USB desktop in 0.5.1

[Download Windows companion](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket-USB-Windows.zip) · [Pairing and removal guide](desktop/)

Shut down the guest before updating the phone app. Use Check for updates in 0.4.x or install the APK in place. The companion can mirror the current session on older builds. Version 0.5.1 adds physical keyboard and mouse forwarding. The watcher can launch at PC sign-in and mirrors only the paired USB serial. The entire phone display is visible.


## Automatic setup in 0.4.2

1. From 0.4.0, stop the virtual PC and tap **Check for updates**. Confirm the download and Android installation. From an older preview, install 0.4.2 once and select your original ISO again. Each 0.3 preview has separate storage.
2. Tap **Choose ISO and start setup** and select Microsoft's [Windows 11 x64 ISO](https://www.microsoft.com/software-download/windows11). Verify it using Microsoft's checksum. Leave 90 GiB free after the private copy. The optical header check does not verify edition, architecture or authenticity.
3. Leave the viewer open. WinPocket checks QEMU and the TPM, creates a sparse virtual disk when needed and boots the DVD first. Timed Space presses through the QEMU monitor stop on input, a bright setup screen, guest reset or timeout. The firmware test is optional.
4. Only on a newly created disk, the app attaches a read-only USB with Autounattend.xml. It asks Windows Setup to create EFI, reserved and Windows partitions. It does not wipe the disk or accept licence terms. Respond to any remaining prompts including language, edition, licence, network and account. Setup may still ask for a target. Use the virtual disk and avoid deleting data.
5. The main action checks the first 4 KiB of the disk. Empty with saved ISO offers **Continue setup**. A nonzero header offers **Start Windows** even if installation was interrupted. In that case **Boot saved DVD** remains available. **Boot DVD without automation** disables key presses and the answer USB.

On launch WinPocket checks GitHub for updates in the background. Successful checks are normally cached for a day. You can manually check when the VM is stopped. Android may ask for permission to install from WinPocket. Allow only when updating, then confirm the installation. Keep the app installed to preserve its data.

## Verification

A custom x64 EFI guest on desktop QEMU waited 22 seconds, discarded queued input, then received the new keyboard command. A guest reset stopped further input. Tests also cover manual takeover, disk routing, update validation, APK signing and packaged files. Windows Setup, answer file processing and the update prompt still need a device test.

## Limitations and recovery

This preview uses basic VGA. Expect slow installation, heat and battery drain. Audio, 3D acceleration and seamless access to host files are unavailable. Windows compatibility, guest networking, Android background survival and vendor-specific process restrictions need device testing.

Keep the app in the foreground. Disconnecting leaves the VM running. Use **Show desktop** to reconnect. Shut down within Windows before leaving the app. A force stop may corrupt the disk. Local display traffic uses an ephemeral password on loopback. Guest networking uses user-mode NAT. No public VNC port is configured.

**Use only disposable test data.** The virtual disk, ISO, firmware variables and TPM live in private app storage. Clearing data or uninstalling deletes them. Export and verify an encrypted backup first. Builds signed with another key cannot update it in place.

