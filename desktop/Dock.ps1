param([ValidateSet('Setup','Watch','Remove','Test')][string]$Mode='Setup')
$ErrorActionPreference='Stop'
$root=Join-Path $env:LOCALAPPDATA 'WinPocketDock'
$tools=Join-Path $root 'scrcpy-win64-v5.2'
$adb=Join-Path $tools 'adb.exe'
$mirror=Join-Path $tools 'scrcpy.exe'
$config=Join-Path $root 'phone.txt'
$watcher=Join-Path $root 'Dock.ps1'
$link=Join-Path ([Environment]::GetFolderPath('Startup')) 'WinPocket USB.lnk'
$expected='f5f70ed1f7fa09577f1b6d79743623bfd52f325c5e4d3c37eec6771d8234e0fa'
$url='https://github.com/Genymobile/scrcpy/releases/download/v5.2/scrcpy-win64-v5.2.zip'
function Read-Cable {
    $ErrorActionPreference='Continue'
    $state = & $adb -d get-state 2>$null
    if ($LASTEXITCODE -ne 0 -or $state -ne 'device'){return ''}
    $serial = & $adb -d get-serialno 2>$null
    if ($LASTEXITCODE -eq 0 -and $serial -cmatch '^[A-Za-z0-9._-]{2,100}$' -and $serial -ne 'unknown') {
        return [string]$serial
    }
    return ''
}
function Get-Action([string]$paired,[string]$attached,[bool]$opened){
    if (!$attached -or $attached -cne $paired) {return 'wait'}
    if ($opened){return 'hold'}
    return 'mirror'
}
function Show-Mirror([string]$serial) {
    $common=@("--serial=$serial",'--no-audio','--no-clipboard-autosync','--max-size=1920','--max-fps=60','--window-title=WinPocket USB')
    Write-Host 'Opening the phone display. Tap left Alt to release or recapture the mouse.'
    & $mirror @common '--keyboard=uhid' '--mouse=uhid' '--mouse-bind=++++'
    if ($LASTEXITCODE -ne 0 -and (Read-Cable) -ceq $serial){
        Write-Host 'Trying standard Android input instead.'
        & $mirror @common '--keyboard=sdk' '--mouse=sdk' '--mouse-bind=++++'
    }
}
if ($Mode -eq 'Test'){
    if ((Get-Action 'A' '' $false) -ne 'wait' -or
        (Get-Action 'A' 'B' $false) -ne 'wait' -or
        (Get-Action 'A' 'A' $false) -ne 'mirror' -or
        (Get-Action 'A' 'A' $true) -ne 'hold'){throw 'Cable state test failed'}
    Write-Host 'Cable state tests passed.'
    exit 0
}
if ($Mode -eq 'Remove'){
    foreach ($f in @($link,$config)) {if (Test-Path -LiteralPath $f){Remove-Item -LiteralPath $f}}
    Write-Host 'Startup and pairing removed. Close any mirror window. Delete the WinPocketDock folder in LocalAppData to remove the downloaded tools.'
    exit 0
}
$mutex=[System.Threading.Mutex]::new($false,'Local\WinPocketUsbDock')
try {
    try {$owned=$mutex.WaitOne(0)}catch [System.Threading.AbandonedMutexException] {$owned=$true}
    if (!$owned) {Write-Host 'WinPocket USB is already running. Close its console to pair again.';exit 0}
    $Host.UI.RawUI.WindowTitle='WinPocket USB'
    if ($Mode -eq 'Setup'){
        New-Item -ItemType Directory -Force -Path $root | Out-Null
        $zip=Join-Path $root 'scrcpy-v5.2.zip'
        if (!(Test-Path -LiteralPath $zip) -or (Get-FileHash -LiteralPath $zip).Hash -ne $expected){
            Write-Host 'Downloading official scrcpy 5.2 from Genymobile on GitHub...'
            $ProgressPreference='SilentlyContinue'
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $zip -TimeoutSec 240
        }
        if ((Get-FileHash -LiteralPath $zip).Hash -ne $expected){throw 'Download verification failed. Nothing launched.'}
        Expand-Archive -LiteralPath $zip -DestinationPath $root -Force
        if (!(Test-Path -LiteralPath $adb) -or !(Test-Path -LiteralPath $mirror)){throw 'Missing scrcpy or ADB'}
        if ($PSCommandPath -ne $watcher){Copy-Item -LiteralPath $PSCommandPath -Destination $watcher -Force}
        Write-Host 'Connect only your phone with a USB data cable. Unlock it and approve USB debugging for this PC.'
        & $adb start-server
        if ($LASTEXITCODE -ne 0){throw 'ADB could not start'}
        do {
            Start-Sleep -Seconds 2
            $serial=Read-Cable
        } until ($serial)
        $model=& $adb -s $serial shell getprop ro.product.model
        Write-Host "Found $model. Mirroring shows the entire phone, including notifications."
        if ((Read-Host 'Pair this phone? [Y/N]') -ne 'Y'){exit 0}
        Set-Content -LiteralPath $config -Value $serial -Encoding ASCII
        if ((Read-Host 'Watch for this phone automatically at Windows sign-in? [Y/N]') -eq 'Y'){
            $shell=New-Object -ComObject WScript.Shell
            $shortcut=$shell.CreateShortcut($link)
            $shortcut.TargetPath=Join-Path $PSHOME 'powershell.exe'
            $shortcut.Arguments='-NoProfile -ExecutionPolicy RemoteSigned -File "'+$watcher+'" Watch'
            $shortcut.WorkingDirectory=$root
            $shortcut.WindowStyle=7
            $shortcut.Save()
        }elseif (Test-Path -LiteralPath $link){Remove-Item -LiteralPath $link}
    }
    $env:ADB=$adb
    $paired=(Get-Content -LiteralPath $config -Raw).Trim()
    if (!$paired){throw 'Run Setup first.'}
    $opened=$false
    Write-Host 'Waiting for your paired USB phone. Keep this console minimized. Close it to stop watching.'
    while (Test-Path -LiteralPath $config){
        $attached=Read-Cable
        $action=Get-Action $paired $attached $opened
        if ($action -eq 'wait'){$opened=$false}
        if ($action -eq 'mirror'){
            Show-Mirror $paired
            $opened=((Read-Cable) -ceq $paired)
            Write-Host 'Mirror closed. Disconnect and reconnect to open it again.'
        }
        Start-Sleep -Seconds 2
    }
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    exit 1
} finally {
    if ($owned){$mutex.ReleaseMutex()}
    $mutex.Dispose()
}
