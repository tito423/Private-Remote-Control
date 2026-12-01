$ErrorActionPreference = 'Stop'
$operator = [Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
if (!$operator.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Windows requires an elevated Administrator console for Remote Desktop firewall and service settings.'
}
$project = Split-Path $PSScriptRoot -Parent
$stateFile = Join-Path $project 'config.local.json'
# Works in Windows PowerShell 5.1 (no -AsHashtable / utf8NoBOM), which every Windows has.
$settings = Get-Content -Raw -Encoding UTF8 -LiteralPath $stateFile | ConvertFrom-Json
function Write-Utf8([string]$path, [string]$text) { [IO.File]::WriteAllText($path, $text, [Text.UTF8Encoding]::new($false)) }
if (!$settings.desktop.binary) { throw 'Set up the paired desktop companion first' }
$edition = (Get-ItemProperty 'HKLM:/SOFTWARE/Microsoft/Windows NT/CurrentVersion').EditionID
if ($edition -notmatch 'Professional|Enterprise|Education') { throw 'This Windows edition does not host Remote Desktop' }
$service = Get-Service TermService
$oldStart = $service.StartType
$terminal = 'HKLM:/SYSTEM/CurrentControlSet/Control/Terminal Server'
$listener = "$terminal/WinStations/RDP-Tcp"
$retained = Get-ItemProperty -LiteralPath $listener
$previous = (Get-ItemProperty -LiteralPath $terminal).fDenyTSConnections
$port = 33489
$rules = @('PrivateRemoteControl-WindowsSignIn-Trusted','PrivateRemoteControl-WindowsSignIn-BlockOther')

$state = tailscale status --json | ConvertFrom-Json
if ($LASTEXITCODE -ne 0 -or $state.BackendState -ne 'Running' -or !$state.Self.Online) { throw 'Tailscale is not connected' }
$ip = $state.Self.TailscaleIPs | Where-Object { $_ -match '^100\.' } | Select-Object -First 1
$adapter = (Get-NetIPAddress -IPAddress $ip -AddressFamily IPv4).InterfaceAlias
$phones = @($state.Peer.PSObject.Properties.Value | Where-Object { $_.UserID -eq $state.Self.UserID -and $_.OS -eq 'android' } |
    ForEach-Object TailscaleIPs | Where-Object { $_ -match '^100\.' } | Sort-Object -Unique)
if (!$ip -or !$adapter -or !$phones.Count) { throw 'No eligible private Android peers were found' }
if ($previous -eq 0 -and $retained.PortNumber -ne $port) { throw 'Another Remote Desktop setup is already active' }
if (@(Get-NetFirewallProfile | Where-Object { !$_.Enabled }).Count -ne 0) { throw 'Windows Firewall must be active' }

function Number([string]$address) {
    $bytes = ([Net.IPAddress]::Parse($address)).GetAddressBytes()
    return ([uint64]$bytes[0] * 16777216 + [uint64]$bytes[1] * 65536 + [uint64]$bytes[2] * 256 + [uint64]$bytes[3])
}
function Ip([uint64]$number) {
    return ('{0}.{1}.{2}.{3}' -f (($number -shr 24) -band 255),(($number -shr 16) -band 255),(($number -shr 8) -band 255),($number -band 255))
}
$blocked = @()
[uint64]$cursor = 0
function Cidrs([uint64]$first,[uint64]$last) {
    while ($first -le $last) {
        [uint64]$width = 1
        $prefix = 32
        while ($prefix -gt 1 -and $first % ($width * 2) -eq 0 -and $first + $width * 2 - 1 -le $last) {
            $width *= 2
            $prefix--
        }
        "$(Ip $first)/$prefix"
        $first += $width
    }
}
foreach ($trusted in @($phones | ForEach-Object { Number $_ } | Sort-Object -Unique)) {
    if ($trusted -gt $cursor) { $blocked += @(Cidrs $cursor ($trusted - 1)) }
    $cursor = $trusted + 1
}
if ($cursor -le 4294967295) { $blocked += @(Cidrs $cursor 4294967295) }
$blocked += @('::/1','8000::/1')

$audit = Join-Path $project 'runtime/desktop/windows-sign-in-before.local.json'
if (!(Test-Path -LiteralPath $audit)) {
    Write-Utf8 $audit (@{ deny=$previous; port=$retained.PortNumber; nla=$retained.UserAuthentication; security=$retained.SecurityLayer } | ConvertTo-Json)
}

if (Get-NetFirewallRule -Name $rules[0] -ErrorAction SilentlyContinue) {
    Set-NetFirewallRule -Name $rules[0] -LocalAddress $ip -RemoteAddress $phones -InterfaceAlias $adapter -Enabled True | Out-Null
} else {
    New-NetFirewallRule -Name $rules[0] -DisplayName 'Private Remote Control Windows sign-in for paired tailnet phones' -Direction Inbound -Enabled True -Action Allow -Profile Any -Protocol TCP -LocalPort $port -LocalAddress $ip -RemoteAddress $phones -InterfaceAlias $adapter -ErrorAction Stop | Out-Null
}
if (Get-NetFirewallRule -Name $rules[1] -ErrorAction SilentlyContinue) {
    Set-NetFirewallRule -Name $rules[1] -RemoteAddress $blocked -Enabled True | Out-Null
} else {
    New-NetFirewallRule -Name $rules[1] -DisplayName 'Private Remote Control block unapproved RDP addresses' -Direction Inbound -Enabled True -Action Block -Profile Any -Protocol TCP -LocalPort $port -RemoteAddress $blocked -ErrorAction Stop | Out-Null
}

try {
    Set-ItemProperty -LiteralPath $listener -Name PortNumber -Value $port
    Set-ItemProperty -LiteralPath $listener -Name UserAuthentication -Value 1
    Set-ItemProperty -LiteralPath $listener -Name SecurityLayer -Value 2
    Set-ItemProperty -LiteralPath $terminal -Name fDenyTSConnections -Value 0
    if ($service.Status -eq 'Running') { Restart-Service TermService -Force }
    else { Start-Service TermService }
    $cert = $null
    for ($attempt = 0; $attempt -lt 35 -and !$cert; $attempt++) {
        Start-Sleep -Milliseconds 400
        $cert = Get-ChildItem -Path 'Cert:/LocalMachine/Remote Desktop' -ErrorAction SilentlyContinue |
            Where-Object { $_.HasPrivateKey -and $_.NotAfter -gt (Get-Date) } |
            Sort-Object NotBefore -Descending | Select-Object -First 1
    }
    if (!$cert) { throw 'Windows did not provision a Remote Desktop certificate' }
    if (!(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)) { throw 'RDP is not listening' }
    $sha = [Security.Cryptography.SHA256]::Create()
    try { $pin = [BitConverter]::ToString($sha.ComputeHash($cert.RawData)).Replace('-', '') } finally { $sha.Dispose() }
    if ($pin -notmatch '^[a-fA-F0-9]{64}$') { throw 'Windows certificate pin is unavailable' }
    $active = Get-ItemProperty -LiteralPath $listener
    if ($active.UserAuthentication -ne 1 -or $active.SecurityLayer -ne 2) { throw 'Windows security policy did not persist' }
    $protocol = & (Join-Path $PSScriptRoot 'verify-windows-tls.ps1') -Port $port -Fingerprint $pin
    Set-Service -Name TermService -StartupType Automatic
    $settings.desktop | Add-Member -NotePropertyName windows -NotePropertyValue ([pscustomobject]@{ host=$ip; port=$port; fingerprint=$pin }) -Force
    Write-Utf8 $stateFile ($settings | ConvertTo-Json -Depth 8)
    [pscustomobject]@{ ListenerReady=$true; AuthorizedPhones=$phones.Count; NLA=$true; Tls=$protocol; CertificatePin=$true }
} catch {
    if ($previous -ne 0) {
        Set-ItemProperty -LiteralPath $terminal -Name fDenyTSConnections -Value $previous
        Set-ItemProperty -LiteralPath $listener -Name PortNumber -Value $retained.PortNumber
        Set-ItemProperty -LiteralPath $listener -Name UserAuthentication -Value $retained.UserAuthentication
        Set-ItemProperty -LiteralPath $listener -Name SecurityLayer -Value $retained.SecurityLayer
        Set-Service -Name TermService -StartupType $oldStart -ErrorAction SilentlyContinue
        Disable-NetFirewallRule -Name $rules -ErrorAction SilentlyContinue | Out-Null
        Restart-Service TermService -Force -ErrorAction SilentlyContinue
    }
    throw
}
