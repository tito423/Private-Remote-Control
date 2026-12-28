$ErrorActionPreference = 'Stop'
if (Test-Path -LiteralPath 'HKLM:\SYSTEM\CurrentControlSet\Services\PrivateRemoteControlServer') {
    throw 'Roll back the LocalSystem server with uninstall-server-service.ps1 before using legacy Uninstall.'
}
$install = Join-Path $env:LOCALAPPDATA 'Private Remote Control'
$privileged = Join-Path $install 'app\desktop\setup-privileged.ps1'
if (Test-Path -LiteralPath $privileged -PathType Leaf) {
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    $arguments = '-NoProfile -ExecutionPolicy Bypass -File "{0}" -Action Uninstall -OwnerSid "{1}"' -f $privileged, $sid
    $powerShell = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
    $elevated = Start-Process -FilePath $powerShell -Verb RunAs -Wait -PassThru -ArgumentList $arguments
    if ($elevated.ExitCode -ne 0) { throw 'Service setup failed. See app\runtime\installer-service.log.' }
}
foreach ($name in @('Private Remote Control - Windows companion', 'Private Remote Control - Windows App')) {
    if (Get-ScheduledTask -TaskName $name -ErrorAction SilentlyContinue) {
        Stop-ScheduledTask -TaskName $name
        Unregister-ScheduledTask -TaskName $name -Confirm:$false
    }
}
$link = Join-Path ([Environment]::GetFolderPath('Programs')) 'Private Remote Control.lnk'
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
Write-Host 'Private Remote Control startup tasks and local installation were removed.'
