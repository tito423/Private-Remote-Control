param([Parameter(Mandatory = $true)][string]$OwnerSid)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'session-service-install-paths.ps1')

$project = Split-Path -Parent $PSScriptRoot
$builtExe = Join-Path $project 'runtime\desktop\PrivateRemoteControlDesktop.exe'
if (!(Test-Path -LiteralPath $builtExe -PathType Leaf)) {
    throw 'The package is missing its desktop companion.'
}

if (Test-Path -LiteralPath $serviceKey) {
    throw 'Uninstall the existing lock screen session service before installing it again.'
}
Initialize-SessionDirectory $programRoot $secureProgram
Initialize-SessionDirectory $installDirectory $secureProgram
Initialize-SessionDirectory $secretDirectory $secureData

$builtHash = (Get-FileHash -LiteralPath $builtExe -Algorithm SHA256).Hash
if (!(Test-Path -LiteralPath $installedExe)) {
    [IO.File]::Copy($builtExe, $installedExe, $false)
}
$installedHash = (Get-FileHash -LiteralPath $installedExe -Algorithm SHA256).Hash
if ($builtHash -ne $installedHash) { throw 'The installed executable has a different SHA-256.' }

$create = 'create {0} binPath= "\"{1}\" service {2}" obj= LocalSystem start= auto' -f $serviceName, $installedExe, $owner.Value
Invoke-SessionServiceControl $create
Assert-InstalledService
Set-SessionServiceLabel
Invoke-SessionServiceControl ("failure {0} reset= 86400 actions= restart/5000/restart/15000/restart/60000" -f $serviceName)
Invoke-SessionServiceControl ("failureflag {0} 1" -f $serviceName)

if (![Diagnostics.EventLog]::SourceExists($serviceName)) {
    New-EventLog -LogName Application -Source $serviceName
} elseif ([Diagnostics.EventLog]::LogNameFromSourceName($serviceName, '.') -ne 'Application') {
    throw 'The event source already belongs to a different log.'
}
('{0}  {1}' -f $installedHash, $installedExe) |
    Set-Content -LiteralPath (Join-Path $project 'runtime\session-host-install.txt') -Encoding ASCII

Start-Service -Name $serviceName
$service = Get-Service -Name $serviceName
try { $service.WaitForStatus('Running', [TimeSpan]::FromSeconds(20)) }
finally { $service.Dispose() }
Write-Host 'The lock screen session service is running.'
