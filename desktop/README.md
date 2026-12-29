# WinPocket USB for Windows 11 x64

The virtual PC runs on the phone. The PC runs a cable watcher and mirrors the whole Android screen with [Genymobile scrcpy](https://github.com/Genymobile/scrcpy/blob/master/doc/windows.md). Notifications and anything you open can be seen by anyone looking at the PC. Audio stays on the phone and automatic clipboard sync is off.

## First connection

1. Download [WinPocket-USB-Windows.zip](https://github.com/MEZTKING/WinPocket/raw/main/downloads/WinPocket-USB-Windows.zip). Review the scripts before running. Extract the entire ZIP. If Windows marks the downloaded scripts as remote, check the ZIP's Properties for Unblock after reviewing the source, then extract again. Respect any managed PC policy.
2. On the phone enable Developer options by tapping Build number seven times in About device > Version if necessary. Enable USB debugging in Developer options. Connect only this phone with a USB data cable. Unlock it. If you are in Windows Setup, leave WinPocket open and defer changing phone settings until a safe stopping point.
3. Double-click **1 - Pair phone.cmd**. This uses Windows PowerShell, downloads scrcpy 5.2 from the official GitHub release, compares its published SHA-256 and extracts it to %LOCALAPPDATA%\WinPocketDock. ADB is included. No administrator account is required.
4. Approve USB debugging only on your own trusted computer. Confirm the model in the console with Y. Choose Y again to start watching at Windows sign-in. Minimize the console. To start watching manually later, use **2 - Start watcher.cmd**.
5. Open WinPocket on the phone and keep its desktop visible. The mirror opens for the paired USB phone, including after cable reconnection. It never starts or shuts down the VM. Close the mirror to pause until reconnection. Close the watcher console to stop watching.

## Controls

Use landscape and maximize the PC window. Tap left Alt to release or recapture the mouse. Left Alt + F toggles full screen. Select the same hardware keyboard layout in Android and Windows. WinPocket 0.5.0 forwards keyboard events, pointer movement, drag, right and middle buttons and wheel events to the guest. Some shortcuts remain reserved by the PC, Android or scrcpy. Use the WinPocket toolbar for Ctrl Alt Del. On older builds the mirror still supports taps and the Type dialog. Shut Windows down cleanly before updating WinPocket.

## Troubleshooting and removal

If waiting indefinitely, check the data cable, debugging prompt, OEM USB driver, and that only one USB phone is connected. Some phones restrict simulated input. The watcher tries standard SDK mode if UHID exits with an error. For manual fallback close the watcher and run the following in a Command Prompt with just your phone connected.

```bat
cd /d "%LOCALAPPDATA%\WinPocketDock\scrcpy-win64-v5.2"
scrcpy.exe -d --no-audio --no-clipboard-autosync --keyboard=sdk --mouse=sdk --mouse-bind=++++
```

**3 - Remove pairing.cmd** removes the sign-in shortcut and the local serial number. Close both windows, then delete the WinPocketDock folder if no longer needed. Revoke USB debugging authorizations and turn off USB debugging on the phone when finished. Removing the watcher does not revoke the computer's ADB access.

**Test cable logic.cmd** exercises the watcher decisions without contacting a phone. Windows hardware and Android device testing are still required.
