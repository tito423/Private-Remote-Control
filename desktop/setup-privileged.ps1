[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][ValidateSet('Install','Uninstall')][string]$Action,
    [Parameter(Mandatory = $true)][string]$OwnerSid,
    [string]$Node
)
$ErrorActionPreference = 'Stop'
$bootTask = 'Private Server Universal - Before sign-in'
$project = Split-Path $PSScriptRoot -Parent
Start-Transcript -Path (Join-Path $project 'runtime\installer-service.log') -Append | Out-Null
try {
    $existingTask = Get-ScheduledTask -TaskName $bootTask -ErrorAction SilentlyContinue
    if ($existingTask) { Stop-ScheduledTask -InputObject $existingTask }
    if ($Action -eq 'Install') {
        & (Join-Path $PSScriptRoot 'update-session-service.ps1') -OwnerSid $OwnerSid
        & (Join-Path $PSScriptRoot 'register-before-signin-task.ps1') -OwnerSid $OwnerSid -Node $Node
    } else {
        if ($existingTask) { Unregister-ScheduledTask -InputObject $existingTask -Confirm:$false }
        & (Join-Path $PSScriptRoot 'uninstall-session-service.ps1') -OwnerSid $OwnerSid
    }
} catch {
    Write-Host $_.Exception.Message
    exit 1
} finally {
    Stop-Transcript | Out-Null
}
