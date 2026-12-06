@echo off
rem ============================================================
rem  X O - start one client window
rem
rem  Examples:
rem    start-client.bat
rem    start-client.bat --host 192.168.1.10
rem    start-client.bat --host 192.168.1.10 --name Alice
rem ============================================================
setlocal
cd /d "%~dp0.."
if not exist target\xo.jar (
    call scripts\build.bat
    if errorlevel 1 exit /b 1
)
start "X O client" javaw -cp target\xo.jar xo.client.XOClient %*
