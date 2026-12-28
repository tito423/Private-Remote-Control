$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$paths = Join-Path $project 'desktop\server-service-install-paths.ps1'
$tokens = $null
$errors = $null
$ast = [Management.Automation.Language.Parser]::ParseFile($paths, [ref]$tokens, [ref]$errors)
if ($errors) { throw ($errors | Out-String) }
# Load the helpers without running the file's admin gate or creating production paths.
$functions = $ast.FindAll({ param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] }, $false)
foreach ($function in $functions) { . ([ScriptBlock]::Create($function.Extent.Text)) }

$fixture = Join-Path $project "runtime\migration-check-$([Guid]::NewGuid().ToString('N'))"
$stateRoot = Join-Path $fixture 'state'
$legacy = Join-Path $fixture 'legacy'
New-Item -ItemType Directory -Path $stateRoot, $legacy -Force | Out-Null
$stateFiles = @('devices.json', 'server-identity.json')
function Assert-ServerAccess([string]$Path, [switch]$Legacy) {
    if (!$Path.StartsWith($fixture + '\', [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Test tried to touch a path outside its fixture.'
    }
    Assert-ServerPath $Path
}

$sample = '[{"id":"fixture-device"}]'
$other = '[{"id":"old-revoked-device"}]'
Write-ServerBytes (Join-Path $stateRoot 'devices.json') ([Text.Encoding]::UTF8.GetBytes($sample))
Write-ServerBytes (Join-Path $stateRoot 'server-identity.json') ([Text.Encoding]::UTF8.GetBytes('{}'))
Write-ServerBytes (Join-Path $legacy 'devices.json') ([Text.Encoding]::UTF8.GetBytes($other))
Write-ServerJson (Join-Path $legacy 'pair.json') @{expiresAt = 123}
Restore-LegacyServerState $legacy
if ([IO.File]::ReadAllText((Join-Path $legacy 'devices.json')) -cne $sample) { throw 'Rollback did not preserve the exact pairing array.' }
if ((Get-Content -LiteralPath (Join-Path $legacy 'pair.json') -Raw | ConvertFrom-Json).expiresAt) { throw 'Rollback revived a pairing code.' }
Write-Host 'PASS: rollback copies the current device database byte for byte and retires the old pairing code.'

$source = Join-Path $stateRoot 'devices.json'
$target = Join-Path $fixture 'verified.json'
$expected = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
Copy-VerifiedServerFile $source $target $expected
Copy-VerifiedServerFile $source $target $expected
try {
    Copy-VerifiedServerFile $source $target ('0' * 64)
    throw 'Hash mismatch was accepted.'
} catch {
    if ($_.Exception.Message -notmatch 'failed SHA-256 verification') { throw }
}
Write-Host 'PASS: verified copy is idempotent and rejects a SHA-256 mismatch.'

$calls = [Collections.Generic.List[string]]::new()
function Get-LegacyTask([string]$Name) { $Name }
function Enable-ScheduledTask([string]$InputObject) { $calls.Add("enable:$InputObject") }
function Start-ScheduledTask([string]$TaskPath, [string]$TaskName) { $calls.Add("start:$TaskName") }
Restore-LegacyTasks @(
    [PSCustomObject]@{ Name = 'boot'; Enabled = $true; Running = $false },
    [PSCustomObject]@{ Name = 'interactive'; Enabled = $true; Running = $true },
    [PSCustomObject]@{ Name = 'previously-disabled'; Enabled = $false; Running = $false }
)
if (($calls -join ',') -ne 'enable:boot,enable:interactive,start:interactive') { throw 'Rollback altered the saved task policy.' }
Write-Host 'PASS: rollback restores enabled tasks and starts the previously running task only.'
