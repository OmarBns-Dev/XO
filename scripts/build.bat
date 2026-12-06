@echo off
rem ============================================================
rem  X O - build target\xo.jar
rem  Uses Maven when available, otherwise the JDK tools only.
rem ============================================================
setlocal
cd /d "%~dp0.."

where mvn >nul 2>nul
if %ERRORLEVEL%==0 (
    echo Building with Maven...
    call mvn -q -DskipTests package
    if errorlevel 1 goto :error
    goto :done
)

echo Maven not found: building with javac and jar...
where javac >nul 2>nul
if not %ERRORLEVEL%==0 (
    echo ERROR: javac not found. Install a JDK 17+ and add it to PATH.
    goto :error
)
if exist target\classes rmdir /s /q target\classes
mkdir target\classes
dir /s /b src\main\java\*.java > target\sources.txt
javac --release 17 -encoding UTF-8 -d target\classes @target\sources.txt
if errorlevel 1 goto :error
jar --create --file target\xo.jar --main-class xo.client.XOClient -C target\classes .
if errorlevel 1 goto :error

:done
echo Build OK: target\xo.jar
exit /b 0

:error
echo BUILD FAILED
exit /b 1
