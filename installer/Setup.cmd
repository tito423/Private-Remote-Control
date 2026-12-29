@echo off
setlocal
rem Private Remote Control - install on this laptop.
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy Bypass -File "%~dp0Setup.ps1" %*
set "setupResult=%errorlevel%"
for /f "tokens=2 delims=," %%S in ('"%SystemRoot%\System32\whoami.exe" /user /fo csv /nh') do if "%%~S"=="S-1-5-18" exit /b %setupResult%
echo.
pause
exit /b %setupResult%
