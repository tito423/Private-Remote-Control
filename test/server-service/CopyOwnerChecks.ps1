$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$paths = Join-Path $project 'desktop\server-service-install-paths.ps1'
$ast = [Management.Automation.Language.Parser]::ParseFile($paths, [ref]$null, [ref]$null)
# Load helpers only. The installer, service manager, and registry never run.
foreach ($definition in $ast.FindAll({ param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] }, $false)) {
    . ([ScriptBlock]::Create($definition.Extent.Text))
}

$systemSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-18')
$adminsSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
$root = Join-Path ([IO.Path]::GetTempPath()) ('prc-copy-owner-' + [Guid]::NewGuid().ToString('N'))
try {
    New-Item -ItemType Directory -Path $root | Out-Null
    $directory = Join-Path $root 'ServerHost'
    Initialize-ServerDirectory $directory
    $source = Join-Path $root 'package.bin'
    [IO.File]::WriteAllBytes($source, [byte[]](1..64))
    $destination = Join-Path $directory 'PrivateRemoteControlServer.exe'
    Copy-VerifiedServerFile $source $destination (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
    $acl = Get-Acl -LiteralPath $destination
    ConvertTo-Json -Compress -InputObject @{
        tokenOwner = [Security.Principal.WindowsIdentity]::GetCurrent().Owner.Value
        fileOwner = $acl.GetOwner([Security.Principal.SecurityIdentifier]).Value
        inheritedOnly = !$acl.AreAccessRulesProtected -and
            @($acl.Access | Where-Object { !$_.IsInherited }).Count -eq 0
        staged = @(Get-ChildItem -LiteralPath $directory -Filter *.stage).Count
    }
} finally {
    Remove-Item -LiteralPath $root -Recurse -Force -ErrorAction SilentlyContinue
}
