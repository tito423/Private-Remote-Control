$ErrorActionPreference = 'Stop'
$install = Join-Path $env:LOCALAPPDATA 'Private Server Public'
foreach ($name in @('Private Server Public - Windows companion', 'Private Server Public - Windows App')) {
    if (Get-ScheduledTask -TaskName $name -ErrorAction SilentlyContinue) {
        Stop-ScheduledTask -TaskName $name
        Unregister-ScheduledTask -TaskName $name -Confirm:$false
    }
}
$link = Join-Path ([Environment]::GetFolderPath('Programs')) 'Private Server Public.lnk'
if (Test-Path -LiteralPath $link) { Remove-Item -LiteralPath $link }

$configPath = Join-Path $install 'app\config.local.json'
if (Test-Path -LiteralPath $configPath) {
    $config = Get-Content -Raw -Encoding UTF8 -LiteralPath $configPath | ConvertFrom-Json
    Write-Host ("Disable the matching private route in an Administrator terminal: tailscale serve --https={0} off" -f [int]$config.tailscale.port)
}
if (Test-Path -LiteralPath $install) {
    $resolved = Get-Item -LiteralPath $install
    if (($resolved.Attributes -band [IO.FileAttributes]::ReparsePoint) -or
        $resolved.FullName -ne [IO.Path]::GetFullPath($install)) { throw 'Unexpected installation location.' }
    Add-Type -AssemblyName Microsoft.VisualBasic
    [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteDirectory($resolved.FullName, 'OnlyErrorDialogs', 'SendToRecycleBin')
}
Write-Host 'Private Server Public startup tasks and local installation were removed.'
