$serviceName = 'PrivateRemoteControlSessionHost'
$systemSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-18')
$adminSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
$usersSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-32-545')
$user = [Security.Principal.WindowsIdentity]::GetCurrent()
$principal = [Security.Principal.WindowsPrincipal]::new($user)
if (!$principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Run the lock screen service command as an administrator.'
}
$owner = [Security.Principal.SecurityIdentifier]::new($OwnerSid)
if (!$owner.IsAccountSid()) { throw 'The launching user must have a Windows account SID.' }

$programRoot = Join-Path ([Environment]::GetFolderPath('ProgramFiles')) 'PrivateRemoteControl'
$installDirectory = Join-Path $programRoot 'SessionHost'
$installedExe = Join-Path $installDirectory 'PrivateRemoteControlDesktop.exe'
$secretDirectory = Join-Path ([Environment]::GetFolderPath('CommonApplicationData')) 'PrivateRemoteControl'
$secretFile = Join-Path $secretDirectory 'session-host.secret'
$serviceKey = "HKLM:\SYSTEM\CurrentControlSet\Services\$serviceName"
$expectedImagePath = '"{0}" service {1}' -f $installedExe, $owner.Value

function New-SessionDirectorySecurity([Security.Principal.SecurityIdentifier]$Reader) {
    $acl = [Security.AccessControl.DirectorySecurity]::new()
    $acl.SetOwner($adminSid)
    $acl.SetAccessRuleProtection($true, $false)
    foreach ($sid in @($systemSid, $adminSid, $Reader)) {
        $rights = if ($sid -eq $Reader) { 'ReadAndExecute' } else { 'FullControl' }
        $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new(
            $sid, $rights, 'ContainerInherit,ObjectInherit', 'None', 'Allow'))
    }
    return $acl
}

$secureProgram = New-SessionDirectorySecurity $usersSid
$secureData = New-SessionDirectorySecurity $owner

# Readable name in services.msc and Task Manager instead of the bare service key.
function Set-SessionServiceLabel {
    Invoke-SessionServiceControl ('config {0} DisplayName= "Private Remote Control - Session Host"' -f $serviceName)
    Invoke-SessionServiceControl ('description {0} "Private Remote Control: lock-screen and desktop session host for remote control from your paired devices."' -f $serviceName)
}

function Invoke-SessionServiceControl([string]$Arguments) {
    $options = @{
        FilePath = Join-Path $env:SystemRoot 'System32\sc.exe'
        ArgumentList = $Arguments
        NoNewWindow = $true
        Wait = $true
        PassThru = $true
    }
    $process = Start-Process @options
    if ($process.ExitCode -ne 0) { throw "Service control failed (exit $($process.ExitCode))." }
}

function Assert-SessionDirectory([string]$Path, [Security.AccessControl.DirectorySecurity]$Expected) {
    $item = Get-Item -LiteralPath $Path -Force
    if (!$item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
        throw "Unexpected directory at $Path"
    }
    $acl = $item.GetAccessControl()
    $actualOwner = $acl.GetOwner([Security.Principal.SecurityIdentifier])
    $access = [Security.AccessControl.AccessControlSections]::Access
    if (($actualOwner -ne $adminSid -and $actualOwner -ne $systemSid) -or
        $acl.GetSecurityDescriptorSddlForm($access) -ne $Expected.GetSecurityDescriptorSddlForm($access)) {
        throw "Unexpected permissions at $Path"
    }
}

function Initialize-SessionDirectory([string]$Path, [Security.AccessControl.DirectorySecurity]$Expected) {
    if (!(Test-Path -LiteralPath $Path)) {
        [IO.Directory]::CreateDirectory($Path, $Expected) | Out-Null
    }
    Assert-SessionDirectory $Path $Expected
}

function Assert-InstalledService {
    $config = Get-ItemProperty -LiteralPath $serviceKey
    if ($config.ImagePath -ne $expectedImagePath -or $config.ObjectName -ne 'LocalSystem') {
        throw 'The installed service belongs to a different owner or path.'
    }
}
