@echo off
setlocal
cd /d "%~dp0"
set "ZERDE_SETUP_PS=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
if not exist "%ZERDE_SETUP_PS%" (
  echo Windows PowerShell 5.1 was not found. See INSTALLER_BUILD_RU.md.
  exit /b 1
)
"%ZERDE_SETUP_PS%" -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\build-installer.ps1" %*
if errorlevel 1 (
  echo Installer build failed. Read the error above. No successful build is claimed.
  echo See INSTALLER_BUILD_RU.md. Do not disable organization security policies.
  exit /b 1
)
echo Installer build command completed. See the verified output path above.
exit /b 0
