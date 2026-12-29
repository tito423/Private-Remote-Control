[CmdletBinding(SupportsShouldProcess, ConfirmImpact = 'Medium')]
param(
    [Parameter(Mandatory)][ValidatePattern('^S-1-5-21(?:-\d{1,10}){4}$')][string]$OwnerSid,
    [Parameter(Mandatory)][string]$Node,
    [string]$ConfigSource,
    [string]$LegacyState,
    [string]$AppSource = (Split-Path -Parent $PSScriptRoot)
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'server-service-install-paths.ps1')

if (!(Test-Path -LiteralPath $serviceKey)) {
    if (!$ConfigSource -or !$LegacyState) { throw 'A first installation needs -ConfigSource and -LegacyState.' }
    & (Join-Path $PSScriptRoot 'install-server-service.ps1') -OwnerSid $OwnerSid -Node $Node `
        -ConfigSource $ConfigSource -LegacyState $LegacyState -AppSource $AppSource
    return
}
if (!$PSCmdlet.ShouldProcess('PrivateRemoteControlServer', 'Stop the service, replace its verified files, start it and wait for its port')) { return }

$record = Read-ServerJournal
if ($record.Phase -ne 'Active') { throw 'A migration was interrupted. Run server-service rollback before updating.' }
Assert-RegisteredServer $record.Config
Assert-ServerAccess $record.Config
$port = [int](Get-Content -LiteralPath $record.Config -Raw -Encoding UTF8 | ConvertFrom-Json).port

$files = @(Get-ServerPackageFiles ([IO.Path]::GetFullPath($AppSource))) + (Get-ServerNodeFile $Node)
# Everything is verified before the running server is touched.
Assert-ServerPackageSources $files
$changed = @(Get-ChangedServerFiles $files)

Wait-ServerStopped
Invoke-ServerFileSwap $changed -Activate { Start-ServerAndWait $port } `
    -BeforeRestore { Wait-ServerStopped } -AfterRestore { Start-ServerAndWait $port }
Write-Host 'The LocalSystem server service was updated and is answering.'
