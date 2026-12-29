[CmdletBinding(DefaultParameterSetName = 'Install')]
param(
    [Parameter(Mandatory, ParameterSetName = 'Install')][string]$Destination,
    [Parameter(Mandatory, ParameterSetName = 'VerifyBundle')][switch]$VerifyBundle
)
$ErrorActionPreference = 'Stop'
$expected = '86fc4785327db5f5c7558dc6156c543b433c313e813a222e088086222ab4afa6'
$uri = 'https://nodejs.org/dist/v24.22.3/win-x64/node.exe'

function Test-NodeBinary([string]$path) {
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) { return $false }
    if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $expected) { return $false }
    $signature = Get-AuthenticodeSignature -LiteralPath $path
    return $signature.Status -eq 'Valid' -and $signature.SignerCertificate.GetNameInfo('SimpleName', $false) -eq 'OpenJS Foundation'
}

$bundled = Join-Path $PSScriptRoot 'node\node.exe'
if ($VerifyBundle) {
    if (!(Test-NodeBinary $bundled)) { throw 'The bundled Node.js failed the SHA-256 or publisher verification.' }
    return $bundled
}
if (Test-NodeBinary $Destination) { return }
$directory = Split-Path $Destination -Parent
New-Item -ItemType Directory -Force -Path $directory | Out-Null
$stage = Join-Path $directory ('node-' + [Guid]::NewGuid().ToString('N') + '.exe')
try {
    $installed = Get-Command node.exe -CommandType Application -ErrorAction SilentlyContinue
    if (Test-NodeBinary $bundled) {
        [IO.File]::Copy($bundled, $stage)
    } elseif ($installed -and (Test-NodeBinary $installed.Source)) {
        [IO.File]::Copy($installed.Source, $stage)
    } else {
        Write-Host 'Downloading Node.js LTS from nodejs.org.'
        Invoke-WebRequest -Uri $uri -UseBasicParsing -OutFile $stage -MaximumRedirection 0 -TimeoutSec 180
    }
    if (!(Test-NodeBinary $stage)) { throw 'Node.js failed the SHA-256 or publisher verification.' }
    if (Test-Path -LiteralPath $Destination) {
        [IO.File]::Replace($stage, $Destination, [NullString]::Value)
    } else {
        [IO.File]::Move($stage, $Destination)
    }
} finally {
    [IO.File]::Delete($stage)
}
