param(
    [string]$JdkHome = $env:TSL_JAVA_HOME,
    [string]$SdkHome = $env:ANDROID_HOME
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent

if (-not $JdkHome) {
    $candidates = @($env:JAVA_HOME)
    foreach ($root in @("$env:USERPROFILE\.gradle\jdks", "$env:USERPROFILE\.jdks", 'C:\Program Files\Java', 'C:\Program Files\Eclipse Adoptium')) {
        if (Test-Path -LiteralPath $root) {
            $candidates += Get-ChildItem -LiteralPath $root -Directory | Select-Object -ExpandProperty FullName
        }
    }
    $JdkHome = $candidates | Where-Object {
        $_ -and (Test-Path -LiteralPath "$_\bin\javac.exe") -and
        (Test-Path -LiteralPath "$_\release") -and
        (Select-String -LiteralPath "$_\release" -Pattern '^JAVA_VERSION="17[.\"]' -Quiet)
    } | Select-Object -First 1
}
if (-not $JdkHome -or -not (Test-Path -LiteralPath "$JdkHome\bin\javac.exe")) {
    throw 'JDK 17 not found. Set TSL_JAVA_HOME or pass -JdkHome to this script.'
}
if (-not (Select-String -LiteralPath "$JdkHome\release" -Pattern '^JAVA_VERSION="17[.\"]' -Quiet)) {
    throw 'This project uses JDK 17. Select a JDK 17 installation.'
}
if (-not $SdkHome) { $SdkHome = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
foreach ($required in @('platform-tools\adb.exe', 'platforms\android-36\android.jar', 'build-tools\35.0.0\aapt2.exe')) {
    if (-not (Test-Path -LiteralPath (Join-Path $SdkHome $required))) {
        throw "Missing Android SDK component: $required. See DEVELOPMENT.md."
    }
}

# Process-local settings: leave the user's system Java and PATH unchanged.
$env:JAVA_HOME = $JdkHome
$env:ANDROID_HOME = $SdkHome
$env:ANDROID_SDK_ROOT = $SdkHome
$toolPaths = @("$JdkHome\bin", "$SdkHome\platform-tools", "$SdkHome\emulator")
$env:PATH = (($toolPaths + ($env:PATH -split ';')) | Select-Object -Unique) -join ';'
$localProperties = Join-Path $projectRoot 'local.properties'
$properties = if (Test-Path -LiteralPath $localProperties) {
    @(Get-Content -LiteralPath $localProperties | Where-Object { $_ -notmatch '^\s*sdk\.dir\s*=' })
} else { @() }
$sdkProperty = $SdkHome.Replace('\', '/')
# Java properties are ISO-8859-1: escape Unicode for SDKs in non-ASCII paths.
$sdkProperty = -join ($sdkProperty.ToCharArray() | ForEach-Object {
    if ([int]$_ -gt 127) { '\u{0:x4}' -f [int]$_ } else { [string]$_ }
})
Set-Content -LiteralPath $localProperties -Value ($properties + "sdk.dir=$sdkProperty") -Encoding ASCII
Write-Host "JAVA_HOME=$env:JAVA_HOME"
Write-Host "ANDROID_HOME=$env:ANDROID_HOME"
