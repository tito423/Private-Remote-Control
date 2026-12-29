# Decisions Setup.ps1 makes before it changes anything. Kept free of side effects so they can be tested.
$ServerServiceKey = 'HKLM:\SYSTEM\CurrentControlSet\Services\PrivateRemoteControlServer'
$SetupSystemSid = 'S-1-5-18'
# The same pattern the service scripts enforce on -OwnerSid: a local or domain user, never SYSTEM or a built-in group.
$OwnerSidPattern = '^S-1-5-21(?:-\d{1,10}){4}$'
# RID 500 is the built-in Administrator, even when it has been renamed.
$BuiltInAdministratorSuffix = '-500'

function Get-SetupMode([switch]$Legacy, [bool]$ServiceInstalled) {
    if ($Legacy) {
        if ($ServiceInstalled) { throw 'Roll back the LocalSystem server with uninstall-server-service.ps1 before using -Legacy Setup.' }
        return 'Legacy'
    }
    if ($ServiceInstalled) { return 'Update' }
    return 'Install'
}

function Get-RegisteredSetupOwnerSid {
    $registered = Get-ItemProperty -LiteralPath $ServerServiceKey
    # Get-ServerImage registers three quoted arguments: executable, configuration, and owner SID.
    if ($registered.ObjectName -ne 'LocalSystem' -or $registered.ImagePath -cnotmatch '^"[^"]+" "[^"]+" "([^"]+)"$') {
        throw 'The registered server service does not have a valid LocalSystem registration.'
    }
    return $Matches[1]
}

function Resolve-SetupOwnerSid([string]$Sid, [string[]]$DesktopSids, [string]$Mode) {
    $systemUpdate = $Mode -eq 'Update' -and $Sid -eq $SetupSystemSid
    if ($systemUpdate) { $Sid = Get-RegisteredSetupOwnerSid }
    if ($Sid -notmatch $OwnerSidPattern -or $Sid.EndsWith($BuiltInAdministratorSuffix)) {
        throw 'Run Setup from the Windows account that owns this computer, not from SYSTEM or a service account.'
    }
    if (!$systemUpdate -and ($DesktopSids.Count -ne 1 -or $DesktopSids[0] -ne $Sid)) {
        throw 'Run Setup from your signed-in Windows desktop and approve elevation with that same account.'
    }
    return $Sid
}

function Get-SetupCallerSid { [Security.Principal.WindowsIdentity]::GetCurrent().User.Value }

function Get-SetupOwnerSid([string]$Mode, [string]$Sid) {
    if ($Sid -eq $SetupSystemSid) { return (Resolve-SetupOwnerSid -Sid $Sid -Mode $Mode) }
    $session = (Get-Process -Id $PID).SessionId
    if ($session -eq 0) { throw 'Run Setup from your signed-in Windows desktop.' }
    # Restrict the lookup to this session so a concurrent console or RDP user cannot become the owner.
    $desktopSids = @(Get-CimInstance -ClassName Win32_Process -Filter "Name = 'explorer.exe' AND SessionId = $session" |
        ForEach-Object {
            $result = Invoke-CimMethod -InputObject $_ -MethodName GetOwnerSid
            if ($result.ReturnValue -eq 0) { $result.Sid }
        } | Sort-Object -Unique)
    Resolve-SetupOwnerSid -Sid $Sid -DesktopSids $desktopSids -Mode $Mode
}

function Get-ServiceSetupArguments([string]$OwnerSid, [string]$Node, [string]$ConfigPath) {
    $values = @{ Action = 'InstallServices'; OwnerSid = $OwnerSid; Node = $Node }
    if ($ConfigPath) {
        $config = Get-Content -Raw -Encoding UTF8 -LiteralPath $ConfigPath | ConvertFrom-Json
        $state = if ($config.desktop.state) { $config.desktop.state } else { 'runtime\desktop\auth' }
        if (![IO.Path]::IsPathRooted($state)) { $state = Join-Path (Split-Path -Parent $ConfigPath) $state }
        $values.ConfigSource = $ConfigPath
        $values.LegacyState = [IO.Path]::GetFullPath($state)
    }
    return $values
}

function Get-PowerShellPath { Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe' }

function Get-ElevatedArguments([string]$Script, [hashtable]$Values) {
    $arguments = '-NoProfile -ExecutionPolicy Bypass -File "{0}"' -f $Script
    foreach ($name in $Values.Keys) { $arguments += ' -{0} "{1}"' -f $name, $Values[$name] }
    return $arguments
}

function Invoke-ElevatedScript([string]$Script, [hashtable]$Values) {
    $options = @{ FilePath = Get-PowerShellPath; ArgumentList = Get-ElevatedArguments $Script $Values }
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent()
    $principal = [Security.Principal.WindowsPrincipal]::new($identity)
    if ($principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) { $options.NoNewWindow = $true }
    else { $options.Verb = 'RunAs' }
    $elevated = Start-Process @options -Wait -PassThru
    if ($elevated.ExitCode -ne 0) { throw 'Service setup failed. See app\runtime\installer-service.log.' }
}
