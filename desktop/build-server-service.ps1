param([string]$OutputPath = (Join-Path $PSScriptRoot '..\runtime\desktop\PrivateRemoteControlServer.exe'))
$ErrorActionPreference = 'Stop'
$framework = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319'
$output = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath)
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $output) | Out-Null
$sources = 'ServerService.cs', 'ServerServiceOptions.cs', 'ServerNodeProcess.cs', 'ServerAdminPipe.cs' |
    ForEach-Object { Join-Path $PSScriptRoot $_ }
& (Join-Path $framework 'csc.exe') /nologo /target:exe /platform:x64 /optimize+ /warn:4 /warnaserror+ `
    /reference:System.ServiceProcess.dll /reference:System.Web.Extensions.dll "/out:$output" @sources
if ($LASTEXITCODE -ne 0) { throw 'Windows server service failed to build.' }
Get-Item -LiteralPath $output
