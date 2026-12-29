#Requires -RunAsAdministrator
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$resultDirectory = Join-Path (Split-Path $PSScriptRoot -Parent) '.tools'
New-Item -ItemType Directory -Force -Path $resultDirectory | Out-Null
$resultPath = Join-Path $resultDirectory 'emulator-acceleration.json'

# Enable only the Windows Hypervisor Platform; never restart automatically.
try {
    $feature = Get-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform
    $restartNeeded = $false
    if ($feature.State -eq 'Enabled') {
        Write-Host 'Windows Hypervisor Platform is already enabled.'
    } else {
        $result = Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -All -NoRestart
        $restartNeeded = [bool]$result.RestartNeeded
        Write-Host "Windows Hypervisor Platform enabled. Restart needed: $restartNeeded"
    }
    $updatedFeature = Get-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform
    [ordered]@{
        success = $true
        feature = $updatedFeature.FeatureName
        state = [string]$updatedFeature.State
        restartNeeded = $restartNeeded
        checkedAt = (Get-Date).ToString('o')
    } | ConvertTo-Json | Set-Content -LiteralPath $resultPath -Encoding UTF8
} catch {
    [ordered]@{
        success = $false
        error = $_.Exception.Message
        checkedAt = (Get-Date).ToString('o')
    } | ConvertTo-Json | Set-Content -LiteralPath $resultPath -Encoding UTF8
    Write-Error $_
    exit 1
}
Write-Host 'Save your work and restart Windows before launching the emulator.'
