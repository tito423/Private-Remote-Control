param([string]$OutputPath, [string]$TestSource, [string]$TestEntry)
$ErrorActionPreference = 'Stop'
$directory = Join-Path (Split-Path $PSScriptRoot -Parent) 'runtime/desktop'
$framework = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319'
$compiler = Join-Path $framework 'csc.exe'
$output = if ($OutputPath) { $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath) }
    else { Join-Path $directory 'PrivateRemoteControlDesktop.exe' }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $output) | Out-Null
$sources = 'DesktopHost.cs', 'DesktopPower.cs', 'SessionService.cs', 'SessionOperations.cs', 'UacMonitor.cs',
    'UacPrompt.cs', 'PhoneMic.cs', 'StopBarFold.cs', 'TaskRules.cs', 'TaskTheme.cs', 'TaskOwner.cs',
    'TaskServices.cs', 'TaskProcesses.cs', 'TaskPerformance.cs', 'TaskRollback.cs', 'TaskRollbackPlan.cs',
    'TaskRollbackFiles.cs', 'TaskOperations.cs', 'DesktopCapture.cs', 'DxgiCapture.cs', 'DxgiNative.cs', 'StreamView.cs', 'TaskWindows.cs' |
    ForEach-Object { Join-Path $PSScriptRoot $_ }
$testArgs = @()
if ($TestSource -and $TestEntry) {
    $testArgs = @("/main:$TestEntry", (Resolve-Path -LiteralPath $TestSource).Path)
}
& $compiler /nologo /target:exe /platform:x64 /optimize+ /warnaserror+ "/win32icon:$(Join-Path (Split-Path $PSScriptRoot -Parent) 'installer/host/server.ico')" /reference:System.Drawing.dll /reference:System.Windows.Forms.dll /reference:System.Web.Extensions.dll /reference:System.ServiceProcess.dll /reference:System.Core.dll /reference:System.Management.dll /reference:Microsoft.CSharp.dll "/reference:$(Join-Path $framework 'WPF/UIAutomationClient.dll')" "/reference:$(Join-Path $framework 'WPF/UIAutomationTypes.dll')" "/reference:$(Join-Path $framework 'WPF/WindowsBase.dll')" "/out:$output" @sources @testArgs
if ($LASTEXITCODE -ne 0) { throw 'Windows desktop companion failed to build' }
Get-Item -LiteralPath $output | Select-Object FullName,Length
