@echo off
pwsh -NoLogo -NoProfile -STA -File "%~dp0link-drive.ps1"
if errorlevel 1 pause
