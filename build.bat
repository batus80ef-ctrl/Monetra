@echo off
chcp 65001 > nul
title Monetra - Proje Derleme Araci

set "JAVAC_BIN=javac"
set "JAR_BIN=jar"
set "JAVA_BIN=java"
set "CSC_BIN=C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe"

if exist "C:\Users\batus\.jdks\openjdk-27\bin\javac.exe" (
    set "JAVAC_BIN=C:\Users\batus\.jdks\openjdk-27\bin\javac.exe"
    set "JAR_BIN=C:\Users\batus\.jdks\openjdk-27\bin\jar.exe"
    set "JAVA_BIN=C:\Users\batus\.jdks\openjdk-27\bin\java.exe"
)

echo ========================================================
echo  Monetra Kaynak Kodlari Derleniyor...
echo ========================================================

if exist "bin" rmdir /s /q bin
mkdir bin

dir /s /b src\*.java > sources.txt
"%JAVAC_BIN%" --release 8 -encoding UTF-8 -d bin @sources.txt
set "COMPILE_ERR=%ERRORLEVEL%"
del sources.txt

if %COMPILE_ERR% NEQ 0 (
    echo [HATA] Java derlemesi sirasinda hata olustu.
    exit /b %COMPILE_ERR%
)

echo [1/3] macOS squircle cok katmanli ikon (Monetra.ico) uretiliyor...
"%JAVA_BIN%" -cp bin com.fatura.ui.components.AppIconFactory Monetra.ico docs\screenshots\monetra_icon.png
if errorlevel 1 (
    echo [HATA] Monetra.ico uretilemedi.
    exit /b 1
)

echo [2/3] Calistirilabilir Monetra.jar paketleniyor...
"%JAR_BIN%" --create --file Monetra.jar --main-class com.fatura.Main -C bin .
if errorlevel 1 (
    echo [HATA] Monetra.jar olusturulamadi! Acik bir Monetra penceresi varsa kapatip tekrar deneyin.
    exit /b 1
)

if exist "Launcher.cs" (
    if exist "%CSC_BIN%" (
        echo [3/3] Konsolsuz native Windows baslatici ^(Monetra.exe^) derleniyor...
        "%CSC_BIN%" /nologo /target:winexe /win32icon:Monetra.ico /out:Monetra.exe Launcher.cs
        if errorlevel 1 (
            echo [HATA] Monetra.exe derlenemedi.
            exit /b 1
        )
    ) else (
        echo [BILGI] .NET csc.exe bulunamadi; Monetra.exe adimi atlandi.
    )
) else (
    echo [BILGI] Launcher.cs bulunamadi; mevcut Monetra.exe korundu.
)

echo ========================================================
echo  Derleme basariyla tamamlandi: Monetra.ico, Monetra.jar, Monetra.exe
echo ========================================================

if "%~1" NEQ "--nopause" pause