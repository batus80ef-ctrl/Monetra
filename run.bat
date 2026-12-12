@echo off
set "JAVAW_BIN=javaw"

if exist "C:\Users\batus\.jdks\openjdk-27\bin\javaw.exe" (
    set "JAVAW_BIN=C:\Users\batus\.jdks\openjdk-27\bin\javaw.exe"
) else if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javaw.exe" set "JAVAW_BIN=%JAVA_HOME%\bin\javaw.exe"
)

if exist "Monetra.jar" (
    start "" "%JAVAW_BIN%" -Dfile.encoding=UTF-8 -jar Monetra.jar
) else (
    start "" "%JAVAW_BIN%" -Dfile.encoding=UTF-8 -cp bin com.fatura.Main
)