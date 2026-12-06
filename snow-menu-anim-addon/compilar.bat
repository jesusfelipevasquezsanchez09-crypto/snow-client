@echo off
cd /d "%~dp0"
where gradle >nul 2>nul
if errorlevel 1 (
  echo Necesitas Gradle 9.2 o superior y JDK 21 instalados.
  pause
  exit /b 1
)
call gradle build
if errorlevel 1 (
  pause
  exit /b 1
)
if not exist "..\assets\snowmenuanim" mkdir "..\assets\snowmenuanim"
copy /Y "build\libs\snow-menu-anim-1.21.1-2.4.0.jar" "..\assets\snowmenuanim\snow-menu-anim-1.21.1.jar"
echo Listo: jar copiado a assets\snowmenuanim\
pause
