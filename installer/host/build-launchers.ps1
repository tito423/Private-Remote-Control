# Builds the named, icon-bearing starters for Setup.ps1 and Uninstall.ps1 (see SetupLauncher.cs).
[CmdletBinding()]
param([Parameter(Mandatory = $true)][string]$OutputDirectory)
$ErrorActionPreference = 'Stop'
$csc = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
$icon = Join-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) 'windows-app\PrivateServer.App\app.ico'
foreach ($name in 'Setup', 'Uninstall') {
    $info = Join-Path ([IO.Path]::GetTempPath()) ('launcher-info-' + [Guid]::NewGuid().ToString('N') + '.cs')
    Set-Content -LiteralPath $info -Encoding UTF8 -Value ('static class LauncherInfo {{ public const string Title = "Private Remote Control - {0}"; public const string Script = "{0}.ps1"; }}' -f $name)
    $exe = Join-Path $OutputDirectory "Private Remote Control $name.exe"
    try {
        & $csc /nologo /codepage:65001 /optimize+ /target:exe /platform:x64 "/win32icon:$icon" "/out:$exe" (Join-Path $PSScriptRoot 'SetupLauncher.cs') $info
        if ($LASTEXITCODE -ne 0) { throw "Building the $name launcher failed." }
    } finally { Remove-Item -LiteralPath $info -ErrorAction SilentlyContinue }
}
