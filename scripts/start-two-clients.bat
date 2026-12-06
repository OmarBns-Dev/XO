@echo off
rem ============================================================
rem  X O - open two client windows (Player1 and Player2) for a local demo.
rem  Start the server first with start-server.bat.
rem
rem  Optional: start-two-clients.bat 192.168.1.10   (server IP)
rem ============================================================
setlocal
cd /d "%~dp0.."
if not exist target\xo.jar (
    call scripts\build.bat
    if errorlevel 1 exit /b 1
)
set SERVER=%1
if "%SERVER%"=="" set SERVER=127.0.0.1
start "X O - Player1" javaw -cp target\xo.jar xo.client.XOClient --host %SERVER% --name Player1
start "X O - Player2" javaw -cp target\xo.jar xo.client.XOClient --host %SERVER% --name Player2
