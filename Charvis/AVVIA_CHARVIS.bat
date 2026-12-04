@echo off
setlocal EnableExtensions DisableDelayedExpansion
title Charvis
pushd "%~dp0" || goto :failed
if not exist "dist\Charvis.jar" goto :missing
if not exist "lib\gson-2.11.0.jar" goto :missing
set "CHAT_JAVA="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "CHAT_JAVA=%JAVA_HOME%\bin\java.exe"
if not defined CHAT_JAVA for %%J in (java.exe) do set "CHAT_JAVA=%%~$PATH:J"
if not defined CHAT_JAVA goto :nojava
"%CHAT_JAVA%" -Dfile.encoding=UTF-8 -jar "dist\Charvis.jar"
if errorlevel 1 goto :failed
popd
exit /b 0
:missing
echo Estrai tutto lo ZIP in una cartella prima di avviare Charvis.
goto :stop
:nojava
echo Java non trovato. Installa JDK 21 a 64 bit e riapri questo file.
goto :stop
:failed
echo Avvio non riuscito. Controlla il messaggio sopra e la versione di Java.
if defined CHAT_JAVA "%CHAT_JAVA%" -version
:stop
pause
exit /b 1
