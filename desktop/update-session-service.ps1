param(
    [Parameter(Mandatory = $true)][string]$OwnerSid,
    [ValidatePattern('^[0-9a-fA-F]{64}$')][string]$ExpectedHash,
    [scriptblock]$AfterStart = {}
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'session-service-install-paths.ps1')
if (!(Test-Path -LiteralPath $serviceKey)) {
    & (Join-Path $PSScriptRoot 'install-session-service.ps1') @PSBoundParameters
    return
}
Assert-InstalledService
Assert-SessionDirectory $programRoot $secureProgram
Assert-SessionDirectory $installDirectory $secureProgram
Assert-SessionExecutable $installedExe
$project = Split-Path $PSScriptRoot -Parent
$builtExe = Join-Path $project 'runtime\desktop\PrivateRemoteControlDesktop.exe'
$hash = (Get-FileHash -LiteralPath $builtExe -Algorithm SHA256).Hash
if ($ExpectedHash -and $hash -ne $ExpectedHash) { throw 'The desktop companion failed package SHA-256 verification.' }
$stage = Copy-SessionPackageToStage $builtExe $hash
$backup = $stage + '.previous'
try {
    Set-SessionServiceLabel
    Stop-SessionAndWait
    $replaced = $false
    try {
        [IO.File]::Replace($stage, $installedExe, $backup)
        $replaced = $true
        if ((Get-FileHash -LiteralPath $installedExe -Algorithm SHA256).Hash -ne $hash) {
            throw 'The installed desktop companion failed SHA-256 verification.'
        }
        Start-SessionAndWait
        & $AfterStart
    } catch {
        $failure = $_
        try {
            if ($replaced -or [IO.File]::Exists($backup)) {
                Stop-SessionAndWait
                if ([IO.File]::Exists($installedExe)) { [IO.File]::Replace($backup, $installedExe, [NullString]::Value) }
                else { [IO.File]::Move($backup, $installedExe) }
            }
            Start-SessionAndWait
        } catch {
            throw "Session host update failed ($($failure.Exception.Message)); rollback failed ($($_.Exception.Message))."
        }
        throw $failure
    }
} finally {
    [IO.File]::Delete($stage)
}
try { [IO.File]::Delete($backup) } catch { Write-Warning "Could not remove the previous desktop companion: $($_.Exception.Message)" }
Write-SessionInstallHash $project $hash
Write-Host 'The lock screen session service was updated and is running.'
