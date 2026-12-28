[CmdletBinding()]
param([string]$WindowsOutput, [string]$CacheRoot = (Join-Path $env:LOCALAPPDATA 'PrivateRemoteControl-build'), [string]$AssetsPath)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$releases = Join-Path $project 'release-out'
if (!$WindowsOutput) { $WindowsOutput = Join-Path $releases 'Windows' }
if (!(Test-Path -LiteralPath (Join-Path $WindowsOutput 'PrivateRemoteControl.exe') -PathType Leaf)) {
    throw 'Publish the Windows app before packaging the installer.'
}

& (Join-Path $PSScriptRoot 'copy-runtime-notices.ps1') -WindowsOutput $WindowsOutput -AssetsPath $AssetsPath

$staging = Join-Path $CacheRoot ('installer-' + [Guid]::NewGuid().ToString('N'))
$app = Join-Path $staging 'app'
New-Item -ItemType Directory -Force -Path $app, (Join-Path $app 'desktop'), (Join-Path $app 'scripts'), $releases | Out-Null

Get-ChildItem -LiteralPath $project -Filter *.mjs -File | Copy-Item -Destination $app
foreach ($name in 'package.json', 'config.example.json', 'launch-windows.vbs', 'LICENSE', 'README.md', 'README.ar.md', 'THIRD-PARTY-NOTICES.md') {
    Copy-Item -LiteralPath (Join-Path $project $name) -Destination $app
}
Copy-Item -LiteralPath (Join-Path $project 'licenses') -Destination $app -Recurse
foreach ($name in 'desktop.mjs', 'session-host.mjs', 'resume.mjs', 'uac-alerts.mjs', 'boot-server.mjs',
    'setup-privileged.ps1', 'install-session-service.ps1', 'update-session-service.ps1', 'uninstall-session-service.ps1',
    'session-service-install-paths.ps1', 'register-before-signin-task.ps1',
    'install-server-service.ps1', 'uninstall-server-service.ps1', 'server-service-install-paths.ps1',
    'enable-windows-sign-in.ps1', 'verify-windows-tls.ps1') {
    Copy-Item -LiteralPath (Join-Path $project "desktop\$name") -Destination (Join-Path $app 'desktop')
}
foreach ($name in 'setup.ps1', 'connect-tailscale.ps1', 'initialize.mjs') {
    Copy-Item -LiteralPath (Join-Path $project "scripts\$name") -Destination (Join-Path $app 'scripts')
}
if (Test-Path -LiteralPath (Join-Path $project 'public')) {
    Copy-Item -LiteralPath (Join-Path $project 'public') -Destination $app -Recurse
}
& (Join-Path $project 'desktop\build.ps1') -OutputPath (Join-Path $app 'runtime\desktop\PrivateRemoteControlDesktop.exe') | Out-Null
& (Join-Path $project 'desktop\build-server-service.ps1') -OutputPath (Join-Path $app 'runtime\desktop\PrivateRemoteControlServer.exe') | Out-Null
$serverFiles = @(Get-ChildItem -LiteralPath $app -Filter *.mjs -File) +
    @(Get-ChildItem -LiteralPath (Join-Path $app 'desktop') -Filter *.mjs -File) +
    @(Get-ChildItem -LiteralPath (Join-Path $app 'runtime\desktop') -Filter *.exe -File)
$serverManifest = $serverFiles | Sort-Object FullName | ForEach-Object {
    (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant() + '  ' +
        $_.FullName.Substring($app.Length + 1).Replace('\', '/')
}
[IO.File]::WriteAllLines((Join-Path $app 'server-service.sha256'), [string[]]$serverManifest, [Text.Encoding]::ASCII)
& (Join-Path $PSScriptRoot 'host\build-host.ps1') -OutputPath (Join-Path $app 'Private Remote Control Server.exe')

# Bundle Node.js so setup works offline; the same SHA-256 + OpenJS signature check as Install-Node.ps1.
$nodeCache = Join-Path $CacheRoot 'node-v24.22.3-win-x64\node.exe'
& (Join-Path $PSScriptRoot 'Install-Node.ps1') -Destination $nodeCache
New-Item -ItemType Directory -Force -Path (Join-Path $staging 'node') | Out-Null
Copy-Item -LiteralPath $nodeCache -Destination (Join-Path $staging 'node\node.exe')
Copy-Item -LiteralPath (Join-Path $project 'licenses\Node.js-LICENSE.txt') -Destination (Join-Path $staging 'node\LICENSE.txt')
Copy-Item -LiteralPath $WindowsOutput -Destination (Join-Path $staging 'windows') -Recurse

foreach ($name in 'Setup.ps1', 'Setup.cmd', 'Uninstall.ps1', 'Uninstall.cmd', 'Install-Node.ps1', 'README.txt') {
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot $name) -Destination $staging
}
& (Join-Path $PSScriptRoot 'host\build-launchers.ps1') -OutputDirectory $staging
$lines = Get-ChildItem -LiteralPath $staging -Recurse -File | Where-Object { $_.Extension -in '.exe', '.dll' } |
    Sort-Object FullName | ForEach-Object {
        (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant() + '  ' +
            $_.FullName.Substring($staging.Length + 1)
    }
[IO.File]::WriteAllLines((Join-Path $staging 'SHA256SUMS.txt'), [string[]]$lines, [Text.UTF8Encoding]::new($false))
$zip = Join-Path $releases 'Private-Remote-Control-Windows-Setup.zip'
Compress-Archive -Path (Join-Path $staging '*') -DestinationPath $zip -CompressionLevel Optimal -Force
Get-FileHash -LiteralPath $zip -Algorithm SHA256
