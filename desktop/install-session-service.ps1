param(
    [Parameter(Mandatory = $true)][string]$OwnerSid,
    [ValidatePattern('^[0-9a-fA-F]{64}$')][string]$ExpectedHash,
    [scriptblock]$AfterStart = {}
)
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
if ($ExpectedHash -and $builtHash -ne $ExpectedHash) { throw 'The desktop companion failed package SHA-256 verification.' }
if (!(Test-Path -LiteralPath $installedExe)) {
    $stage = Copy-SessionPackageToStage $builtExe $builtHash
    try { [IO.File]::Move($stage, $installedExe) }
    finally { [IO.File]::Delete($stage) }
}
Assert-SessionExecutable $installedExe
$installedHash = (Get-FileHash -LiteralPath $installedExe -Algorithm SHA256).Hash
if ($builtHash -ne $installedHash) { throw 'The installed executable has a different SHA-256.' }

$create = 'create {0} binPath= "\"{1}\" service {2}" obj= LocalSystem start= auto' -f $serviceName, $installedExe, $owner.Value
Invoke-SessionServiceControl $create
try {
    Assert-InstalledService
    Set-SessionServiceLabel
    Invoke-SessionServiceControl ("failure {0} reset= 86400 actions= restart/5000/restart/15000/restart/60000" -f $serviceName)
    Invoke-SessionServiceControl ("failureflag {0} 1" -f $serviceName)

    if (![Diagnostics.EventLog]::SourceExists($serviceName)) {
        New-EventLog -LogName Application -Source $serviceName
    } elseif ([Diagnostics.EventLog]::LogNameFromSourceName($serviceName, '.') -ne 'Application') {
        throw 'The event source already belongs to a different log.'
    }
    Start-SessionAndWait
    & $AfterStart
} catch {
    $failure = $_
    try {
        Stop-SessionAndWait
        Invoke-SessionServiceControl "delete $serviceName"
    } catch {
        throw "Session service installation failed ($($failure.Exception.Message)); rollback failed ($($_.Exception.Message))."
    }
    throw $failure
}
Write-SessionInstallHash $project $installedHash
Write-Host 'The lock screen session service is running.'
