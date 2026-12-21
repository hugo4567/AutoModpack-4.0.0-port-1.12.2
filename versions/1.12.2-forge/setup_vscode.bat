@echo off
echo Configuration de l'environnement VS Code pour AutoModpack 1.12.2-forge
echo ===============================================================
echo.

REM Vérification de Java
echo Verification de la version Java...
java -version

echo.
echo Génération des configurations VS Code...
echo.

REM Exécution de la tâche genVSCodeRuns
call gradlew genVSCodeRuns

echo.
echo Configuration terminée!
echo.
echo Vous pouvez maintenant ouvrir le dossier dans VS Code:
echo   code "%~dp0"
echo.

pause
