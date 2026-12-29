[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][ValidateSet('Install','InstallServices','Uninstall')][string]$Action,
    [Parameter(Mandatory = $true)][string]$OwnerSid,
    [string]$Node,
    [string]$ConfigSource,
    [string]$LegacyState
)
$ErrorActionPreference = 'Stop'
$bootTask = 'Private Remote Control - Before sign-in'
$project = Split-Path $PSScriptRoot -Parent
$mutex = [Threading.Mutex]::new($false, 'Global\PrivateRemoteControl.ServiceSetup')
$locked = $false
$logging = $false
try {
    try { $locked = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $locked = $true }
    if (!$locked) { throw 'Another Private Remote Control service setup is running.' }
    Start-Transcript -Path (Join-Path $project 'runtime\installer-service.log') -Append | Out-Null
    $logging = $true
    if ($Action -eq 'InstallServices') {
        # Fail on an unrelated elevated identity or a damaged package before changing either service.
        . (Join-Path $PSScriptRoot 'server-service-install-paths.ps1')
        $files = @(Get-ServerPackageFiles $project) + (Get-ServerNodeFile $Node)
        Assert-ServerPackageSources $files
        if (Test-Path -LiteralPath $serviceKey) {
            $record = Read-ServerJournal
            if ($record.Phase -ne 'Active') { throw 'Roll back the interrupted server migration before updating.' }
            Assert-RegisteredServer $record.Config
            Assert-ServerAccess $record.Config
        } else {
            Assert-ServerAccess $ConfigSource -Legacy
            Assert-ServerAccess $LegacyState -Legacy
        }
        # The session installer creates the shared directories with the ACLs both services expect.
        $sessionFile = $files | Where-Object PackagePath -EQ 'runtime/desktop/PrivateRemoteControlDesktop.exe'
        $serverUpdate = Join-Path $PSScriptRoot 'update-server-service.ps1'
        $serverArgs = @{ OwnerSid = $OwnerSid; Node = $Node }
        if ($ConfigSource) { $serverArgs.ConfigSource = $ConfigSource; $serverArgs.LegacyState = $LegacyState }
        # Keep the previous session binary until the server has also started and answered.
        & (Join-Path $PSScriptRoot 'update-session-service.ps1') -OwnerSid $OwnerSid -ExpectedHash $sessionFile.Expected `
            -AfterStart { & $serverUpdate @serverArgs }
        return
    }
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
    try { if ($logging) { Stop-Transcript | Out-Null } }
    finally {
        if ($locked) { $mutex.ReleaseMutex() }
        $mutex.Dispose()
    }
}
