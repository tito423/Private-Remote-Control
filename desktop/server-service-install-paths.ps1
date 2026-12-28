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
if (!$identity.User.Equals($owner)) { throw 'Elevate the existing Windows owner account to migrate its files.' }
$installedExe = Join-Path $programRoot 'PrivateRemoteControlServer.exe'
$nodeSha256 = '86fc4785327db5f5c7558dc6156c543b433c313e813a222e088086222ab4afa6'
$stateFiles = @('devices.json', 'server-identity.json', 'session-history.json')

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
