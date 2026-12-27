@echo off
REM Bump the launcher version.  Usage:  bump-version.bat          (asks, default = next patch)
REM                                    bump-version.bat 2.3.0    (sets this version)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0installer\bump-version.ps1" %*
set "ERR=%ERRORLEVEL%"
if "%~1"=="" pause
exit /b %ERR%
