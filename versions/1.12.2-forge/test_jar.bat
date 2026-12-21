@echo off
REM Script de test AutoModpack 1.12.2-Forge
REM Vérifie que le JAR compilé contient tous les fichiers nécessaires

setlocal enabledelayedexpansion

echo ========================================
echo AutoModpack 1.12.2-Forge - Test Script
echo ========================================
echo.

REM Vérifier que le JAR existe
if not exist "build\libs\automodpack-1.12.2-forge.jar" (
    echo ERROR: Le JAR compilé n'existe pas!
    echo Compilez d'abord avec: gradlew clean build
    exit /b 1
)

echo ✓ JAR trouvé: build\libs\automodpack-1.12.2-forge.jar

REM Afficher la taille du JAR
for /f %%A in ('dir /b "build\libs\automodpack-1.12.2-forge.jar"') do (
    for /f %%B in ('powershell -Command "[io.file]::new(\"build\libs\automodpack-1.12.2-forge.jar\").length / 1KB"') do (
        echo  Taille: %%B KB
    )
)

echo.
echo Vérification des fichiers dans le JAR...
echo.

REM Vérifier les fichiers principaux dans le JAR
for %%F in (
    "META-INF/MANIFEST.MF"
    "pl/skidam/automodpack_loader_core_forge/AutoModpackForgeMod.class"
    "pl/skidam/automodpack_loader_core_forge/ForgeLoadingPlugin.class"
    "pl/skidam/automodpack_loader_core_forge/loader/LoaderManager.class"
    "pl/skidam/automodpack_loader_core_forge/client/FileDownloadManager.class"
    "pl/skidam/automodpack_loader_core_forge/client/ModpackUpdater.class"
    "pl/skidam/automodpack_loader_core_forge/client/ModpackUtils.class"
    "pl/skidam/automodpack_loader_core_forge/config/ConfigManager.class"
    "pl/skidam/automodpack_loader_core_forge/loader/ModpackLoader.class"
    "pl/skidam/automodpack_loader_core_forge/updater/SelfUpdater.class"
    "pl/skidam/automodpack_loader_core_forge/screen/ScreenManager.class"
    "pl/skidam/automodpack_loader_core_forge/preload/Preload.class"
) do (
    jar tf build\libs\automodpack-1.12.2-forge.jar | findstr %%F >nul 2>&1
    if !errorlevel! equ 0 (
        echo ✓ %%F
    ) else (
        echo ✗ MANQUANT: %%F
    )
)

echo.
echo Vérification du MANIFEST...
powershell -Command "
    [System.IO.Compression.ZipFile]::OpenRead('build\libs\automodpack-1.12.2-forge.jar') | ForEach-Object {
        $_.Entries | Where-Object { $_.Name -eq 'MANIFEST.MF' } | ForEach-Object {
            $stream = $_.Open()
            $reader = New-Object System.IO.StreamReader($stream)
            $manifest = $reader.ReadToEnd()
            $reader.Close()
            Write-Host `$manifest
        }
    }
"

echo.
echo ========================================
echo Test Terminé
echo ========================================
echo.
echo Pour installer, copiez le JAR vers:
echo .minecraft\mods\automodpack-1.12.2-forge.jar
echo.

endlocal
