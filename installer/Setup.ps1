[CmdletBinding()]
param(
    [ValidateRange(1,65535)][int]$LocalPort = 4872,
    [ValidateRange(1,65535)][int]$HttpsPort = 10000,
    # The old per-user scheduled tasks instead of the LocalSystem services.
    [switch]$Legacy
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Setup-Common.ps1')
$mode = Get-SetupMode -Legacy:$Legacy -ServiceInstalled (Test-Path -LiteralPath $ServerServiceKey)

function Copy-PackageDirectory([string]$source, [string]$destination, [string]$excludeFile) {
    $exclude = if ($excludeFile) { @('/XF', $excludeFile) } else { @() }
    # /R:5 /W:2: a locked file fails in ~10 s with a message instead of robocopy's default endless retries.
    & robocopy.exe $source $destination /E /XJ /NFL /NDL /NJH /NJS /NP /R:5 /W:2 @exclude | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Could not copy $source. Close Private Remote Control and run Setup again." }
}

function Get-LogonTaskParts {
    $account = [Security.Principal.WindowsIdentity]::GetCurrent().Name
    @{
        Trigger = New-ScheduledTaskTrigger -AtLogOn -User $account
        Settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero)
        Principal = New-ScheduledTaskPrincipal -UserId $account -LogonType Interactive -RunLevel Limited
    }
}

function Install-LegacyServerTask([int]$port) {
    $serverHost = Join-Path $app 'Private Remote Control Server.exe'
    $serverArguments = '--cwd "{0}" --log "{1}" "{2}" "{3}"' -f $app, (Join-Path $app 'runtime\server.log'), $node, (Join-Path $app 'server.mjs')
    $action = New-ScheduledTaskAction -Execute $serverHost -Argument $serverArguments -WorkingDirectory $app
    $logon = Get-LogonTaskParts
    Register-ScheduledTask -TaskName $serverTask -Action $action @logon -Force | Out-Null
    Start-ScheduledTask -TaskName $serverTask
    $ready = $false
    for ($i = 0; $i -lt 30 -and !$ready; $i++) {
        $client = [Net.Sockets.TcpClient]::new()
        try {
            $client.Connect('127.0.0.1', $port)
            $ready = Test-Path -LiteralPath (Join-Path $app 'runtime\admin-channel.json')
        } catch {
            $ready = $false
        } finally { $client.Dispose() }
        if (!$ready) { Start-Sleep -Milliseconds 500 }
    }
    if (!$ready) { throw 'The server did not start. See app\runtime\server.log in the installation folder.' }
}

function Install-WindowsApp {
    $exe = Join-Path $windows 'PrivateRemoteControl.exe'
    $arguments = '--project-dir "' + $app + '"'
    $action = New-ScheduledTaskAction -Execute $exe -Argument ('--minimized ' + $arguments) -WorkingDirectory $app
    $logon = Get-LogonTaskParts
    Register-ScheduledTask -TaskName $appTask -Action $action @logon -Force | Out-Null
    $programs = [Environment]::GetFolderPath('Programs')
    $shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut((Join-Path $programs 'Private Remote Control.lnk'))
    $shortcut.TargetPath = $exe
    $shortcut.Arguments = $arguments
    $shortcut.WorkingDirectory = $app
    $shortcut.IconLocation = "$exe,0"
    $shortcut.Description = 'Private Remote Control'
    $shortcut.Save()
    Start-Process -FilePath $exe -ArgumentList $arguments -WorkingDirectory $app
}

function Install-LegacyMode {
    $setupPrivileged = Join-Path $app 'desktop\setup-privileged.ps1'
    $config = Get-Content -Raw -Encoding UTF8 -LiteralPath $configPath | ConvertFrom-Json
    Write-Host 'وافق مرة واحدة عشان خدمة شاشة القفل ومهمة التشغيل قبل الدخول يتثبتوا.'
    Write-Host 'Approve the administrator prompt once to install the lock-screen service and the before-sign-in task.'
    Invoke-ElevatedScript $setupPrivileged @{
        Action = 'Install'
        OwnerSid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
        Node = $node
    }
    Install-LegacyServerTask ([int]$config.port)
    Install-WindowsApp
    & $setup -Node $node -LocalPort $LocalPort -HttpsPort $HttpsPort
}

function Invoke-ServiceSetup([string]$ownerSid, [string]$serviceApp, [string]$migrationConfig) {
    $values = Get-ServiceSetupArguments $ownerSid (Join-Path $PSScriptRoot 'node\node.exe') $migrationConfig
    New-Item -ItemType Directory -Force -Path (Join-Path $serviceApp 'runtime') | Out-Null
    Invoke-ElevatedScript (Join-Path $serviceApp 'desktop\setup-privileged.ps1') $values
}

function Install-ServiceMode([string]$ownerSid) {
    $migrationConfig = if ($mode -eq 'Install') { $configPath }
    Write-Host 'وافق مرة واحدة عشان خدمتين ويندوز (السيرفر وشاشة القفل) يتثبتوا أو يتحدّثوا.'
    Write-Host ('Approve the administrator prompt once to {0} the server and lock-screen services.' -f $mode.ToLowerInvariant())
    Invoke-ServiceSetup $ownerSid $app $migrationConfig
    Install-WindowsApp
    if ($mode -eq 'Install') {
        $config = Get-Content -Raw -Encoding UTF8 -LiteralPath $migrationConfig | ConvertFrom-Json
        Write-Host ('Server address: https://{0}:{1}' -f $config.tailscale.host, [int]$config.tailscale.port)
    }
    Write-Host 'افتح تبويب Server في تطبيق ويندوز واعمل رمز اقتران للموبايل.'
    Write-Host 'Open the Server tab in the Windows app to create a pairing code for a phone.'
}

$callerSid = Get-SetupCallerSid
$systemCaller = $callerSid -eq $SetupSystemSid
$ownerSid = if ($mode -ne 'Legacy' -or $systemCaller -or $callerSid.EndsWith($BuiltInAdministratorSuffix)) {
    Get-SetupOwnerSid $mode $callerSid
}
$packageApp = Join-Path $PSScriptRoot 'app'
if (!(Test-Path -LiteralPath (Join-Path $packageApp 'server.mjs')) -or
    !(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'windows\PrivateRemoteControl.exe'))) {
    throw 'Extract the entire installer ZIP before running Setup.cmd.'
}
if ($systemCaller) {
    # A LocalSystem update uses the extracted package and needs no per-user app or task.
    Invoke-ServiceSetup $ownerSid $packageApp
    return
}

$install = Join-Path $env:LOCALAPPDATA 'Private Remote Control'
$app = Join-Path $install 'app'
$windows = Join-Path $install 'windows'
$node = Join-Path $install 'node\node.exe'
$serverTask = 'Private Remote Control - Windows companion'
$appTask = 'Private Remote Control - Windows App'
$setup = Join-Path $app 'scripts\setup.ps1'
$configPath = Join-Path $app 'config.local.json'
# Check first-time prerequisites before stopping any legacy tasks. A service update keeps its existing route.
if ($mode -ne 'Update') { & (Join-Path $PSScriptRoot 'app\scripts\connect-tailscale.ps1') | Out-Null }

if (Get-ScheduledTask -TaskName $appTask -ErrorAction SilentlyContinue) { Stop-ScheduledTask -TaskName $appTask }
# An open Windows app (started from the Start menu or by an earlier Setup) locks its files during an update.
$running = Get-Process -Name PrivateRemoteControl -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$windows\*" }
if ($running) {
    Write-Host 'Closing the open Private Remote Control window to update it.'
    $running | ForEach-Object { if (!$_.CloseMainWindow() -or !$_.WaitForExit(5000)) { Stop-Process -Id $_.Id -Force } }
}
if ($mode -eq 'Legacy') {
    $oldServerTask = Get-ScheduledTask -TaskName $serverTask -ErrorAction SilentlyContinue
    $wasRunning = $oldServerTask.State -eq 'Running'
    if ($wasRunning) { Stop-ScheduledTask -TaskName $serverTask }
    try {
        Copy-PackageDirectory (Join-Path $PSScriptRoot 'app') $app
        & (Join-Path $PSScriptRoot 'Install-Node.ps1') -Destination $node
        & $setup -Node $node -LocalPort $LocalPort -HttpsPort $HttpsPort -DeferPairing
    } finally { if ($wasRunning) { Start-ScheduledTask -TaskName $serverTask } }
} else {
    # The old task may still hold its launcher open. Leave it available for the migration rollback.
    Copy-PackageDirectory $packageApp $app 'Private Remote Control Server.exe'
}
Copy-PackageDirectory (Join-Path $PSScriptRoot 'windows') $windows
# An update keeps the existing service configuration and pairing state.
if ($mode -eq 'Install') {
    $verifiedNode = & (Join-Path $PSScriptRoot 'Install-Node.ps1') -VerifyBundle
    & $setup -Node $verifiedNode -LocalPort $LocalPort -HttpsPort $HttpsPort -DeferPairing
}
if ($mode -eq 'Legacy') { Install-LegacyMode } else { Install-ServiceMode $ownerSid }
