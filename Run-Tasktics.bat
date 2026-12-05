@echo off
rem Runs Tasktics. Accepts the same options as Run-Tasktics.ps1, such as -VerifyGame.
rem Calls the PowerShell script directly, so Windows script policy does not block it.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Run-Tasktics.ps1" %*
set "code=%ERRORLEVEL%"
if not "%code%"=="0" (
    echo.
    echo Gagal dengan kode %code%. Cek pesan di atas.
    pause
)
exit /b %code%
