[CmdletBinding(SupportsShouldProcess, ConfirmImpact = 'Medium')]
param(
    [Parameter(Mandatory)][ValidatePattern('^S-1-5-21(?:-\d{1,10}){4}$')][string]$OwnerSid,
    [Parameter(Mandatory)][string]$Node,
    [Parameter(Mandatory)][string]$ConfigSource,
    [Parameter(Mandatory)][string]$LegacyState,
    [string]$AppSource = (Split-Path -Parent $PSScriptRoot),
    [ValidateSet('ProgramData', 'InstalledApp')][string]$ConfigurationLocation = 'ProgramData'
)
$ErrorActionPreference = 'Stop'
if (!$PSCmdlet.ShouldProcess('PrivateRemoteControlServer and its two legacy scheduled tasks',
        'Verify and stage the protected runtime, disable the legacy tasks and start the LocalSystem service')) { return }
. (Join-Path $PSScriptRoot 'server-service-install-paths.ps1')
Assert-ServerCaller

$configPath = if ($ConfigurationLocation -eq 'ProgramData') { Join-Path $dataBase 'config.local.json' }
    else { Join-Path $programRoot 'app\config.local.json' }
$configSourcePath = [IO.Path]::GetFullPath($ConfigSource)
$legacy = [IO.Path]::GetFullPath($LegacyState)
$app = [IO.Path]::GetFullPath($AppSource)
Assert-ServerAccess $configSourcePath -Legacy
Assert-ServerAccess $legacy -Legacy
if ($legacy.StartsWith($dataRoot + '\', [StringComparison]::OrdinalIgnoreCase)) {
    throw 'The legacy state must be separate from the service state.'
}

foreach ($dir in @($programBase, $programRoot, (Join-Path $programRoot 'app'),
        (Join-Path $programRoot 'app\desktop'), $dataBase, $dataRoot, (Join-Path $dataRoot 'runtime'),
        (Join-Path $dataRoot 'runtime\desktop'), $stateRoot, (Join-Path $dataRoot 'logs'), (Join-Path $dataRoot 'temp'))) {
    Initialize-ServerDirectory $dir
}
Initialize-ServerDirectory (Split-Path -Parent $channelFile) -OwnerRead

if (Test-Path -LiteralPath $serviceKey) {
    $record = Read-ServerJournal
    Assert-RegisteredServer $configPath
    if ($record.Phase -ne 'Active' -or $record.LegacyState -ne $legacy) {
        throw 'A migration was interrupted. Run server-service rollback before retrying.'
    }
    $files = @(Get-ServerPackageFiles $app) + (Get-ServerNodeFile $Node)
    if (@(Get-ChangedServerFiles $files).Count) { throw 'Use update-server-service.ps1 to replace the installed server files.' }
    Write-Host 'The verified LocalSystem server service is already installed.'
    return
}

$files = @(Get-ServerPackageFiles $app) + (Get-ServerNodeFile $Node)
Assert-ServerPackageSources $files
foreach ($file in $files) { Copy-VerifiedServerFile $file.Source $file.Destination $file.Expected }

$record = $null
if (Test-Path -LiteralPath $journalFile) {
    $record = Read-ServerJournal
    if ($record.Phase -ne 'RolledBack') { throw 'Rollback the incomplete migration before retrying.' }
}
if ((Test-Path -LiteralPath $configPath) -and !$record) {
    throw 'The destination configuration already exists outside this migration.'
}
if (Test-Path -LiteralPath $configPath) { Assert-ServerAccess $configPath }
$config = Get-Content -LiteralPath $configSourcePath -Raw -Encoding UTF8 | ConvertFrom-Json
if (($config.tailscale.login -eq 'you@example.invalid') -or !$config.tailscale.host) {
    throw 'Use the configured installation as the migration source.'
}
$config | Add-Member -NotePropertyName ownerSid -NotePropertyValue $owner.Value -Force

$tasks = @(foreach ($name in $taskNames) {
    $task = Get-LegacyTask $name
    if ($task) { [PSCustomObject]@{ Name = $name; Enabled = [bool]$task.Settings.Enabled; Running = $task.State -eq 'Running' } }
})
$record = [PSCustomObject]@{ Owner = $owner.Value; Config = $configPath; Tasks = $tasks; LegacyState = $legacy; Phase = 'Prepared' }
Write-ServerJson $journalFile $record
$registered = $false
$tasksChanged = $false
try {
    Write-ServerJson $configPath $config
    & $installedExe --dry-run $configPath $owner.Value
    if ($LASTEXITCODE -ne 0) { throw 'The compiled service rejected the protected installation.' }
    $bin = '\"{0}\" \"{1}\" \"{2}\"' -f $installedExe, $configPath, $owner.Value
    Invoke-ServerControl ('create {0} binPath= "{1}" obj= LocalSystem start= demand DisplayName= "Private Remote Control - Server"' -f $serviceName, $bin)
    $registered = $true
    Assert-RegisteredServer $configPath
    Invoke-ServerControl ('description {0} "Private Remote Control: authenticated Tailscale server available before and after Windows sign-in."' -f $serviceName)
    Invoke-ServerControl "failure $serviceName reset= 86400 actions= restart/5000/restart/15000/restart/60000"
    Invoke-ServerControl "failureflag $serviceName 1"
    foreach ($entry in $tasks) {
        $task = Get-LegacyTask $entry.Name
        $tasksChanged = $true
        Disable-ScheduledTask -InputObject $task | Out-Null
        if ($task.State -eq 'Running') { Stop-ScheduledTask -InputObject $task }
    }
    foreach ($entry in $tasks) {
        $deadline = [DateTime]::UtcNow.AddSeconds(15)
        do {
            $task = Get-LegacyTask $entry.Name
            if ($task.State -ne 'Running' -and !$task.Settings.Enabled) { break }
            Start-Sleep -Milliseconds 250
        } while ([DateTime]::UtcNow -lt $deadline)
        if ($task.State -eq 'Running' -or $task.Settings.Enabled) { throw 'A legacy task did not stop and disable.' }
    }
    foreach ($file in $stateFiles) {
        $source = Join-Path $legacy $file
        $target = Join-Path $stateRoot $file
        if (Test-Path -LiteralPath $source) {
            Assert-ServerAccess $source -Legacy
            Write-ServerBytes $target ([IO.File]::ReadAllBytes($source))
        } elseif ($file -eq 'devices.json') {
            Write-ServerBytes $target ([Text.Encoding]::UTF8.GetBytes('[]'))
        } elseif ($file -eq 'server-identity.json') {
            throw 'The legacy server identity is missing.'
        }
    }
    $record.Phase = 'Starting'
    Write-ServerJson $journalFile $record
    Start-ServerAndWait ([int]$config.port)
    Invoke-ServerControl "config $serviceName start= auto"
    $record.Phase = 'Active'
    Write-ServerJson $journalFile $record
    Write-Host 'The LocalSystem server service is ready. Legacy tasks were retained and disabled.'
} catch {
    if ($registered) {
        Wait-ServerStopped
        if ($record.Phase -in @('Starting', 'Active')) { Restore-LegacyServerState $record.LegacyState }
        Invoke-ServerControl "delete $serviceName"
    }
    Retire-ServerChannel
    if ($tasksChanged) { Restore-LegacyTasks $tasks }
    $record.Phase = 'RolledBack'
    Write-ServerJson $journalFile $record
    throw
}
