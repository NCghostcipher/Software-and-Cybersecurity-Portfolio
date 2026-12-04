@echo off
setlocal EnableExtensions DisableDelayedExpansion
pushd "%~dp0" || exit /b 1
if not exist "nbproject\project.xml" goto :missing
set "CHAT_IDE="
if exist "%~1" if /i "%~x1"==".exe" set "CHAT_IDE=%~f1"
if not defined CHAT_IDE for %%N in (netbeans64.exe netbeans.exe) do if not "%%~$PATH:N"=="" set "CHAT_IDE=%%~$PATH:N"
if not defined CHAT_IDE for /d %%D in ("%ProgramFiles%\NetBeans*" "%ProgramFiles%\Apache NetBeans*" "%LOCALAPPDATA%\Programs\NetBeans*") do for %%N in ("%%~fD\netbeans\bin\netbeans64.exe" "%%~fD\bin\netbeans64.exe" "%%~fD\netbeans\bin\netbeans.exe" "%%~fD\bin\netbeans.exe") do if exist "%%~fN" set "CHAT_IDE=%%~fN"
if not defined CHAT_IDE goto :manual
start "" "%CHAT_IDE%" --open "%CD%"
if errorlevel 1 goto :manual
popd
exit /b 0
:manual
<nul set /p "=%CD%" | clip
echo In NetBeans apri File - Open Project e incolla il percorso con Ctrl+V.
echo Cartella del progetto: "%CD%"
echo In alternativa trascina netbeans64.exe sopra questo file.
pause
exit /b 0
:missing
echo Estrai l'intero ZIP e riprova.
pause
exit /b 1
