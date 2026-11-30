@echo off
pwsh -NoLogo -NoProfile -STA -File "%~dp0add-shared-folder.ps1"
if errorlevel 1 pause
