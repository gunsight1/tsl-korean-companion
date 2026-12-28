param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$Tasks = @(':app:testDebugUnitTest', ':app:assembleDebug')
)

$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\dev-env.ps1"
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    & .\gradlew.bat @Tasks --no-daemon --console=plain
    $buildExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $buildExitCode
