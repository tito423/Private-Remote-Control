$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$configFile = Join-Path $project 'config.local.json'
$hostScript = Join-Path $project 'server.mjs'
$program = Join-Path $project 'runtime/desktop/PrivateRemoteControlDesktop.exe'
if (!(Test-Path -LiteralPath $program -PathType Leaf)) { throw 'Build the desktop companion first' }
$saved = Get-Content -LiteralPath $configFile -Raw | ConvertFrom-Json -AsHashtable
if (!(Test-Path -LiteralPath (Join-Path $project 'runtime/config-before-desktop.local.json'))) {
    Copy-Item -LiteralPath $configFile -Destination (Join-Path $project 'runtime/config-before-desktop.local.json')
}
if (!$saved.desktop) { $saved.desktop = @{} }
$saved.desktop.binary = $program
$saved.desktop.state = Join-Path $project 'runtime/desktop/auth'
$saved | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $configFile -Encoding utf8NoBOM
$listeners = @(Get-NetTCPConnection -LocalPort $saved.port -State Listen -ErrorAction SilentlyContinue)
foreach ($listener in $listeners) {
    $process = Get-CimInstance Win32_Process -Filter ('ProcessId=' + $listener.OwningProcess)
    if (!$process -or $process.Name -ne 'node.exe' -or
        $process.CommandLine.IndexOf($hostScript,[StringComparison]::OrdinalIgnoreCase) -lt 0) {
        throw 'Unexpected app on the local port'
    }
    Stop-Process -Id $process.ProcessId
}
$task = 'Private Remote Control - Windows companion'
for ($attempt = 0; $attempt -lt 18; $attempt++) {
    if ((Get-ScheduledTask -TaskName $task).State -ne 'Running') { Start-ScheduledTask -TaskName $task }
    Start-Sleep -Milliseconds 450
    if (Get-NetTCPConnection -LocalPort $saved.port -State Listen -ErrorAction SilentlyContinue) { break }
}
$base = 'https://' + $saved.tailscale.host + ':10000'
$headers = @{ 'X-Private-Remote-Control'='1' }
$info = Invoke-RestMethod -Uri "$base/api/info" -Headers $headers -TimeoutSec 15
$deny = Invoke-WebRequest -Uri "$base/api/desktop/screens" -Headers $headers -SkipHttpErrorCheck -TimeoutSec 15
if (!$info.desktopReady -or !$info.remote -or $deny.StatusCode -ne 403) { throw 'Could not verify private desktop access' }
[pscustomobject]@{ HostReady=$info.desktopReady; PrivateRoute=$info.remote; UnpairedScreens=$deny.StatusCode; RdpSettingsChanged=$false }
