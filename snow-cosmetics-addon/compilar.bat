@echo off
setlocal
cd /d "%~dp0"

echo ==========================================
echo       SNOW CLIENT - COSMETICS ADDON
echo ==========================================
echo.

if exist "D:\Gradle\gradle-9.2.1\bin\gradle.bat" (
    set "GRADLE_CMD=D:\Gradle\gradle-9.2.1\bin\gradle.bat"
) else (
    where gradle >nul 2>nul
    if errorlevel 1 (
        echo ERROR: No se encontro Gradle.
        echo Instala Gradle 9.2.1 y JDK 21.
        pause
        exit /b 1
    )
    set "GRADLE_CMD=gradle"
)

echo Usando:
call "%GRADLE_CMD%" --version
if errorlevel 1 (
    echo ERROR: Gradle no pudo iniciar.
    pause
    exit /b 1
)

echo.
echo Compilando con Java 21 y Gradle 9.2.1...
call "%GRADLE_CMD%" --no-daemon clean build
if errorlevel 1 (
    echo.
    echo ERROR: La compilacion fallo. Revisa el log anterior.
    pause
    exit /b 1
)

if not exist "..\assets\snowcosmetics" mkdir "..\assets\snowcosmetics"
copy /Y "build\libs\snow-cosmetics-1.21.1-1.0.0.jar" "..\assets\snowcosmetics\snow-cosmetics-1.21.1.jar"
if errorlevel 1 (
    echo ERROR: Compilo, pero no se pudo copiar el JAR.
    pause
    exit /b 1
)

echo.
echo LISTO: JAR compilado y copiado a assets\snowcosmetics\
pause
endlocal
