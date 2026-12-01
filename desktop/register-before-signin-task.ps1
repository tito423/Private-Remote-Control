[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$OwnerSid,
    [Parameter(Mandatory = $true)][string]$Node
)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$account = [Security.Principal.SecurityIdentifier]::new($OwnerSid)
$owner = $account.Translate([Security.Principal.NTAccount]).Value
$nodePath = (Get-Command $Node -CommandType Application -ErrorAction Stop).Source
$wscript = Join-Path $env:WINDIR 'System32\wscript.exe'
$arguments = '"{0}" "{1}" --before-logon' -f (Join-Path $project 'launch-windows.vbs'), $nodePath
$name = 'Private Server Universal - Before sign-in'
$action = New-ScheduledTaskAction -Execute $wscript -Argument $arguments -WorkingDirectory $project
$trigger = New-ScheduledTaskTrigger -AtStartup
$principal = New-ScheduledTaskPrincipal -UserId $owner -LogonType S4U -RunLevel Limited
$settingsArgs = @{
    AllowStartIfOnBatteries = $true
    DontStopIfGoingOnBatteries = $true
    ExecutionTimeLimit = [TimeSpan]::Zero
    MultipleInstances = 'IgnoreNew'
    RestartCount = 3
    RestartInterval = New-TimeSpan -Minutes 1
}
$settings = New-ScheduledTaskSettingsSet @settingsArgs
Register-ScheduledTask -TaskName $name -Action $action -Trigger $trigger -Principal $principal -Settings $settings -Force | Out-Null
try {
    Enable-ScheduledTask -TaskName $name | Out-Null
} catch {
    Write-Warning $_.Exception.Message
}
if ((Get-ScheduledTask -TaskName $name).State -eq 'Disabled') {
    & (Join-Path $env:WINDIR 'System32\schtasks.exe') /Change /TN $name /ENABLE
    if ($LASTEXITCODE -ne 0 -or (Get-ScheduledTask -TaskName $name).State -eq 'Disabled') {
        throw 'The before-sign-in task could not be enabled.'
    }
}
Write-Host "Registered: $name"
