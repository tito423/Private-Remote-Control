<#
Waits until this computer is ready on Tailscale, and opens the page or app for whatever is still missing:
install, sign in, then MagicDNS and HTTPS certificates. Returns the Tailscale status.
#>
[CmdletBinding()]
param(
    [string]$Tailscale = (Join-Path $env:ProgramFiles 'Tailscale\tailscale.exe'),
    [ValidateRange(1,1440)][int]$WaitMinutes = 20
)
$ErrorActionPreference = 'Stop'
$pollSeconds = 3
$steps = @{
    Install = @{
        Open = 'https://tailscale.com/download/windows'
        Text = 'ثبّت Tailscale من الصفحة التي فُتحت، ثم سجّل الدخول.', 'Install Tailscale from the page that just opened, then sign in.'
    }
    SignIn = @{
        Open = Join-Path (Split-Path $Tailscale -Parent) 'tailscale-ipn.exe'
        Text = 'سجّل الدخول إلى Tailscale من أيقونته بجوار الساعة.', 'Sign in to Tailscale from its icon near the clock.'
    }
    Https = @{
        Open = 'https://login.tailscale.com/admin/dns'
        Text = 'فعّل MagicDNS وHTTPS Certificates في الصفحة التي فُتحت.', 'Turn on MagicDNS and HTTPS Certificates on the page that just opened.'
    }
}

function Read-TailscaleStatus {
    # Right after installation the service may still be starting. Its error text is not a reason to stop.
    $ErrorActionPreference = 'Continue'
    $json = & $Tailscale status --json 2>$null
    if ($LASTEXITCODE -eq 0 -and $json) { $json | ConvertFrom-Json }
}

function Get-MissingStep($status) {
    if (!$status -or $status.BackendState -ne 'Running' -or !$status.Self.DNSName) { return 'SignIn' }
    if ($status.CertDomains -notcontains $status.Self.DNSName.TrimEnd('.')) { return 'Https' }
}

$deadline = (Get-Date).AddMinutes($WaitMinutes)
$shown = $null
while ($true) {
    $status = $null
    $missing = 'Install'
    if (Test-Path -LiteralPath $Tailscale -PathType Leaf) {
        $status = Read-TailscaleStatus
        $missing = Get-MissingStep $status
    }
    if (!$missing) { return $status }
    $step = $steps[$missing]
    if ((Get-Date) -ge $deadline) { throw ($step.Text[1] + ' Then run Setup again.') }
    if ($missing -ne $shown) {
        $shown = $missing
        try { Start-Process $step.Open } catch { Write-Host $step.Open }
        $step.Text | ForEach-Object { Write-Host $_ }
        Write-Host 'سيكمل التثبيت وحده بعدها. / Setup continues by itself afterwards.'
    }
    Start-Sleep -Seconds $pollSeconds
}
