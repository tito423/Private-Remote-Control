param([Parameter(Mandatory = $true)][string]$OwnerSid)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'session-service-install-paths.ps1')
if (!(Test-Path -LiteralPath $serviceKey)) {
    & (Join-Path $PSScriptRoot 'install-session-service.ps1') -OwnerSid $OwnerSid
    return
}
Assert-InstalledService
Set-SessionServiceLabel
Assert-SessionDirectory $installDirectory $secureProgram
$project = Split-Path $PSScriptRoot -Parent
$builtExe = Join-Path $project 'runtime\desktop\PrivateRemoteControlDesktop.exe'
$hash = (Get-FileHash -LiteralPath $builtExe -Algorithm SHA256).Hash
$stage = Join-Path $installDirectory ([Guid]::NewGuid().ToString('N') + '.tmp')
$backup = $stage + '.previous'
[IO.File]::Copy($builtExe, $stage, $false)
try {
    if ((Get-FileHash -LiteralPath $stage -Algorithm SHA256).Hash -ne $hash) { throw 'The desktop companion changed during setup.' }
    $service = Get-Service -Name $serviceName
    try {
        Stop-Service -InputObject $service
        $service.WaitForStatus('Stopped', [TimeSpan]::FromSeconds(20))
        [IO.File]::Replace($stage, $installedExe, $backup)
        try {
            Start-Service -Name $serviceName
            $service.WaitForStatus('Running', [TimeSpan]::FromSeconds(20))
        } catch {
            Stop-Service -Name $serviceName -ErrorAction SilentlyContinue
            [IO.File]::Replace($backup, $installedExe, $null)
            Start-Service -Name $serviceName
            throw
        }
    } finally {
        $service.Dispose()
    }
} finally {
    [IO.File]::Delete($stage)
}
[IO.File]::Delete($backup)
$hash + '  ' + $installedExe | Set-Content -LiteralPath (Join-Path $project 'runtime\session-host-install.txt') -Encoding ASCII
