@echo off
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
  echo Necesitas Node.js 18 o superior instalado.
  pause
  exit /b 1
)

if "%~1"=="" (
  node tools\build-cosmetics.js all
) else (
  node tools\build-cosmetics.js %1
)
pause
