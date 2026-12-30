param([string]$OutputPath)
$ErrorActionPreference = 'Stop'
$directory = Join-Path (Split-Path $PSScriptRoot -Parent) 'runtime/desktop'
$framework = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319'
$compiler = Join-Path $framework 'csc.exe'
$output = if ($OutputPath) { $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath) }
    else { Join-Path $directory 'PrivateRemoteControlDesktop.exe' }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $output) | Out-Null
$sources = 'DesktopHost.cs', 'DesktopPower.cs', 'SessionService.cs', 'SessionOperations.cs', 'UacMonitor.cs',
    'UacPrompt.cs', 'PhoneMic.cs', 'StopBarFold.cs', 'DesktopCapture.cs', 'DxgiCapture.cs', 'DxgiNative.cs' | ForEach-Object { Join-Path $PSScriptRoot $_ }
& $compiler /nologo /target:exe /platform:x64 /optimize+ /warnaserror+ "/win32icon:$(Join-Path (Split-Path $PSScriptRoot -Parent) 'installer/host/server.ico')" /reference:System.Drawing.dll /reference:System.Windows.Forms.dll /reference:System.Web.Extensions.dll /reference:System.ServiceProcess.dll /reference:System.Core.dll /reference:System.Management.dll "/reference:$(Join-Path $framework 'WPF/UIAutomationClient.dll')" "/reference:$(Join-Path $framework 'WPF/UIAutomationTypes.dll')" "/reference:$(Join-Path $framework 'WPF/WindowsBase.dll')" "/out:$output" @sources
if ($LASTEXITCODE -ne 0) { throw 'Windows desktop companion failed to build' }
Get-Item -LiteralPath $output | Select-Object FullName,Length
