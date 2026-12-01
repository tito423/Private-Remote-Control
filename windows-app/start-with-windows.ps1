param(
    [switch]$Disable
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$exePath = Join-Path $projectRoot 'dist\PrivateRemoteControl-Windows\PrivateRemoteControl.exe'
$taskName = 'Private Remote Control - Windows App'

if ($Disable) {
    Unregister-ScheduledTask -TaskName $taskName -Confirm:$false -ErrorAction SilentlyContinue
    Write-Host "Removed scheduled logon task '$taskName'."
    exit 0
}

if (!(Test-Path -LiteralPath $exePath -PathType Leaf)) {
    throw "Portable build not found at $exePath. Run windows-app\build-portable.ps1 first."
}

$account = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name
$action = New-ScheduledTaskAction -Execute $exePath -Argument "--minimized --project-dir `"$projectRoot`"" -WorkingDirectory $projectRoot
$trigger = New-ScheduledTaskTrigger -AtLogOn -User $account
$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero)
$principal = New-ScheduledTaskPrincipal -UserId $account -LogonType Interactive -RunLevel Limited
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Settings $settings -Principal $principal -Force | Out-Null
Write-Host "Registered logon task '$taskName' -> $exePath --minimized"
