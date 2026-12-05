@echo off
rem Builds the setup and portable exes. Accepts the same options as Build-Windows.ps1.
rem Calls the PowerShell script directly, so Windows script policy does not block it.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Build-Windows.ps1" %*
set "code=%ERRORLEVEL%"
if not "%code%"=="0" (
    echo.
    echo Gagal dengan kode %code%. Cek pesan di atas.
    pause
)
exit /b %code%
