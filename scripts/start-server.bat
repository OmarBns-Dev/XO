@echo off
rem ============================================================
rem  X O - start the server (RMI Registry + lobby + TCP game server)
rem
rem  Examples:
rem    start-server.bat
rem    start-server.bat --host 192.168.1.10
rem    start-server.bat --host 192.168.1.10 --rmi-port 1099 --tcp-port 5555
rem ============================================================
setlocal
cd /d "%~dp0.."
if not exist target\xo.jar (
    call scripts\build.bat
    if errorlevel 1 exit /b 1
)
title X O server
java -cp target\xo.jar xo.server.XOServer %*
pause
