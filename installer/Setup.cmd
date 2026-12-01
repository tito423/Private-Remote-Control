@echo off
setlocal
rem Private Remote Control - install on this laptop.
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy Bypass -File "%~dp0Setup.ps1" %*
set "setupResult=%errorlevel%"
echo.
pause
exit /b %setupResult%
