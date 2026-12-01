[CmdletBinding()]
param([Parameter(Mandatory)][string]$WindowsOutput, [string]$AssetsPath)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
if (!$AssetsPath) { $AssetsPath = Join-Path $project 'windows-app\PrivateServer.App\obj\project.assets.json' }
$assets = Get-Content -Raw -LiteralPath $assetsPath | ConvertFrom-Json
$published = Get-Content -Raw -LiteralPath (Join-Path $WindowsOutput 'PrivateRemoteControl.deps.json') | ConvertFrom-Json
$destination = Join-Path $WindowsOutput 'licenses'
New-Item -ItemType Directory -Force -Path $destination | Out-Null

function Copy-Notice([string]$library, [string]$file, [string]$label) {
    if (!$library) { throw "Missing package metadata for $label" }
    $package = $library.ToLowerInvariant().Replace('/', '\')
    foreach ($folder in $assets.packageFolders.PSObject.Properties.Name) {
        $source = Join-Path (Join-Path $folder $package) $file
        if (Test-Path -LiteralPath $source -PathType Leaf) {
            Copy-Item -LiteralPath $source -Destination (Join-Path $destination $label) -Force
            return
        }
    }
    throw "The restored package does not contain $label"
}

$webview = $assets.libraries.PSObject.Properties.Name | Where-Object { $_ -like 'Microsoft.Web.WebView2/*' } | Select-Object -First 1
$runtime = $published.libraries.PSObject.Properties.Name | Where-Object { $_ -like 'runtimepack.Microsoft.NETCore.App.Runtime.*/*' } | Select-Object -First 1
$desktop = $published.libraries.PSObject.Properties.Name | Where-Object { $_ -like 'runtimepack.Microsoft.WindowsDesktop.App.Runtime.*/*' } | Select-Object -First 1
Copy-Notice $webview 'LICENSE.txt' 'WebView2-LICENSE.txt'
Copy-Notice $webview 'NOTICE.txt' 'WebView2-NOTICE.txt'
Copy-Notice ($runtime -replace '^runtimepack\.','') 'LICENSE.TXT' 'dotnet-LICENSE.txt'
Copy-Notice ($runtime -replace '^runtimepack\.','') 'THIRD-PARTY-NOTICES.TXT' 'dotnet-THIRD-PARTY-NOTICES.txt'
Copy-Notice ($desktop -replace '^runtimepack\.','') 'LICENSE' 'windowsdesktop-LICENSE.txt'
Copy-Item -LiteralPath (Join-Path $project 'licenses\NAudio-MIT.txt') -Destination (Join-Path $destination 'NAudio-LICENSE.txt') -Force
Copy-Item -LiteralPath (Join-Path $project 'LICENSE'), (Join-Path $project 'THIRD-PARTY-NOTICES.md') -Destination $WindowsOutput -Force
$resolvedOutput = (Resolve-Path -LiteralPath $WindowsOutput).Path
$hashes = Get-ChildItem -LiteralPath $resolvedOutput -Recurse -File | Where-Object Extension -In '.exe', '.dll' |
    Sort-Object FullName | ForEach-Object {
        (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant() + '  ' +
            $_.FullName.Substring($resolvedOutput.Length + 1)
    }
[IO.File]::WriteAllLines((Join-Path $resolvedOutput 'SHA256SUMS.txt'), [string[]]$hashes, [Text.UTF8Encoding]::new($false))
