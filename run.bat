@echo off
setlocal EnableExtensions
pushd "%~dp0"

if exist "Monetra-App\Monetra\Monetra.exe" (
    start "" "%CD%\Monetra-App\Monetra\Monetra.exe" %*
    popd
    exit /b 0
)

set "JAVAW_BIN=javaw"
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javaw.exe" set "JAVAW_BIN=%JAVA_HOME%\bin\javaw.exe"
) else (
    for /d %%D in (
        "%USERPROFILE%\.jdks\*"
        "%ProgramFiles%\Java\*"
        "%ProgramFiles%\Eclipse Adoptium\*"
        "%ProgramFiles%\Microsoft\*"
    ) do (
        if exist "%%~D\bin\javaw.exe" set "JAVAW_BIN=%%~D\bin\javaw.exe"
    )
)

if exist "Monetra.jar" (
    start "" "%JAVAW_BIN%" -Dfile.encoding=UTF-8 -jar Monetra.jar %*
) else (
    start "" "%JAVAW_BIN%" -Dfile.encoding=UTF-8 -cp bin com.fatura.Main %*
)
popd
