$ErrorActionPreference = 'Stop'
$project = (Get-Item -LiteralPath $PSScriptRoot).Parent.Parent.FullName
$output = Join-Path $project 'runtime/android-rdp-probe'
$platform = Join-Path $env:ANDROID_HOME 'platforms/android-35/android.jar'
$tools = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0'
$classes = Join-Path $output 'classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
function Run([string]$command,[string[]]$arguments) {
    & $command @arguments
    if ($LASTEXITCODE -ne 0) { throw "Failed: $command" }
}
$unsigned = Join-Path $output 'probe-unsigned.apk'
$bytecode = Join-Path $output 'classes.jar'
$apk = Join-Path $output 'probe.apk'
Run (Join-Path $tools 'aapt2.exe') @('link','-o',$unsigned,'-I',$platform,'--manifest',(Join-Path $PSScriptRoot 'AndroidManifest.xml'))
Run 'javac.exe' @('--release','8','-Xlint:-options','-classpath',$platform,'-d',$classes,
    (Join-Path $PSScriptRoot 'RdpProbe.java'),(Join-Path $PSScriptRoot '../desktop-pointer/PointerProbe.java'))
Run 'jar.exe' @('cf',$bytecode,'-C',$classes,'.')
Run (Join-Path $tools 'd8.bat') @('--lib',$platform,'--min-api','29','--output',$output,$bytecode)
Run 'jar.exe' @('uf',$unsigned,'-C',$output,'classes.dex')
$keys = Join-Path $project 'runtime/android'
$protected = Import-Clixml -LiteralPath (Join-Path $keys 'signing-password.clixml')
$env:PRIVATE_SERVER_SIGNING = [System.Net.NetworkCredential]::new('', $protected).Password
try {
    Run (Join-Path $tools 'apksigner.bat') @('sign','--ks',(Join-Path $keys 'private-server.p12'),'--ks-pass','env:PRIVATE_SERVER_SIGNING','--v4-signing-enabled','false','--out',$apk,$unsigned)
} finally {
    Remove-Item Env:PRIVATE_SERVER_SIGNING -ErrorAction SilentlyContinue
}
Get-Item -LiteralPath $apk | Select-Object FullName,Length
