$ErrorActionPreference = 'Stop'
$node = (Get-Command node.exe -CommandType Application -ErrorAction Stop).Source
& $node --version | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Install Node.js LTS before running setup.' }
$install = Join-Path $env:LOCALAPPDATA 'Private Server Public'
$app = Join-Path $install 'app'
$windows = Join-Path $install 'windows'
$serverTask = 'Private Server Public - Windows companion'
$appTask = 'Private Server Public - Windows App'

function Copy-PackageDirectory([string]$source, [string]$destination) {
    & robocopy.exe $source $destination /E /XJ /NFL /NDL /NJH /NJS /NP | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Could not copy $source" }
}
if (!(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'app\server.mjs')) -or
    !(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'windows\PrivateServer.exe'))) {
    throw 'Extract the entire installer ZIP before running Setup.cmd.'
}
foreach ($name in @($appTask, $serverTask)) {
    if (Get-ScheduledTask -TaskName $name -ErrorAction SilentlyContinue) { Stop-ScheduledTask -TaskName $name }
}
Copy-PackageDirectory (Join-Path $PSScriptRoot 'app') $app
Copy-PackageDirectory (Join-Path $PSScriptRoot 'windows') $windows
$setup = Join-Path $app 'scripts\setup.ps1'
& $setup -Node $node -DeferPairing

$config = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $app 'config.local.json') | ConvertFrom-Json
$account = [Security.Principal.WindowsIdentity]::GetCurrent().Name
$trigger = New-ScheduledTaskTrigger -AtLogOn -User $account
$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero)
$principal = New-ScheduledTaskPrincipal -UserId $account -LogonType Interactive -RunLevel Limited
$wscript = Join-Path $env:WINDIR 'System32\wscript.exe'
$serverAction = New-ScheduledTaskAction -Execute $wscript -Argument ('"' + (Join-Path $app 'launch-windows.vbs') + '" "' + $node + '"') -WorkingDirectory $app
Register-ScheduledTask -TaskName $serverTask -Action $serverAction -Trigger $trigger -Settings $settings -Principal $principal -Force | Out-Null
Start-ScheduledTask -TaskName $serverTask
$ready = $false
for ($i = 0; $i -lt 30 -and !$ready; $i++) {
    $client = [Net.Sockets.TcpClient]::new()
    try {
        $client.Connect('127.0.0.1', [int]$config.port)
        $ready = Test-Path -LiteralPath (Join-Path $app 'runtime\admin-channel.json')
    } catch {
        $ready = $false
    } finally { $client.Dispose() }
    if (!$ready) { Start-Sleep -Milliseconds 500 }
}
if (!$ready) { throw 'The server did not start. See app\runtime\server.log in the installation folder.' }

$exe = Join-Path $windows 'PrivateServer.exe'
$arguments = '--project-dir "' + $app + '"'
$appAction = New-ScheduledTaskAction -Execute $exe -Argument ('--minimized ' + $arguments) -WorkingDirectory $app
Register-ScheduledTask -TaskName $appTask -Action $appAction -Trigger $trigger -Settings $settings -Principal $principal -Force | Out-Null
$programs = [Environment]::GetFolderPath('Programs')
$shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut((Join-Path $programs 'Private Server Public.lnk'))
$shortcut.TargetPath = $exe
$shortcut.Arguments = $arguments
$shortcut.WorkingDirectory = $app
$shortcut.Save()
Start-Process -FilePath $exe -ArgumentList $arguments -WorkingDirectory $app -WindowStyle Hidden
& $setup -Node $node
