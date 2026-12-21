@echo off
setlocal enabledelayedexpansion

REM Configuration
set JAVA_HOME=C:\Program Files\Java\jdk-17
set MOD_NAME=AutoModpack
set MOD_VERSION=4.0.0-beta13-for-1.12.2
set MOD_ID=automodpack

REM Définir le répertoire courant
cd /d "%~dp0"

echo Building %MOD_NAME% for Minecraft 1.12.2 Forge...

REM Créer les répertoires de compilation
if not exist "build\classes\java\main" mkdir "build\classes\java\main"
if not exist "build\libs" mkdir "build\libs"

REM Compiler le code Java
echo Compiling Java source files...
"%JAVA_HOME%\bin\javac.exe" -source 1.8 -target 1.8 -encoding UTF-8 ^
    -cp "../../core/build/libs/*" ^
    -d "build\classes\java\main" ^
    -sourcepath "src/main/java" ^
    src/main/java/pl/skidam/automodpack_loader_core_forge/*.java ^
    src/main/java/pl/skidam/automodpack_loader_core_forge/loader/*.java ^
    src/main/java/pl/skidam/automodpack_loader_core_forge/utils/*.java ^
    src/main/java/pl/skidam/automodpack_core/*.java

if errorlevel 1 (
    echo Compilation failed!
    exit /b 1
)

REM Copier les ressources
echo Copying resources...
xcopy /E /I /Y "src\main\resources\*" "build\classes\java\main\" >nul

REM Créer le JAR
echo Creating JAR file...
"%JAVA_HOME%\bin\jar.exe" cvfm "build/libs/%MOD_ID%-1.12.2-forge-%MOD_VERSION%.jar" ^
    nul -C "build\classes\java\main" . >nul

if exist "build/libs/%MOD_ID%-1.12.2-forge-%MOD_VERSION%.jar" (
    echo Build successful! JAR created at: build/libs/%MOD_ID%-1.12.2-forge-%MOD_VERSION%.jar
) else (
    echo JAR creation failed!
    exit /b 1
)

endlocal
