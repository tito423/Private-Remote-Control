$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
$code = & node.exe (Join-Path $PSScriptRoot 'pair.mjs')
if ($LASTEXITCODE -ne 0 -or $code -notmatch '^\d{10}$') { throw 'Could not create a pairing code.' }
$grouped = $code.Substring(0,5) + '  ' + $code.Substring(5)
$lineBreak = [Environment]::NewLine
[Windows.Forms.MessageBox]::Show("افتح التحكم في الشاشة على موبايلك واكتب الرمز ده خلال خمس دقايق.$lineBreak$lineBreak$grouped", 'Private Remote Control') | Out-Null