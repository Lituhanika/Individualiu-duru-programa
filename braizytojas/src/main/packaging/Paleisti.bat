@echo off
rem Duru braizytojo paleidimas su patikra (failas be lietuvisku raidziu - cmd ji perskaito bet kurioje koduoteje).
rem 1) patikrina, ar ZIP isarchyvuotas visas;
rem 2) jei aplanko kelyje yra ne lotynisku raidziu (Java 17 tada nepasileidzia), nukopijuoja programa
rem    i %PUBLIC%\Braizytojas ir sukuria nuoroda darbalaukyje;
rem 3) bandomai paleidzia programa; nepavykus - parodo klaida ir iraso ja i Braizytojas-paleidimas.txt.
rem Bandymams: BRZ_TARGET - kitas tikslo aplankas, BRZ_TEST=1 - be nuorodos ir be programos lango.
setlocal EnableExtensions
set "APP=%~dp0"
set "LOG=%~dp0Braizytojas-paleidimas.txt"
> "%LOG%" echo Duru braizytojas - paleidimo patikra
>> "%LOG%" echo Aplankas: %APP%
>> "%LOG%" echo Windows: %PROCESSOR_ARCHITECTURE% %PROCESSOR_ARCHITEW6432%

if not exist "%APP%runtime\bin\java.dll" goto :notExtracted
if not exist "%APP%Braizytojas.exe" goto :notExtracted
if /i "%PROCESSOR_ARCHITECTURE%"=="x86" if not defined PROCESSOR_ARCHITEW6432 goto :bits32

rem Ar kelyje yra ne lotynisku raidziu (pvz. C:\Users\Sarunas su nosinemis)?
powershell -NoProfile -ExecutionPolicy Bypass -Command "if ($env:APP -match '[^\x00-\x7F]') { exit 1 } else { exit 0 }"
if errorlevel 1 goto :relocate
goto :check

:relocate
set "TARGET=%PUBLIC%\Braizytojas"
if defined BRZ_TARGET set "TARGET=%BRZ_TARGET%"
echo Programos aplanko kelyje yra lietuvisku raidziu - is jo programa nepasileidzia.
echo Programa kopijuojama i %TARGET% ...
>> "%LOG%" echo Kelyje ne lotyniskos raides - kopijuojama i %TARGET%
robocopy "%APP%." "%TARGET%" /E /NFL /NDL /NJH /NJS /NP /R:2 /W:2 >nul
if errorlevel 8 goto :copyFailed
set "APP=%TARGET%\"
set "LOG=%TARGET%\Braizytojas-paleidimas.txt"
if defined BRZ_TEST goto :check
rem Nuoroda darbalaukyje i nukopijuota programa
powershell -NoProfile -ExecutionPolicy Bypass -Command "$s = (New-Object -ComObject WScript.Shell).CreateShortcut([Environment]::GetFolderPath('Desktop') + '\Duru braizytojas.lnk'); $s.TargetPath = $env:APP + 'Braizytojas.exe'; $s.WorkingDirectory = $env:APP; $s.Save()"
echo Darbalaukyje sukurta nuoroda "Duru braizytojas" - toliau paleiskite programa per ja.

:check
rem Bandomasis paleidimas be lango: pavyzdinis projektas eksportuojamas i PNG
set "PROBE=%APP%paleidimo-patikra.png"
if exist "%PROBE%" del "%PROBE%"
"%APP%Braizytojas-diagnostika.exe" "%APP%pavyzdziai\uzsakymas-3536.durys" --png "%PROBE%" >> "%LOG%" 2>&1
if errorlevel 1 goto :startFailed
if not exist "%PROBE%" goto :startFailed
del "%PROBE%"
>> "%LOG%" echo Patikra: programa veikia
if defined BRZ_TEST (
    echo Patikra: programa veikia
    exit /b 0
)
start "" "%APP%Braizytojas.exe"
exit /b 0

:notExtracted
echo KLAIDA: programa neissarchyvuota visa (nerastas aplankas "runtime" arba Braizytojas.exe).
echo Desiniu peles mygtuku ant ZIP failo - "Isskleisti viska" ir paleiskite Paleisti.bat is isskleisto aplanko.
>> "%LOG%" echo KLAIDA: neissarchyvuota visa
goto :fail

:bits32
echo KLAIDA: Windows yra 32 bitu - programai reikia 64 bitu Windows 10 ar 11.
>> "%LOG%" echo KLAIDA: 32 bitu Windows
goto :fail

:copyFailed
echo KLAIDA: nepavyko nukopijuoti programos i %TARGET%.
>> "%LOG%" echo KLAIDA: nepavyko kopijuoti
goto :fail

:startFailed
echo KLAIDA: programa nepasileido. Klaidos tekstas:
echo ----------------------------------------------------------------
type "%LOG%"
echo ----------------------------------------------------------------
echo Sis tekstas irasytas faile: %LOG%
echo Atsiuskite si faila programos kurejui.
goto :fail

:fail
if defined BRZ_TEST exit /b 1
echo.
pause
exit /b 1
