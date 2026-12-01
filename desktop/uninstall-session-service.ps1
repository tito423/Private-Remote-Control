param([Parameter(Mandatory = $true)][string]$OwnerSid)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'session-service-install-paths.ps1')

if (Test-Path -LiteralPath $serviceKey) {
    Assert-InstalledService
    $service = Get-Service -Name $serviceName
    try {
        if ($service.Status -ne 'Stopped') {
            Stop-Service -InputObject $service
            $service.WaitForStatus('Stopped', [TimeSpan]::FromSeconds(20))
        }
    } finally { $service.Dispose() }
    Invoke-SessionServiceControl ("delete {0}" -f $serviceName)
}
if (Test-Path -LiteralPath $programRoot) {
    Assert-SessionDirectory $programRoot $secureProgram
    if (Test-Path -LiteralPath $installDirectory) {
        Assert-SessionDirectory $installDirectory $secureProgram
        [IO.File]::Delete($installedExe)
        [IO.Directory]::Delete($installDirectory)
    }
    if (!(Get-ChildItem -LiteralPath $programRoot -Force | Select-Object -First 1)) { [IO.Directory]::Delete($programRoot) }
}
if (Test-Path -LiteralPath $secretDirectory) {
    Assert-SessionDirectory $secretDirectory $secureData
    [IO.File]::Delete($secretFile)
    if (!(Get-ChildItem -LiteralPath $secretDirectory -Force | Select-Object -First 1)) {
        [IO.Directory]::Delete($secretDirectory)
    }
}
if ([Diagnostics.EventLog]::SourceExists($serviceName)) { Remove-EventLog -Source $serviceName }
Write-Host 'The lock screen session service was removed.'
