@echo off
REM Starts the Flask AI service on port 5000.
REM The chatbot, question generator and lesson generator all call this service;
REM when it is not running the app falls back to canned replies.
cd /d "%~dp0"

if exist "venv\Scripts\python.exe" (
  echo Starting AI service with venv...
  "venv\Scripts\python.exe" run.py
) else if exist ".venv\Scripts\python.exe" (
  echo Starting AI service with .venv...
  ".venv\Scripts\python.exe" run.py
) else (
  echo No virtual environment found. Create one first:
  echo   python -m venv venv
  echo   venv\Scripts\pip install -r requirements.txt
  pause
  exit /b 1
)

pause
