[CmdletBinding()]
param(
    [string]$GradlePath = (Join-Path $PSScriptRoot 'gradlew.bat'),
    [switch]$Offline,
    [string]$CacheRoot = (Join-Path $env:LOCALAPPDATA 'PrivateRemoteControl-build'),
    # Optional: F-Droid aFreeRDP APKs (any ABIs) whose native libraries enable "Windows sign-in" (RDP).
    # Each must be signed and match the SHA-256 in F-Droid's index; see licenses/freerdp-android/README.md.
    [string[]]$RdpArchive = @()
)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$output = Join-Path $project 'release-out'
$signing = Join-Path $project 'signing'
$tools = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$env:GRADLE_USER_HOME = Join-Path $CacheRoot 'gradle'
$env:ANDROID_USER_HOME = Join-Path $CacheRoot 'android-user'
$env:TEMP = Join-Path $CacheRoot 'tmp'
$env:TMP = $env:TEMP
New-Item -ItemType Directory -Force -Path $output, $signing, $env:ANDROID_USER_HOME, $env:TEMP | Out-Null

function Invoke-Step([string]$program, [string[]]$arguments) {
    $ErrorActionPreference = 'Continue'
    & $program @arguments
    if ($LASTEXITCODE -ne 0) { throw "Build step failed ($LASTEXITCODE): $program" }
}

$gradleArguments = @('-p', $PSScriptRoot, '--project-cache-dir', (Join-Path $CacheRoot 'gradle-project'),
    '--no-daemon', '--console=plain', 'assembleRelease')
if ($Offline) { $gradleArguments += '--offline' }
Invoke-Step $GradlePath $gradleArguments

$account = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
Invoke-Step 'icacls.exe' @($signing, '/inheritance:r', '/grant:r', "*$($account):(OI)(CI)(F)", '*S-1-5-18:(OI)(CI)(F)')
$store = Join-Path $signing 'private-server-universal.p12'
$passwordFile = Join-Path $signing 'key-password.txt'
if (!(Test-Path -LiteralPath $passwordFile)) {
    if (Test-Path -LiteralPath $store) { throw 'The password file for the existing signing key is missing.' }
    $bytes = [byte[]]::new(36)
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    [IO.File]::WriteAllText($passwordFile, [Convert]::ToBase64String($bytes) + [Environment]::NewLine, [Text.UTF8Encoding]::new($false))
}
if (!(Test-Path -LiteralPath $store)) {
    Invoke-Step $keytool @('-genkeypair', '-storetype', 'PKCS12', '-keystore', $store, '-storepass:file', $passwordFile,
        '-alias', 'private-server-universal', '-keyalg', 'RSA', '-keysize', '3072', '-validity', '10000',
        '-dname', 'CN=Private Remote Control Android')
}

$unsigned = Join-Path $env:GRADLE_USER_HOME 'private-server-universal-build\outputs\apk\release\PrivateRemoteControl-release-unsigned.apk'
$aligned = Join-Path $CacheRoot 'android-aligned.apk'
$signed = Join-Path $CacheRoot 'android-signed.apk'
if ($RdpArchive) {
    # Copy the FreeRDP native libraries into the APK, compressed: the manifest keeps
    # extractNativeLibs=true, so Android unpacks them at install (about 70 MB instead of 165 MB).
    Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
    $withRdp = Join-Path $CacheRoot 'android-rdp-unsigned.apk'
    Copy-Item -LiteralPath $unsigned -Destination $withRdp -Force
    $target = [IO.Compression.ZipFile]::Open($withRdp, 'Update')
    try {
        foreach ($reference in $RdpArchive) {
            Invoke-Step (Join-Path $tools 'apksigner.bat') @('verify', $reference)
            $source = [IO.Compression.ZipFile]::OpenRead((Get-Item -LiteralPath $reference).FullName)
            try {
                foreach ($entry in $source.Entries) {
                    # libsqlcipher is aFreeRDP's own bookmark store; the JNI client does not load it.
                    if ($entry.FullName -notmatch '^lib/[\w-]+/([\w.-]+\.so)$' -or $Matches[1] -eq 'libsqlcipher.so') { continue }
                    $existing = $target.GetEntry($entry.FullName)
                    if ($existing) { $existing.Delete() }
                    $copy = $target.CreateEntry($entry.FullName, [IO.Compression.CompressionLevel]::Optimal)
                    $in = $entry.Open(); $out = $copy.Open()
                    try { $in.CopyTo($out) } finally { $out.Dispose(); $in.Dispose() }
                }
            } finally { $source.Dispose() }
        }
    } finally { $target.Dispose() }
    $unsigned = $withRdp
}
Invoke-Step (Join-Path $tools 'zipalign.exe') @('-f', '-p', '4', $unsigned, $aligned)
Invoke-Step (Join-Path $tools 'apksigner.bat') @('sign', '--ks', $store, '--ks-key-alias', 'private-server-universal',
    '--ks-pass', "file:$passwordFile", '--v1-signing-enabled', 'false', '--v2-signing-enabled', 'true',
    '--v3-signing-enabled', 'true', '--v4-signing-enabled', 'false', '--out', $signed, $aligned)
Invoke-Step (Join-Path $tools 'apksigner.bat') @('verify', '--verbose', '--print-certs', $signed)

$apk = Join-Path $output 'Private-Remote-Control-Android.apk'
Copy-Item -LiteralPath $signed -Destination $apk -Force
Get-FileHash -LiteralPath $apk -Algorithm SHA256
