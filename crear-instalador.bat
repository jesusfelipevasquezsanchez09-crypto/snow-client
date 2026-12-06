@echo off
setlocal
cd /d "%~dp0"
rem Snow Client (Tauri 2 + Rust). La version Electron se compila con crear-instalador-electron.bat
set ELECTRON_RUN_AS_NODE=
node tools\build-tauri-installer.js %* || goto :err
pause
exit /b 0
:err
echo.
echo ERROR: algo fallo. Revisa los mensajes de arriba.
pause
exit /b 1
