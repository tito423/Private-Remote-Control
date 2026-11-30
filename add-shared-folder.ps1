$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
$chooser = [Windows.Forms.FolderBrowserDialog]::new()
$chooser.Description = 'Private Server — Choose a folder on this laptop'
$chooser.ShowNewFolderButton = $false
if ($chooser.ShowDialog() -ne [Windows.Forms.DialogResult]::OK) { exit 0 }
$chosen = (Get-Item -LiteralPath $chooser.SelectedPath).FullName
$configFile = Join-Path $PSScriptRoot 'config.local.json'
$serverName = Join-Path $PSScriptRoot 'server.mjs'
$data = Get-Content -LiteralPath $configFile -Raw | ConvertFrom-Json

function Inside([string]$candidate,[string]$directory) {
    $relative = [IO.Path]::GetRelativePath($directory,$candidate)
    return ($relative -ne '..' -and !$relative.StartsWith('..' + [IO.Path]::DirectorySeparatorChar) -and ![IO.Path]::IsPathRooted($relative))
}

if (@($data.roots | Where-Object { (Inside $chosen $_.path) -or (Inside $_.path $chosen) }).Count -gt 0) {
    [Windows.Forms.MessageBox]::Show('That folder overlaps a folder already shared.', 'Private Server') | Out-Null
    exit 1
}
if ((Inside $chosen $PSScriptRoot) -or (!$chosen.TrimEnd('\').Contains('\') -and $chosen.StartsWith($env:SystemDrive))) {
    [Windows.Forms.MessageBox]::Show('Choose a personal folder on the laptop.', 'Private Server') | Out-Null
    exit 1
}
$listeners = @(Get-NetTCPConnection -LocalPort $data.port -State Listen -ErrorAction SilentlyContinue)
$processIds = foreach ($listener in $listeners) {
    $process = Get-CimInstance Win32_Process -Filter ('ProcessId=' + $listener.OwningProcess)
    if ($process.Name -ne 'node.exe' -or $process.CommandLine.IndexOf($serverName,[StringComparison]::OrdinalIgnoreCase) -lt 0) {
        throw 'Another service is already using the port.'
    }
    $process.ProcessId
}
$backup = Get-Content -LiteralPath $configFile -Raw
$label = (Get-Item -LiteralPath $chosen).Name.TrimEnd('\')
$data.roots += [pscustomobject]@{
    id=('folder-' + [guid]::NewGuid().ToString('N').Substring(0,12)); label=$label; theme='folder'; path=$chosen
}

function Restart-PrivateServer($ids) {
    foreach ($processId in $ids) { Stop-Process -Id $processId -ErrorAction SilentlyContinue }
    if ($ids) { Wait-Process -Id $ids -Timeout 5 -ErrorAction SilentlyContinue }
    $task = 'Private Server - Windows companion'
    for ($attempt = 0; $attempt -lt 16; $attempt++) {
        if ((Get-ScheduledTask -TaskName $task).State -ne 'Running') { Start-ScheduledTask -TaskName $task }
        Start-Sleep -Milliseconds 450
        if (Get-NetTCPConnection -LocalPort $data.port -State Listen -ErrorAction SilentlyContinue) { return }
    }
    throw 'Could not restart Private Server.'
}

$data | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $configFile -Encoding utf8NoBOM
try { Restart-PrivateServer $processIds }
catch {
    $backup | Set-Content -LiteralPath $configFile -Encoding utf8NoBOM
    Restart-PrivateServer @()
    throw
}
[Windows.Forms.MessageBox]::Show('Folder added. Reopen Private Server on Android.', 'Private Server') | Out-Null
