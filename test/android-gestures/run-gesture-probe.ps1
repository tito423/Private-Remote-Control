# Checks the remote screen's touch gestures on a test emulator, against any built APK of the app.
# The APK is re-signed with a throwaway key, because a probe must share the app's signature.
param([Parameter(Mandatory)][ValidatePattern('^emulator-\d+$')][string]$Serial, [Parameter(Mandatory)][string]$Apk)
$ErrorActionPreference = 'Stop'
$packages = 'app.privateremotecontrol', 'app.privateserver.probe'
$tools = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'
$platform = Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$java = Join-Path $env:JAVA_HOME 'bin'
$work = Join-Path ([IO.Path]::GetTempPath()) ('prc-gestures-' + [Guid]::NewGuid().ToString('N'))
$classes = Join-Path $work 'classes'
New-Item -ItemType Directory -Path $classes | Out-Null

function Invoke-Tool([string]$program, [string[]]$arguments) {
    # Several tools print notes on stderr; only the exit code decides.
    $ErrorActionPreference = 'Continue'
    & $program @arguments
    if ($LASTEXITCODE -ne 0) { throw "Failed ($LASTEXITCODE): $program" }
}

$installed = @()
try {
    $probe = Join-Path $work 'probe-unsigned.apk'
    Invoke-Tool "$tools\aapt2.exe" @('link', '-o', $probe, '-I', $platform, '--manifest', "$PSScriptRoot\AndroidManifest.xml")
    Invoke-Tool "$java\javac.exe" @('--release', '11', '-encoding', 'UTF-8', '-classpath', $platform, '-d', $classes, "$PSScriptRoot\GestureProbe.java")
    Invoke-Tool "$java\jar.exe" @('cf', "$work\classes.jar", '-C', $classes, '.')
    Invoke-Tool "$tools\d8.bat" @('--lib', $platform, '--min-api', '29', '--output', $work, "$work\classes.jar")
    Invoke-Tool "$java\jar.exe" @('uf', $probe, '-C', $work, 'classes.dex')

    $key = "$work\throwaway.p12"
    $env:PRC_PROBE_KEY = [Guid]::NewGuid().ToString('N')
    Invoke-Tool "$java\keytool.exe" @('-genkeypair', '-storetype', 'PKCS12', '-keystore', $key, '-storepass:env', 'PRC_PROBE_KEY',
        '-alias', 'probe', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '2', '-dname', 'CN=Gesture QA') 2>$null
    foreach ($pair in @($Apk, "$work\app.apk"), @($probe, "$work\probe.apk")) {
        Invoke-Tool "$tools\apksigner.bat" @('sign', '--ks', $key, '--ks-pass', 'env:PRC_PROBE_KEY', '--v4-signing-enabled', 'false', '--out', $pair[1], $pair[0])
    }
    foreach ($index in 0, 1) {
        # Plain install: it fails when a copy is already there, so nobody's own install is replaced or removed.
        Invoke-Tool $adb @('-s', $Serial, 'install', @("$work\app.apk", "$work\probe.apk")[$index]) | Out-Null
        $installed += $packages[$index]
    }
    $report = Invoke-Tool $adb @('-s', $Serial, 'shell', 'am', 'instrument', '-r', '-w', 'app.privateserver.probe/.GestureProbe') | Out-String
    Write-Output $report.Trim()
    if ($report -notmatch 'INSTRUMENTATION_CODE: -1') { throw 'Gesture check failed.' }
} finally {
    Remove-Item Env:PRC_PROBE_KEY -ErrorAction SilentlyContinue
    foreach ($name in $installed) { & $adb -s $Serial uninstall $name | Out-Null }
    Remove-Item -LiteralPath $work -Recurse -Force
}
