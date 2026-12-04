@echo off
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
  py -m venv .venv
  if errorlevel 1 (echo Errore: installa Python e riprova.& pause & exit /b 1)
  ".venv\Scripts\python.exe" -m pip install -r requirements.txt
  if errorlevel 1 (echo Errore durante installazione Flask.& pause & exit /b 1)
)
set PORT=8091
echo Apri http://127.0.0.1:8091 nel browser.
".venv\Scripts\python.exe" app.py
pause
