[CmdletBinding()]
param(
    [string]$GradlePath = (Join-Path $PSScriptRoot 'gradlew.bat'),
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$output = Join-Path $project 'release-out'
$signing = Join-Path $project 'signing'
$tools = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
New-Item -ItemType Directory -Force -Path $output, $signing | Out-Null

function Invoke-Step([string]$program, [string[]]$arguments) {
    $ErrorActionPreference = 'Continue'
    & $program @arguments
    if ($LASTEXITCODE -ne 0) { throw "Build step failed ($LASTEXITCODE): $program" }
}

$gradleArguments = @('-p', $PSScriptRoot, '--no-daemon', '--console=plain', 'assembleRelease')
if ($Offline) { $gradleArguments += '--offline' }
Invoke-Step $GradlePath $gradleArguments

$account = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
Invoke-Step 'icacls.exe' @($signing, '/inheritance:r', '/grant:r', "*$($account):(OI)(CI)(F)", '*S-1-5-18:(OI)(CI)(F)')
$store = Join-Path $signing 'private-server-public.p12'
$passwordFile = Join-Path $signing 'README-local.txt'
if (!(Test-Path -LiteralPath $passwordFile)) {
    if (Test-Path -LiteralPath $store) { throw 'The password file for the existing signing key is missing.' }
    $bytes = [byte[]]::new(36)
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    [IO.File]::WriteAllText($passwordFile, [Convert]::ToBase64String($bytes) + [Environment]::NewLine, [Text.UTF8Encoding]::new($false))
}
if (!(Test-Path -LiteralPath $store)) {
    Invoke-Step $keytool @('-genkeypair', '-storetype', 'PKCS12', '-keystore', $store, '-storepass:file', $passwordFile,
        '-alias', 'private-server-public', '-keyalg', 'RSA', '-keysize', '3072', '-validity', '10000',
        '-dname', 'CN=Private Server Public Android')
}

$unsigned = Join-Path $project 'runtime\android\gradle-output\outputs\apk\release\PrivateServer-release-unsigned.apk'
$aligned = Join-Path $project 'runtime\android\aligned.apk'
$signed = Join-Path $project 'runtime\android\signed.apk'
Invoke-Step (Join-Path $tools 'zipalign.exe') @('-f', '4', $unsigned, $aligned)
Invoke-Step (Join-Path $tools 'apksigner.bat') @('sign', '--ks', $store, '--ks-key-alias', 'private-server-public',
    '--ks-pass', "file:$passwordFile", '--v1-signing-enabled', 'false', '--v2-signing-enabled', 'true',
    '--v3-signing-enabled', 'true', '--v4-signing-enabled', 'false', '--out', $signed, $aligned)
Invoke-Step (Join-Path $tools 'apksigner.bat') @('verify', '--verbose', '--print-certs', $signed)

$apk = Join-Path $output 'Private-Server-Android.apk'
Copy-Item -LiteralPath $signed -Destination $apk -Force
Get-FileHash -LiteralPath $apk -Algorithm SHA256
