@echo off
echo Configuration de l'environnement de developpement ForgeGradle pour AutoModpack 1.12.2
echo ====================================================================
echo.

REM Vérification de Java
echo Verification de Java...
java -version 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo Java n'est pas installe ou n'est pas dans le PATH.
    echo Veuillez installer Java 8 et reessayer.
    pause
    exit /b 1
)

REM Vérification de la version Java
java -version 2>&1 | findstr "1.8"
if %ERRORLEVEL% NEQ 0 (
    echo ATTENTION: Vous n'utilisez probablement pas Java 8.
    echo Forge 1.12.2 requiert Java 8 pour fonctionner correctement.
    echo.
    choice /C YN /M "Voulez-vous continuer quand meme"
    if %ERRORLEVEL% EQU 2 exit /b 1
)

echo.
echo Configuration de l'environnement de dev avec ForgeGradle...
echo.

REM Préparation des dépendances ForgeGradle
mkdir buildSrc\main\groovy\com\automodpack\dev 2>nul
echo package com.automodpack.dev > buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo. >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo import org.gradle.api.Plugin >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo import org.gradle.api.Project >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo. >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo public class DevPlugin implements Plugin^<Project^> { >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo     @Override >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo     void apply(Project project) { >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo         println "Configuration de l'environnement de developpement pour AutoModpack..." >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo     } >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy
echo } >> buildSrc\main\groovy\com\automodpack\dev\DevPlugin.groovy

echo plugins {>> buildSrc\build.gradle
echo     id 'groovy' >> buildSrc\build.gradle
echo } >> buildSrc\build.gradle
echo. >> buildSrc\build.gradle
echo repositories { >> buildSrc\build.gradle
echo     mavenCentral() >> buildSrc\build.gradle
echo     maven { url = 'https://maven.minecraftforge.net/' } >> buildSrc\build.gradle
echo } >> buildSrc\build.gradle
echo. >> buildSrc\build.gradle
echo dependencies { >> buildSrc\build.gradle
echo     implementation gradleApi() >> buildSrc\build.gradle
echo     implementation localGroovy() >> buildSrc\build.gradle
echo     // Dependencies for ForgeGradle >> buildSrc\build.gradle
echo     implementation 'net.minecraftforge.gradle:ForgeGradle:2.3.4' >> buildSrc\build.gradle
echo } >> buildSrc\build.gradle

echo.
echo Installation de ForgeGradle et configuration du projet...

REM Exécution de Gradle pour installer les dépendances et créer les tâches
call gradlew.bat --no-daemon -q 

echo.
echo Configuration terminée!
echo.
echo Vous pouvez maintenant utiliser les commandes suivantes:
echo.
echo   gradlew runClient    - Lance un client Minecraft avec le mod
echo   gradlew runServer    - Lance un serveur Minecraft avec le mod
echo   gradlew build        - Compile le mod
echo.
echo Pour le développement dans un IDE (IntelliJ ou Eclipse):
echo.
echo   gradlew genIntellijRuns  - Configure IntelliJ IDEA
echo   gradlew eclipse          - Configure Eclipse
echo.

pause
