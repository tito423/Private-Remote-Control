[CmdletBinding()]
param(
    [string]$Node = 'node.exe',
    [ValidateRange(1,65535)][int]$LocalPort = 4872,
    [ValidateRange(1,65535)][int]$HttpsPort = 10000,
    [string]$Tailscale = (Join-Path $env:ProgramFiles 'Tailscale\tailscale.exe'),
    [switch]$DeferPairing
)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$configPath = Join-Path $project 'config.local.json'
$runtime = Join-Path $project 'runtime'
$nodePath = (Get-Command $Node -CommandType Application -ErrorAction Stop).Source
if (!(Test-Path -LiteralPath $Tailscale -PathType Leaf)) { throw 'Install Tailscale and sign in first.' }

$statusJson = & $Tailscale status --json
if ($LASTEXITCODE -ne 0) { throw 'Could not read the Tailscale connection status.' }
$status = $statusJson | ConvertFrom-Json
if ($status.BackendState -ne 'Running' -or !$status.Self.DNSName) { throw 'Sign in to Tailscale first.' }
$hostName = $status.Self.DNSName.TrimEnd('.')
$login = ($status.User.PSObject.Properties | Where-Object Name -EQ ([string]$status.Self.UserID)).Value.LoginName
if (!$login -or $status.CertDomains -notcontains $hostName) {
    throw 'Enable MagicDNS and HTTPS certificates in your tailnet first.'
}

function Set-PrivateAcl([string]$path, [bool]$directory) {
    $user = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    $grant = if ($directory) { '(OI)(CI)(F)' } else { '(F)' }
    & icacls.exe $path '/inheritance:r' '/grant:r' ('*S-1-5-18:' + $grant) ('*' + $user + ':' + $grant) | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not protect the local configuration or runtime directory.' }
}

New-Item -ItemType Directory -Force -Path $runtime | Out-Null
Set-PrivateAcl $runtime $true
if (!(Test-Path -LiteralPath $configPath)) {
    $template = Get-Content -Raw -LiteralPath (Join-Path $project 'config.example.json') | ConvertFrom-Json
    $template.port = $LocalPort
    $template.tailscale.host = $hostName
    $template.tailscale.login = $login
    $template.tailscale.port = $HttpsPort
    $staging = Join-Path $runtime ('config-' + [Guid]::NewGuid().ToString('N') + '.json')
    [IO.File]::WriteAllText($staging, ($template | ConvertTo-Json -Depth 8), [Text.UTF8Encoding]::new($false))
    Set-PrivateAcl $staging $false
    [IO.File]::Move($staging, $configPath)
}
Set-PrivateAcl $configPath $false
$config = Get-Content -Raw -Encoding UTF8 -LiteralPath $configPath | ConvertFrom-Json
if ($config.tailscale.host -ne $hostName -or $config.tailscale.login -ne $login) {
    throw 'The local configuration belongs to a different Tailscale node or account.'
}
$https = [int]$config.tailscale.port
$route = $hostName + ':' + $https
$target = 'http://127.0.0.1:' + [int]$config.port
$serveJson = & $Tailscale serve status --json
if ($LASTEXITCODE -ne 0) { throw 'Could not read the Tailscale Serve configuration.' }
$serve = $serveJson | ConvertFrom-Json
$handlers = if ($serve.Web) { $serve.Web.PSObject.Properties[$route].Value.Handlers }
$funnel = if ($serve.AllowFunnel) { $serve.AllowFunnel.PSObject.Properties[$route].Value }
if ($funnel) { throw 'Disable Funnel for this HTTPS port first.' }
if (!$handlers -or ([string]$handlers.PSObject.Properties['/'].Value.Proxy).TrimEnd('/') -ne $target) {
    if ($handlers) { throw 'This Tailscale HTTPS port is already serving another application.' }
    throw "In an Administrator terminal, enable the private route with: tailscale serve --bg --https=$https $target"
}

$initialize = Join-Path $PSScriptRoot 'initialize.mjs'
if ($DeferPairing) {
    & $nodePath $initialize $configPath
    if ($LASTEXITCODE -ne 0) { throw 'Could not initialize the server identity.' }
} else {
    Add-Type -AssemblyName System.Windows.Forms
    $pairJson = & $nodePath $initialize $configPath --pair
    if ($LASTEXITCODE -ne 0) { throw 'Could not initialize the server identity and pairing code.' }
    $pair = $pairJson | ConvertFrom-Json
    $grouped = $pair.code.Substring(0,5) + '  ' + $pair.code.Substring(5)
    $text = @(
        "عنوان السيرفر / Server address: https://$route"
        "البصمة / Server fingerprint: $($pair.fingerprint)"
        "رمز الاقتران صالح لخمس دقايق / Pairing code expires in five minutes:"
        $grouped
    ) -join [Environment]::NewLine
    [Windows.Forms.MessageBox]::Show($text, 'Private Remote Control') | Out-Null
}
