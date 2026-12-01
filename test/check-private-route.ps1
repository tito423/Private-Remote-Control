$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$config = Get-Content -Raw -LiteralPath (Join-Path $project 'config.local.json') | ConvertFrom-Json
$expectedTarget = "http://127.0.0.1:$($config.port)"
$route = "$($config.tailscale.host):10000"
$base = "https://$route"
$state = tailscale status --json | ConvertFrom-Json
$serve = tailscale serve status --json | ConvertFrom-Json
$web = $serve.Web.PSObject.Properties[$route].Value
$public = if ($serve.AllowFunnel) { $serve.AllowFunnel.PSObject.Properties[$route].Value }
if ($state.BackendState -ne 'Running' -or !$state.Self.Online -or $state.CertDomains -notcontains $config.tailscale.host -or
    !$web -or $web.Handlers.PSObject.Properties['/'].Value.Proxy -ne $expectedTarget -or $public -eq $true) {
    throw 'Tailscale is not private or online'
}
$bind = @(Get-NetTCPConnection -LocalPort $config.port -State Listen)
if ($bind.Count -ne 1 -or $bind[0].LocalAddress -ne '127.0.0.1') { throw 'Server is not loopback-only' }

$headers = @{ 'X-Private-Remote-Control'='1' }
$info = Invoke-RestMethod -Uri "$base/api/info" -Headers $headers -TimeoutSec 15
$plain = Invoke-WebRequest -Uri "$expectedTarget/api/info" -Headers $headers -SkipHttpErrorCheck -TimeoutSec 10
$wrong = Invoke-WebRequest -Uri "$expectedTarget/api/info" -Headers @{
    'X-Private-Remote-Control'='1'; Host=$route; 'Tailscale-User-Login'='invalid-owner@example.invalid'
} -SkipHttpErrorCheck -TimeoutSec 10
if (!$info.remote -or $plain.StatusCode -ne 403 -or $wrong.StatusCode -ne 403) { throw 'Unexpected authentication result' }

$disks = @($info.roots | Where-Object volume)
foreach ($disk in $disks) {
    $result = Invoke-RestMethod -Uri "$base/api/list?root=$($disk.id)" -Headers $headers -TimeoutSec 15
    [pscustomobject]@{ Disk=$disk.id; ReadOnly=(!$disk.writable); VisibleEntries=$result.Count }
}
if ($disks.Count -eq 0) { throw 'No volumes were found' }
$refused = Invoke-WebRequest -Uri "$base/api/mkdir" -Method Post -Headers @{
    'X-Private-Remote-Control'='1'; Origin=$base
} -ContentType 'application/json' -Body (@{ root=$disks[0].id; path=''; name='PrivateServer_QA_Deny_Write' } | ConvertTo-Json -Compress) -SkipHttpErrorCheck -TimeoutSec 10
if ($refused.StatusCode -ne 403) { throw 'Unexpected write result on volume' }

$download = Join-Path $project 'runtime/served-Private-Remote-Control.apk'
$releaseName = Get-Content -Raw -LiteralPath (Join-Path $project 'dist/release-name.txt')
if ($releaseName -cnotmatch '^Private Remote Control [0-9]+\.[0-9]+\.[0-9]+\.apk$') { throw 'Invalid APK release name' }
$served = Invoke-WebRequest -Uri "$base/install" -OutFile $download -PassThru -TimeoutSec 15
$apk = Join-Path $project "dist/$releaseName"
$disposition = $served.Headers['Content-Disposition'] -join ''
if ($served.StatusCode -ne 200 -or (Get-FileHash -LiteralPath $apk).Hash -ne (Get-FileHash $download).Hash -or
    !$disposition.Contains('filename="' + $releaseName + '"') -or
    !$disposition.Contains("filename*=UTF-8''" + [uri]::EscapeDataString($releaseName))) { throw 'APK serving check failed' }

$sample = "$base/api/file?root=disk-c&path=Windows%2FWeb%2FWallpaper%2FWindows%2Fimg0.jpg"
$range = Invoke-WebRequest -Uri $sample -Headers @{ Range='bytes=0-4095' } -TimeoutSec 15
if ($range.StatusCode -ne 206 -or $range.RawContentLength -ne 4096) { throw 'Could not stream a sample from C:' }
[pscustomobject]@{ Certificate='Verified'; LoopbackOnly=$true; Funnel=$false; Unauthenticated=403; DiskMutation=403; SampleRange=206; ApkMatches=$true; ApkFilename=$releaseName; DriveLinked=$info.driveConnected }
