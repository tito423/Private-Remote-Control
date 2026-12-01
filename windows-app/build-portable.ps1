param(
    [string]$OutputDir = ""
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$appProj = Join-Path $PSScriptRoot 'PrivateServer.App\PrivateServer.App.csproj'
if (!$OutputDir) { $OutputDir = Join-Path $projectRoot 'dist\PrivateRemoteControl-Windows' }

Write-Host "Publishing portable Private Remote Control Windows App to $OutputDir ..."
dotnet publish $appProj `
    -c Release `
    -r win-x64 `
    --self-contained true `
    -p:UseSharedCompilation=false `
    -o $OutputDir `
    --nologo
if ($LASTEXITCODE -ne 0) { throw "dotnet publish failed with code $LASTEXITCODE" }
# Debug symbols (including referenced projects') carry the build machine's paths; they stay out of the package.
Get-ChildItem -LiteralPath $OutputDir -Recurse -Filter *.pdb | Remove-Item -Force

# Record SHA-256 hashes of every shipped binary (§6)
$hashFile = Join-Path $OutputDir 'SHA256SUMS.txt'
$files = Get-ChildItem -LiteralPath $OutputDir -Recurse -File |
    Where-Object { $_.Extension -in @('.exe', '.dll') } |
    Sort-Object FullName
$lines = foreach ($f in $files) {
    $rel = $f.FullName.Substring($OutputDir.Length).TrimStart('\')
    $h = (Get-FileHash -LiteralPath $f.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    "$h  $rel"
}
[System.IO.File]::WriteAllLines($hashFile, [string[]]$lines, (New-Object System.Text.UTF8Encoding $false))
Write-Host "Portable build ready. Recorded $($lines.Count) binary SHA-256 hashes in $hashFile"
Get-Item -LiteralPath (Join-Path $OutputDir 'PrivateRemoteControl.exe') | Select-Object FullName, Length
