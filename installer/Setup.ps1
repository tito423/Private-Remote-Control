[CmdletBinding()]
param([ValidateRange(1,65535)][int]$LocalPort = 4872, [ValidateRange(1,65535)][int]$HttpsPort = 10000)
$ErrorActionPreference = 'Stop'
if (Test-Path -LiteralPath 'HKLM:\SYSTEM\CurrentControlSet\Services\PrivateRemoteControlServer') {
    throw 'Roll back the LocalSystem server with uninstall-server-service.ps1 before using legacy Setup.'
}
$install = Join-Path $env:LOCALAPPDATA 'Private Remote Control'
$app = Join-Path $install 'app'
$windows = Join-Path $install 'windows'
$node = Join-Path $install 'node\node.exe'
$serverTask = 'Private Remote Control - Windows companion'
$appTask = 'Private Remote Control - Windows App'

function Copy-PackageDirectory([string]$source, [string]$destination) {
    # /R:5 /W:2: a locked file fails in ~10 s with a message instead of robocopy's default endless retries.
    & robocopy.exe $source $destination /E /XJ /NFL /NDL /NJH /NJS /NP /R:5 /W:2 | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Could not copy $source. Close Private Remote Control and run Setup again." }
}
if (!(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'app\server.mjs')) -or
    !(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'windows\PrivateRemoteControl.exe'))) {
    throw 'Extract the entire installer ZIP before running Setup.cmd.'
}
# Before anything is stopped or copied, so an update never leaves the computer without its server.
& (Join-Path $PSScriptRoot 'app\scripts\connect-tailscale.ps1') | Out-Null

foreach ($name in @($appTask, $serverTask)) {
    if (Get-ScheduledTask -TaskName $name -ErrorAction SilentlyContinue) { Stop-ScheduledTask -TaskName $name }
}
# An open Windows app (started from the Start menu or by an earlier Setup) locks its files during an update.
$running = Get-Process -Name PrivateRemoteControl -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$windows\*" }
if ($running) {
    Write-Host 'Closing the open Private Remote Control window to update it.'
    $running | ForEach-Object { if (!$_.CloseMainWindow() -or !$_.WaitForExit(5000)) { Stop-Process -Id $_.Id -Force } }
}
Copy-PackageDirectory (Join-Path $PSScriptRoot 'app') $app
Copy-PackageDirectory (Join-Path $PSScriptRoot 'windows') $windows
& (Join-Path $PSScriptRoot 'Install-Node.ps1') -Destination $node
$setup = Join-Path $app 'scripts\setup.ps1'
& $setup -Node $node -LocalPort $LocalPort -HttpsPort $HttpsPort -DeferPairing
# During an update the server runs again before the administrator prompt, so the owner's phone can answer it.
if (Get-ScheduledTask -TaskName $serverTask -ErrorAction SilentlyContinue) { Start-ScheduledTask -TaskName $serverTask }

$config = Get-Content -Raw -Encoding UTF8 -LiteralPath (Join-Path $app 'config.local.json') | ConvertFrom-Json
$identity = [Security.Principal.WindowsIdentity]::GetCurrent()
$account = $identity.Name
Write-Host 'وافق مرة واحدة عشان خدمة شاشة القفل ومهمة التشغيل قبل الدخول يتثبتوا.'
Write-Host 'Approve the administrator prompt once to install the lock-screen service and the before-sign-in task.'
$privileged = Join-Path $app 'desktop\setup-privileged.ps1'
$arguments = '-NoProfile -ExecutionPolicy Bypass -File "{0}" -Action Install -OwnerSid "{1}" -Node "{2}"' -f $privileged, $identity.User.Value, $node
$powerShell = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
$elevated = Start-Process -FilePath $powerShell -Verb RunAs -Wait -PassThru -ArgumentList $arguments
if ($elevated.ExitCode -ne 0) { throw 'Service setup failed. See app\runtime\installer-service.log.' }
$trigger = New-ScheduledTaskTrigger -AtLogOn -User $account
$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero)
$principal = New-ScheduledTaskPrincipal -UserId $account -LogonType Interactive -RunLevel Limited
$serverHost = Join-Path $app 'Private Remote Control Server.exe'
$serverArguments = '--cwd "{0}" --log "{1}" "{2}" "{3}"' -f $app, (Join-Path $app 'runtime\server.log'), $node, (Join-Path $app 'server.mjs')
$serverAction = New-ScheduledTaskAction -Execute $serverHost -Argument $serverArguments -WorkingDirectory $app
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

$exe = Join-Path $windows 'PrivateRemoteControl.exe'
$arguments = '--project-dir "' + $app + '"'
$appAction = New-ScheduledTaskAction -Execute $exe -Argument ('--minimized ' + $arguments) -WorkingDirectory $app
Register-ScheduledTask -TaskName $appTask -Action $appAction -Trigger $trigger -Settings $settings -Principal $principal -Force | Out-Null
$programs = [Environment]::GetFolderPath('Programs')
$shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut((Join-Path $programs 'Private Remote Control.lnk'))
$shortcut.TargetPath = $exe
$shortcut.Arguments = $arguments
$shortcut.WorkingDirectory = $app
$shortcut.IconLocation = "$exe,0"
$shortcut.Description = 'Private Remote Control'
$shortcut.Save()
Start-Process -FilePath $exe -ArgumentList $arguments -WorkingDirectory $app
& $setup -Node $node -LocalPort $LocalPort -HttpsPort $HttpsPort
