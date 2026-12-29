$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$paths = Join-Path $project 'desktop\server-service-install-paths.ps1'
$ast = [Management.Automation.Language.Parser]::ParseFile($paths, [ref]$null, [ref]$null)
# Load helpers only. The installer, service manager, and registry never run.
foreach ($definition in $ast.FindAll({ param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] }, $false)) {
    . ([ScriptBlock]::Create($definition.Extent.Text))
}

$owner = [Security.Principal.SecurityIdentifier]::new('S-1-5-21-100-200-300-400')
$other = [Security.Principal.SecurityIdentifier]::new('S-1-5-21-100-200-300-401')
$systemSid = [Security.Principal.SecurityIdentifier]::new('S-1-5-18')
$installedExe = 'C:\fixture\server.exe'
$registeredConfig = 'C:\fixture\configuration.json'
$serviceKey = 'mock-server-service'
$registration = @{ ImagePath = Get-ServerImage $registeredConfig; ObjectName = 'LocalSystem' }

function Get-ItemProperty([string]$LiteralPath) {
    if ($LiteralPath -ne $serviceKey) { throw 'Unexpected registry lookup.' }
    return $registration
}
function Read-ServerJournal { @{ Phase = 'Active'; Config = $registeredConfig } }

$identity = @{ User = $owner }
$ownerInstall = try { Assert-ServerCaller; 'allowed' } catch { $_.Exception.Message }
$ownerUpdate = try { (Read-ServerUpdateRecord).Phase } catch { $_.Exception.Message }
$identity.User = $other
$otherUpdate = try { Read-ServerUpdateRecord } catch { $_.Exception.Message }
$identity.User = $systemSid
$systemInstall = try { Assert-ServerCaller } catch { $_.Exception.Message }
$systemUpdate = try { (Read-ServerUpdateRecord).Phase } catch { $_.Exception.Message }
# Even if the journal matches the requested owner, the registered ImagePath must match.
$owner = $other
$wrongOwnerUpdate = try { Read-ServerUpdateRecord } catch { $_.Exception.Message }

ConvertTo-Json -Compress -InputObject @{
    ownerInstall = $ownerInstall
    ownerUpdate = $ownerUpdate
    otherUpdate = $otherUpdate
    systemInstall = $systemInstall
    systemUpdate = $systemUpdate
    wrongOwnerUpdate = $wrongOwnerUpdate
}
