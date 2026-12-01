# Builds "Private Remote Control Server.exe": a small named host that starts
# node server.mjs with no window, so Task Manager shows the app's name and
# icon instead of an anonymous wscript/cmd/node, and nothing hidden can block
# Windows shutdown. Uses the C# compiler that ships with Windows (.NET Framework 4).
[CmdletBinding()]
param([Parameter(Mandatory = $true)][string]$OutputPath)
$ErrorActionPreference = 'Stop'
$csc = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
$info = Join-Path ([IO.Path]::GetTempPath()) ('host-info-' + [Guid]::NewGuid().ToString('N') + '.cs')
Set-Content -LiteralPath $info -Encoding UTF8 -Value 'static class HostInfo { public const string Title = "Private Remote Control - server"; }'
try {
    New-Item -ItemType Directory -Force -Path (Split-Path $OutputPath -Parent) | Out-Null
    & $csc /nologo /codepage:65001 /optimize+ /target:winexe /platform:anycpu "/win32icon:$(Join-Path $PSScriptRoot 'server.ico')" "/out:$OutputPath" (Join-Path $PSScriptRoot 'TaskHost.cs') $info
    if ($LASTEXITCODE -ne 0) { throw 'Building the server host failed.' }
} finally { Remove-Item -LiteralPath $info -ErrorAction SilentlyContinue }
