@echo off
rem Paruosia savarankiska programos aplanka su idieta Java ir ZIP archyva kitam kompiuteriui.
rem Reikia: JDK 17 ar naujesnis su jpackage (PATH arba JAVA_HOME).
rem Rezultatas: dist\Braizytojas\Braizytojas.exe ir dist\Braizytojas-<versija>-windows.zip
rem (Failas be lietuvisku raidziu, kad cmd ji perskaitytu bet kurioje koduoteje.)
setlocal
cd /d "%~dp0"

set VERSION=1.0.0
set JPACKAGE=jpackage
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\jpackage.exe" set JPACKAGE="%JAVA_HOME%\bin\jpackage.exe"

echo [1/4] Surenkama ir testuojama programa...
call "%~dp0mvnw.cmd" -q clean package
if errorlevel 1 (
    echo Klaida: nepavyko surinkti programos arba nepraejo testai.
    exit /b 1
)

echo [2/4] Ruosiamas programos aplankas su Java...
if exist dist rmdir /s /q dist
mkdir dist\input
copy /y target\braizytojas.jar dist\input\ >nul
%JPACKAGE% --type app-image --name Braizytojas --app-version %VERSION% ^
    --vendor "Duru braizytojas" --description "Individualiu duru projektavimo programa" ^
    --input dist\input --main-jar braizytojas.jar ^
    --icon src\main\packaging\braizytojas.ico ^
    --add-modules java.base,java.desktop,java.logging,jdk.charsets,jdk.localedata ^
    --java-options "-Dfile.encoding=UTF-8" ^
    --add-launcher Braizytojas-diagnostika=src\main\packaging\diagnostika.properties ^
    --dest dist
if errorlevel 1 (
    echo Klaida: jpackage nepavyko.
    exit /b 1
)
rmdir /s /q dist\input

echo [3/4] Pridedami pavyzdziai ir instrukcija...
rem Tik projektu failai (*.durys) - eksportuoti PDF ir kiti failai i paketa nededami.
mkdir dist\Braizytojas\pavyzdziai
copy /y pavyzdziai\*.durys dist\Braizytojas\pavyzdziai\ >nul
xcopy /e /i /y /q pavyzdziai\bandymai dist\Braizytojas\pavyzdziai\bandymai >nul
copy /y src\main\packaging\SKAITYK.txt dist\Braizytojas\ >nul
copy /y src\main\packaging\Paleisti.bat dist\Braizytojas\ >nul

echo [4/4] Kuriamas ZIP archyvas...
rem .NET ZipFile skaito failus leisdamas kitiems procesams (pvz. antivirusinei) juos laikyti atidarytus.
rem Bandoma iki 3 kartu; nepavykus scenarijus baigiasi klaida.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0src\main\packaging\zip.ps1" -Source "dist\Braizytojas" -Target "dist\Braizytojas-%VERSION%-windows.zip"
if errorlevel 1 (
    echo Klaida: nepavyko sukurti ZIP.
    exit /b 1
)

echo.
echo Paruosta: dist\Braizytojas-%VERSION%-windows.zip
echo Kitame kompiuteryje: isarchyvuoti ir paleisti Braizytojas.exe (Java diegti nereikia).
endlocal
