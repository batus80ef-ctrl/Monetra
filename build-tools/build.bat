@echo off
setlocal EnableExtensions EnableDelayedExpansion
chcp 65001 > nul
title Monetra v9.0 - Zero-Dependency Portable Build Pipeline

pushd "%~dp0\.."

set "JAVAC_BIN=javac"
set "JAR_BIN=jar"
set "JAVA_BIN=java"
set "JPACKAGE_BIN="

rem Discover JDK cleanly (prefer JAVA_HOME or JDK 17+ with jpackage, fallback to PATH)
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javac.exe" (
        set "JAVAC_BIN=%JAVA_HOME%\bin\javac.exe"
        set "JAR_BIN=%JAVA_HOME%\bin\jar.exe"
        set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
        if exist "%JAVA_HOME%\bin\jpackage.exe" set "JPACKAGE_BIN=%JAVA_HOME%\bin\jpackage.exe"
    )
)

for /d %%D in (
    "%USERPROFILE%\.jdks\*"
    "%ProgramFiles%\Java\*"
    "%ProgramFiles%\Eclipse Adoptium\*"
    "%ProgramFiles%\Microsoft\*"
) do (
    if exist "%%~D\bin\jpackage.exe" (
        set "JAVAC_BIN=%%~D\bin\javac.exe"
        set "JAR_BIN=%%~D\bin\jar.exe"
        set "JAVA_BIN=%%~D\bin\java.exe"
        set "JPACKAGE_BIN=%%~D\bin\jpackage.exe"
    )
)

if "%JPACKAGE_BIN%"=="" (
    where jpackage.exe > nul 2>&1
    if not errorlevel 1 set "JPACKAGE_BIN=jpackage.exe"
)

echo ========================================================
echo  Monetra v9.0 Kaynak Kodlari Derleniyor...
echo ========================================================

if exist "web\package.json" (
    if "%~1" NEQ "--skipweb" (
        echo [0/4] React/Vite arayuzu ^(web\dist^) derleniyor...
        call npm --prefix web run build
        if errorlevel 1 (
            echo [HATA] Frontend ^(web\dist^) derlemesi basarisiz.
            popd
            exit /b 1
        )
    )
)

if exist "bin" rmdir /s /q bin
mkdir bin

dir /s /b src\*.java > sources.txt
"%JAVAC_BIN%" --release 8 -encoding UTF-8 -d bin @sources.txt
set "COMPILE_ERR=%ERRORLEVEL%"
del sources.txt

if %COMPILE_ERR% NEQ 0 (
    echo [HATA] Java derlemesi sirasinda hata olustu.
    popd
    exit /b %COMPILE_ERR%
)

if exist "web\dist\index.html" (
    echo [1/4] Frontend paket dosyalari bin\web altina kopyalaniyor...
    xcopy /E /I /Y /Q web\dist bin\web > nul
)

echo [2/4] macOS squircle cok katmanli ikon ^(build-tools\Monetra.ico^) uretiliyor...
if not exist "docs\screenshots" mkdir "docs\screenshots"
"%JAVA_BIN%" -cp bin com.fatura.ui.components.AppIconFactory build-tools\Monetra.ico docs\screenshots\monetra_icon.png
if errorlevel 1 (
    echo [HATA] build-tools\Monetra.ico uretilemedi.
    popd
    exit /b 1
)

echo [3/4] Calistirilabilir Monetra.jar paketleniyor...
"%JAR_BIN%" --create --file Monetra.jar --main-class com.fatura.Main -C bin .
if errorlevel 1 (
    echo [HATA] Monetra.jar olusturulamadi! Acik bir Monetra penceresi varsa kapatip tekrar deneyin.
    popd
    exit /b 1
)

rem Clean up legacy csc.exe artifact if still present in root
if exist "Monetra.exe" del /f /q "Monetra.exe" > nul 2>&1

echo [4/4] Tasinabilir Windows baslatici paketleniyor...
rem Generate clean zero-dependency silent javaw.exe wrapper (Monetra-Silent.vbs)
(
echo Set fso = CreateObject("Scripting.FileSystemObject"^)
echo Set sh = CreateObject("WScript.Shell"^)
echo rootDir = fso.GetParentFolderName(WScript.ScriptFullName^)
echo sh.CurrentDirectory = rootDir
echo javaw = ""
echo envHome = sh.ExpandEnvironmentStrings("%%JAVA_HOME%%"^)
echo If envHome ^<^> "%%JAVA_HOME%%" And fso.FileExists(envHome ^& "\bin\javaw.exe"^) Then javaw = envHome ^& "\bin\javaw.exe"
echo If javaw = "" Then javaw = "javaw"
echo sh.Run """" ^& javaw ^& """ -Dfile.encoding=UTF-8 -jar """ ^& rootDir ^& "\Monetra.jar""", 0, False
) > Monetra-Silent.vbs

set "LAUNCHER_TARGET=%CD%\Monetra-Silent.vbs"
set "LAUNCHER_ARGS="
set "LAUNCHER_EXE=wscript.exe"

if not "%JPACKAGE_BIN%"=="" (
    echo     JDK 17+ jpackage bulundu: %JPACKAGE_BIN%
    echo     Bagimsiz native uygulama paketi ^(Monetra-App\Monetra\Monetra.exe^) olusturuluyor...
    if exist "bin\jpackage-input" rmdir /s /q "bin\jpackage-input"
    mkdir "bin\jpackage-input"
    copy /Y "Monetra.jar" "bin\jpackage-input\Monetra.jar" > nul
    if exist "Monetra-App" rmdir /s /q "Monetra-App"
    "%JPACKAGE_BIN%" --type app-image --name Monetra --app-version 9.0.0 --vendor "Monetra" --input "bin\jpackage-input" --main-jar Monetra.jar --main-class com.fatura.Main --java-options "-Dfile.encoding=UTF-8" --icon "build-tools\Monetra.ico" --dest "Monetra-App"
    if not errorlevel 1 (
        if exist "Monetra-App\Monetra\Monetra.exe" (
            set "LAUNCHER_EXE=%CD%\Monetra-App\Monetra\Monetra.exe"
            set "LAUNCHER_TARGET=%CD%\Monetra-App\Monetra\Monetra.exe"
        )
    ) else (
        echo [BILGI] jpackage adimi basarisiz oldu; sessiz javaw baslatici ^(Monetra-Silent.vbs^) kullaniliyor.
    )
    rmdir /s /q "bin\jpackage-input" > nul 2>&1
) else (
    echo [BILGI] jpackage bulunamadi; sessiz javaw baslatici ^(Monetra-Silent.vbs + run.bat^) kullaniliyor.
)

rem Create Monetra.lnk desktop-style shortcut in root pointing to app-image or silent wrapper with Monetra.ico
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ws = New-Object -ComObject WScript.Shell; $sc = $ws.CreateShortcut('%CD%\Monetra.lnk'); if (Test-Path '%CD%\Monetra-App\Monetra\Monetra.exe') { $sc.TargetPath = '%CD%\Monetra-App\Monetra\Monetra.exe' } else { $sc.TargetPath = 'wscript.exe'; $sc.Arguments = '//B \"' + '%CD%\Monetra-Silent.vbs' + '\"' }; $sc.WorkingDirectory = '%CD%'; $sc.IconLocation = '%CD%\build-tools\Monetra.ico'; $sc.Description = 'Monetra - Kisisel Finans & Fatura Istihbarati'; $sc.Save()" > nul 2>&1

echo ========================================================
echo  Derleme basariyla tamamlandi:
echo   - build-tools\Monetra.ico
echo   - Monetra.jar
echo   - Monetra-Silent.vbs / Monetra.lnk / run.bat
if exist "Monetra-App\Monetra\Monetra.exe" echo   - Monetra-App\Monetra\Monetra.exe ^(jpackage standalone^)
echo ========================================================

if "%~1" NEQ "--nopause" pause
popd
