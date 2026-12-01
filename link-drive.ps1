param([string]$ClientJson)
$ErrorActionPreference = 'Stop'
if (!$ClientJson) {
    Add-Type -AssemblyName System.Windows.Forms
    $chooser = [Windows.Forms.OpenFileDialog]::new()
    $chooser.Title = 'Private Remote Control — Google OAuth Desktop client JSON'
    $chooser.Filter = 'Google OAuth JSON (*.json)|*.json'
    $chooser.InitialDirectory = Join-Path $env:USERPROFILE 'Downloads'
    if ($chooser.ShowDialog() -ne [Windows.Forms.DialogResult]::OK) { exit 0 }
    $ClientJson = $chooser.FileName
}
& node.exe (Join-Path $PSScriptRoot 'link-drive.mjs') (Get-Item -LiteralPath $ClientJson).FullName
if ($LASTEXITCODE -ne 0) { throw 'Google Drive was not linked.' }
