@echo off
cd /d "%~dp0"
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0Dock.ps1" Remove
if errorlevel 1 echo If blocked, check the ZIP Properties before extracting.
pause
