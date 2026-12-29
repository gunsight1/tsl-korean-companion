$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\dev-env.ps1"
$emulator = Join-Path $env:ANDROID_HOME 'emulator\emulator.exe'
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$apk = Join-Path (Split-Path $PSScriptRoot -Parent) 'app\build\outputs\apk\debug\app-debug.apk'
$serial = 'emulator-5554'

if (-not (Test-Path -LiteralPath $apk)) { throw 'Build the APK first with scripts\build.ps1.' }
$acceleration = & $emulator -accel-check 2>&1
if ($LASTEXITCODE -ne 0) {
    throw "Emulator acceleration is unavailable. Enable Windows Hypervisor Platform and restart Windows.`n$acceleration"
}
$avds = & $emulator -list-avds
if ($avds -notcontains 'TSL_API_36') { throw 'Create the TSL_API_36 AVD first. See DEVELOPMENT.md.' }
$devices = & $adb devices
if ($devices -match '^emulator-5554\s') {
    $runningAvd = & $adb -s $serial emu avd name
    if ($runningAvd -notcontains 'TSL_API_36') { throw 'Port 5554 is occupied by another emulator.' }
} else {
    # This command intentionally opens the interactive emulator window.
    Start-Process -FilePath $emulator -ArgumentList '-avd TSL_API_36 -port 5554 -accel on -gpu auto -no-snapshot-load' -WindowStyle Normal
}

Write-Host 'Waiting for Android to boot (up to 5 minutes)...'
$deadline = (Get-Date).AddMinutes(5)
$booted = $false
while ((Get-Date) -lt $deadline) {
    $connected = & $adb devices
    if ($connected -match '^emulator-5554\s+device\s*$') {
        $bootState = & $adb -s $serial shell getprop sys.boot_completed
        if ($LASTEXITCODE -eq 0 -and ($bootState -join '').Trim() -eq '1') {
            $booted = $true
            break
        }
    }
    Start-Sleep -Seconds 3
}
if (-not $booted) { throw 'Android did not finish booting. Check the emulator window.' }
& $adb -s $serial install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'APK installation failed.' }
& $adb -s $serial shell am start -W -n kr.tsl.companion/.MainActivity
if ($LASTEXITCODE -ne 0) { throw 'App launch failed.' }
