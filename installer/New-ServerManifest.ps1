<#
Writes server-service.sha256 for a staged app folder: the SHA-256 of every server module and compiled
service binary, which install-server-service.ps1 and update-server-service.ps1 verify before they copy anything.
#>
[CmdletBinding()]
param([Parameter(Mandatory = $true)][string]$AppRoot)
$ErrorActionPreference = 'Stop'
$app = (Resolve-Path -LiteralPath $AppRoot).ProviderPath.TrimEnd('\')
$files = @(Get-ChildItem -LiteralPath $app -Filter *.mjs -File) +
    @(Get-ChildItem -LiteralPath (Join-Path $app 'desktop') -Filter *.mjs -File) +
    @(Get-ChildItem -LiteralPath (Join-Path $app 'runtime\desktop') -Filter *.exe -File)
$lines = $files | Sort-Object FullName | ForEach-Object {
    (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant() + '  ' +
        $_.FullName.Substring($app.Length + 1).Replace('\', '/')
}
[IO.File]::WriteAllLines((Join-Path $app 'server-service.sha256'), [string[]]$lines, [Text.Encoding]::ASCII)
