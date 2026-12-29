[CmdletBinding(SupportsShouldProcess, ConfirmImpact = 'Medium')]
param(
    [Parameter(Mandatory)][ValidatePattern('^S-1-5-21(?:-\d{1,10}){4}$')][string]$OwnerSid
)
$ErrorActionPreference = 'Stop'
if (!$PSCmdlet.ShouldProcess('PrivateRemoteControlServer and its two legacy scheduled tasks',
        'Stop the service, restore current pairing state, and re-enable the original tasks')) { return }
. (Join-Path $PSScriptRoot 'server-service-install-paths.ps1')
Assert-ServerCaller

if (!(Test-Path -LiteralPath $journalFile)) {
    if (Test-Path -LiteralPath $serviceKey) { throw 'Refusing to touch a service without its migration record.' }
    Write-Host 'There is no server service migration to roll back.'
    return
}
$record = Read-ServerJournal
if ($record.Phase -eq 'RolledBack' -and !(Test-Path -LiteralPath $serviceKey)) { return }
$present = Test-Path -LiteralPath $serviceKey
if ($present) {
    Assert-RegisteredServer $record.Config
    Wait-ServerStopped
}
if ($record.Phase -in @('Starting', 'Active')) { Restore-LegacyServerState $record.LegacyState }
if ($present) { Invoke-ServerControl "delete $serviceName" }
Retire-ServerChannel
Restore-LegacyTasks $record.Tasks
$record.Phase = 'RolledBack'
Write-ServerJson $journalFile $record
Write-Host 'The original startup tasks were restored. Verified service files were retained.'
