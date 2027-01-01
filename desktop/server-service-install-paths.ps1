$serviceName = 'PrivateRemoteControlServer'
$taskNames = @('Private Remote Control - Before sign-in', 'Private Remote Control - Windows companion')
$programBase = Join-Path ([Environment]::GetFolderPath('ProgramFiles')) 'PrivateRemoteControl'
$dataBase = Join-Path ([Environment]::GetFolderPath('CommonApplicationData')) 'PrivateRemoteControl'
$programRoot = Join-Path $programBase 'ServerHost'
$dataRoot = Join-Path $dataBase 'ServerHost'
$serviceKey = "HKLM:\SYSTEM\CurrentControlSet\Services\$serviceName"
$stateRoot = Join-Path $dataRoot 'runtime\desktop\auth'
$channelFile = Join-Path $dataRoot 'channel\admin-channel.json'
$journalFile = Join-Path $dataRoot 'migration.json'
$systemSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-18')
$adminsSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
$identity = [Security.Principal.WindowsIdentity]::GetCurrent()
$principal = [Security.Principal.WindowsPrincipal]::new($identity)
if (!$principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Run the server service command as an administrator.'
}
$owner = [Security.Principal.SecurityIdentifier]::new($OwnerSid)
if (!$owner.IsAccountSid()) { throw 'Use the existing Windows owner account SID.' }
$installedExe = Join-Path $programRoot 'PrivateRemoteControlServer.exe'
$nodeSha256 = '86fc4785327db5f5c7558dc6156c543b433c313e813a222e088086222ab4afa6'
$stateFiles = @('devices.json', 'server-identity.json', 'session-history.json')

function Assert-ServerCaller([switch]$Update) {
    if ($identity.User.Equals($owner)) { return }
    if ($Update -and $identity.User.Equals($systemSid)) { return }
    throw 'Elevate the existing Windows owner account to migrate its files.'
}

function Assert-ServerPath([string]$Path) {
    if ($Path -notmatch '^[a-z]:\\' -or $Path.Substring(2).IndexOfAny([char[]]'/:"') -ge 0 -or
        $Path -ne [IO.Path]::GetFullPath($Path) -or $Path -match '(?:[. ]\\|[. ]$)') {
        throw 'Use a canonical local path.'
    }
    for ($part = $Path; $part; $part = Split-Path -Parent $part) {
        $item = Get-Item -LiteralPath $part -Force -ErrorAction SilentlyContinue
        if ($item -and ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
            throw 'A server service path is a reparse point.'
        }
    }
}

function Assert-ServerAccess([string]$Path, [switch]$Legacy) {
    Assert-ServerPath $Path
    $acl = Get-Acl -LiteralPath $Path
    $allowed = @($systemSid.Value, $adminsSid.Value)
    if ($Legacy) { $allowed += $owner.Value }
    if ($acl.GetOwner([Security.Principal.SecurityIdentifier]).Value -notin $allowed) {
        throw 'Unexpected owner on a server service path.'
    }
    foreach ($rule in $acl.GetAccessRules($true, $true, [Security.Principal.SecurityIdentifier])) {
        if ($rule.AccessControlType -eq 'Allow' -and ([int]$rule.FileSystemRights -band 0x500D0156) -and
            $rule.IdentityReference.Value -notin $allowed) {
            throw 'A server service path is writable by an unexpected account.'
        }
    }
}

function Initialize-ServerDirectory([string]$Path, [switch]$OwnerRead) {
    Assert-ServerPath $Path
    if (!(Test-Path -LiteralPath $Path)) {
        $acl = [Security.AccessControl.DirectorySecurity]::new()
        $acl.SetOwner($adminsSid)
        $acl.SetAccessRuleProtection($true, $false)
        foreach ($sid in @($systemSid, $adminsSid)) {
            $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new(
                $sid, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow'))
        }
        if ($OwnerRead) {
            $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new(
                $owner, 'ReadAndExecute', 'ContainerInherit,ObjectInherit', 'None', 'Allow'))
        }
        [IO.Directory]::CreateDirectory($Path, $acl) | Out-Null
    }
    Assert-ServerAccess $Path
}

function Invoke-ServerControl([string]$Arguments) {
    $control = Start-Process -FilePath (Join-Path $env:SystemRoot 'System32\sc.exe') `
        -ArgumentList $Arguments -NoNewWindow -Wait -PassThru
    if ($control.ExitCode -ne 0) { throw "Service control failed (exit $($control.ExitCode))." }
}

function Get-ServerImage([string]$Config) {
    '"{0}" "{1}" "{2}"' -f $installedExe, $Config, $owner.Value
}

function Assert-RegisteredServer([string]$Config) {
    $registered = Get-ItemProperty -LiteralPath $serviceKey
    if ($registered.ImagePath -cne (Get-ServerImage $Config) -or $registered.ObjectName -ne 'LocalSystem') {
        throw 'The registered service has a different owner, identity or configuration.'
    }
}

function Get-LegacyTask([string]$Name) {
    Get-ScheduledTask -TaskPath '\' -TaskName $Name -ErrorAction SilentlyContinue
}

function Restore-LegacyTasks($Tasks) {
    foreach ($entry in $Tasks) {
        $task = Get-LegacyTask $entry.Name
        if (!$task) { continue }
        if ($entry.Enabled) { Enable-ScheduledTask -InputObject $task | Out-Null }
    }
    # Prefer the running task, then the boot task (works without an interactive token).
    $start = $Tasks | Where-Object { $_.Enabled -and $_.Running } | Select-Object -First 1
    if (!$start) { $start = $Tasks | Where-Object Enabled | Select-Object -First 1 }
    if ($start -and (Get-LegacyTask $start.Name)) {
        Start-ScheduledTask -TaskPath '\' -TaskName $start.Name
    }
}

function Wait-ServerStopped {
    $service = Get-Service -Name $serviceName
    try {
        if ($service.Status -ne 'Stopped') {
            Stop-Service -InputObject $service
            $service.WaitForStatus('Stopped', [TimeSpan]::FromSeconds(20))
        }
    } finally { $service.Dispose() }
}

# A new file is owned by the caller's token default owner. Under some elevation setups that is the
# user account rather than Administrators, which Assert-ServerAccess rejects; set it explicitly.
# A fresh FileSecurity with only the owner changed writes the owner section alone, keeping inherited access.
function Set-ServerFileOwner([string]$Path) {
    $security = [Security.AccessControl.FileSecurity]::new()
    $security.SetOwner($adminsSid)
    [IO.File]::SetAccessControl($Path, $security)
}

function Copy-VerifiedServerFile([string]$Source, [string]$Destination, [string]$Expected) {
    Assert-ServerPath $Source
    Assert-ServerPath $Destination
    if ((Get-FileHash -LiteralPath $Source -Algorithm SHA256).Hash -ne $Expected) {
        throw 'A source package file failed SHA-256 verification.'
    }
    if (!(Test-Path -LiteralPath $Destination)) {
        $stage = "$Destination.$([Guid]::NewGuid().ToString('N')).stage"
        try {
            [IO.File]::Copy($Source, $stage, $false)
            Set-ServerFileOwner $stage
            if ((Get-FileHash -LiteralPath $stage -Algorithm SHA256).Hash -ne $Expected) {
                throw 'A staged package file failed SHA-256 verification.'
            }
            [IO.File]::Move($stage, $Destination)
        } finally { [IO.File]::Delete($stage) }
    }
    Assert-ServerAccess $Destination
    if ((Get-FileHash -LiteralPath $Destination -Algorithm SHA256).Hash -ne $Expected) {
        throw 'An installed package file differs from the verified package.'
    }
}

function Write-ServerJson([string]$Path, $Value) {
    $text = ConvertTo-Json -InputObject $Value -Depth 32
    Write-ServerBytes $Path ([Text.UTF8Encoding]::new($false).GetBytes($text))
}

function Write-ServerBytes([string]$Path, [byte[]]$Bytes) {
    Assert-ServerPath $Path
    $stage = "$Path.$([Guid]::NewGuid().ToString('N')).stage"
    try {
        [IO.File]::WriteAllBytes($stage, $Bytes)
        if (Test-Path -LiteralPath $Path) { [IO.File]::Replace($stage, $Path, [NullString]::Value) }
        else { [IO.File]::Move($stage, $Path) }
    } finally { [IO.File]::Delete($stage) }
}

function Read-ServerJournal {
    Assert-ServerAccess $journalFile
    $journal = Get-Content -LiteralPath $journalFile -Encoding UTF8 -Raw | ConvertFrom-Json
    if ($journal.Owner -ne $owner.Value -or $journal.Config -notin @(
        (Join-Path $dataBase 'config.local.json'), (Join-Path $programRoot 'app\config.local.json'))) {
        throw 'Migration record does not match this service owner or installation.'
    }
    return $journal
}

function Read-ServerUpdateRecord {
    Assert-ServerCaller -Update
    $record = Read-ServerJournal
    if ($record.Phase -ne 'Active') { throw 'A migration was interrupted. Run server-service rollback before updating.' }
    Assert-RegisteredServer $record.Config
    return $record
}

function Restore-LegacyServerState([string]$Legacy) {
    # Preserve device revocations across rollback, including a partially completed migration.
    Assert-ServerAccess $Legacy -Legacy
    foreach ($file in $stateFiles) {
        $source = Join-Path $stateRoot $file
        $target = Join-Path $Legacy $file
        if (!(Test-Path -LiteralPath $source)) {
            if ($file -eq 'session-history.json') { continue }
            throw 'The current pairing state is missing. Legacy tasks remain disabled.'
        }
        Assert-ServerAccess $source
        if (Test-Path -LiteralPath $target) { Assert-ServerAccess $target -Legacy }
        Write-ServerBytes $target ([IO.File]::ReadAllBytes($source))
    }
    $legacyPair = Join-Path $Legacy 'pair.json'
    if (Test-Path -LiteralPath $legacyPair) {
        Assert-ServerAccess $legacyPair -Legacy
        Write-ServerJson $legacyPair @{}
    }
}

function Retire-ServerChannel {
    if (Test-Path -LiteralPath $channelFile) {
        Assert-ServerAccess $channelFile
        [IO.File]::Delete($channelFile)
    }
}

function Read-ServerManifest([string]$AppSource) {
    $manifestPath = Join-Path $AppSource 'server-service.sha256'
    Assert-ServerPath $manifestPath
    $manifest = @{}
    foreach ($line in Get-Content -LiteralPath $manifestPath) {
        if ($line -notmatch '^([0-9a-fA-F]{64})  ([a-zA-Z0-9._/\-]+)$' -or $manifest.ContainsKey($Matches[2])) {
            throw 'Invalid or duplicate entry in the server package manifest.'
        }
        $manifest[$Matches[2]] = $Matches[1]
    }
    return $manifest
}

# The files the service runs, each paired with the SHA-256 the package manifest promises for it.
function Get-ServerPackageFiles([string]$AppSource) {
    $manifest = Read-ServerManifest $AppSource
    $installedApp = Join-Path $programRoot 'app'
    $modules = @('admin', 'audit', 'auth', 'config', 'disks', 'drive', 'files', 'long-poll', 'media',
        'phone-relay', 'server', 'tailnet-lock' | ForEach-Object { "$_.mjs" })
    $desktopModules = @('boot-server', 'desktop', 'health-alerts', 'resume', 'session-host', 'task-routes', 'tasks', 'theme', 'uac-alerts' |
        ForEach-Object { "desktop/$_.mjs" })
    $destinations = [ordered]@{}
    foreach ($file in ($modules + $desktopModules)) { $destinations[$file] = Join-Path $installedApp $file.Replace('/', '\') }
    $destinations['runtime/desktop/PrivateRemoteControlServer.exe'] = $installedExe
    $destinations['runtime/desktop/PrivateRemoteControlDesktop.exe'] = Join-Path $installedApp 'PrivateRemoteControlDesktop.exe'
    foreach ($file in $destinations.Keys) {
        if (!$manifest.ContainsKey($file)) { throw "The package manifest does not list $file." }
        [PSCustomObject]@{
            PackagePath = $file
            Source = Join-Path $AppSource $file.Replace('/', '\')
            Destination = $destinations[$file]
            Expected = $manifest[$file]
        }
    }
}

function Get-ServerNodeFile([string]$Node) {
    $nodePath = [IO.Path]::GetFullPath($Node)
    Assert-ServerPath $nodePath
    $signature = Get-AuthenticodeSignature -LiteralPath $nodePath
    if ($signature.Status -ne 'Valid' -or $signature.SignerCertificate.GetNameInfo('SimpleName', $false) -ne 'OpenJS Foundation') {
        throw 'Node did not pass publisher verification.'
    }
    [PSCustomObject]@{ Source = $nodePath; Destination = Join-Path $programRoot 'node.exe'; Expected = $nodeSha256 }
}

function Assert-ServerPackageSources($Files) {
    foreach ($file in $Files) {
        Assert-ServerPath $file.Source
        if ((Get-FileHash -LiteralPath $file.Source -Algorithm SHA256).Hash -ne $file.Expected) {
            throw 'A source package file failed SHA-256 verification.'
        }
    }
}

function Get-ChangedServerFiles($Files) {
    foreach ($file in $Files) {
        Assert-ServerAccess (Split-Path -Parent $file.Destination)
        Assert-ServerPath $file.Destination
        if (!(Test-Path -LiteralPath $file.Destination)) {
            $file
            continue
        }
        Assert-ServerAccess $file.Destination
        if ((Get-FileHash -LiteralPath $file.Destination -Algorithm SHA256).Hash -ne $file.Expected) { $file }
    }
}

function Move-ServerFileAside([string]$Path) {
    Assert-ServerPath $Path
    if (!(Test-Path -LiteralPath $Path)) { return $null }
    Assert-ServerAccess $Path
    $backup = "$Path.$([Guid]::NewGuid().ToString('N')).previous"
    [IO.File]::Move($Path, $backup)
    return $backup
}

# Replaces installed files with verified copies, then runs $Activate (start the service).
# Stop a failed activation before restoring files. Restart the previous version only after the restore succeeds.
function Invoke-ServerFileSwap($Files, [scriptblock]$Activate, [scriptblock]$BeforeRestore, [scriptblock]$AfterRestore = {}) {
    $moved = [Collections.Generic.List[object]]::new()
    $activationAttempted = $false
    try {
        foreach ($file in $Files) {
            $moved.Add([PSCustomObject]@{ Path = $file.Destination; Backup = (Move-ServerFileAside $file.Destination) })
            Copy-VerifiedServerFile $file.Source $file.Destination $file.Expected
        }
        $activationAttempted = $true
        & $Activate
    } catch {
        $failure = $_
        try {
            if ($activationAttempted) { & $BeforeRestore }
            foreach ($entry in $moved) {
                if ($entry.Backup -and (Test-Path -LiteralPath $entry.Path)) {
                    [IO.File]::Replace($entry.Backup, $entry.Path, [NullString]::Value)
                } elseif ($entry.Backup) {
                    [IO.File]::Move($entry.Backup, $entry.Path)
                } elseif (Test-Path -LiteralPath $entry.Path) {
                    [IO.File]::Delete($entry.Path)
                }
            }
            & $AfterRestore
        } catch {
            throw "Server update failed ($($failure.Exception.Message)); rollback failed ($($_.Exception.Message))."
        }
        throw $failure
    }
    foreach ($entry in $moved) {
        if ($entry.Backup) {
            try { [IO.File]::Delete($entry.Backup) }
            catch { Write-Warning "Could not remove a previous server file: $($_.Exception.Message)" }
        }
    }
}

function Test-LocalPortOpen([int]$Port) {
    $client = [Net.Sockets.TcpClient]::new()
    try {
        return $client.ConnectAsync('127.0.0.1', $Port).Wait(500) -and $client.Connected
    } catch { return $false } finally { $client.Dispose() }
}

# Ready means a fresh admin channel from a live process and the local port answering.
function Start-ServerAndWait([int]$Port) {
    $startedAfter = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    Start-Service -Name $serviceName
    $deadline = [DateTime]::UtcNow.AddSeconds(90)
    do {
        if (Test-Path -LiteralPath $channelFile -PathType Leaf) {
            Assert-ServerAccess $channelFile
            $channel = Get-Content -LiteralPath $channelFile -Raw -Encoding UTF8 | ConvertFrom-Json
            if ($channel.startedAt -ge $startedAfter -and $channel.port -eq $Port -and
                (Get-Process -Id $channel.pid -ErrorAction SilentlyContinue) -and (Test-LocalPortOpen $Port)) { return }
        }
        Start-Sleep -Milliseconds 250
    } while ([DateTime]::UtcNow -lt $deadline)
    throw 'The new server did not publish a fresh admin channel and answer on its port.'
}
