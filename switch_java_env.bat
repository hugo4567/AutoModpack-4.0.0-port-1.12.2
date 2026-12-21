@echo off
REM Script pour basculer entre Java 8 et Java 17
echo AutoModpack - Sélection de l'environnement Java
echo.
echo 1. Environnement de compilation Minecraft (Java 8)
echo 2. Environnement de développement (Java 17)
echo.

choice /c 12 /n /m "Choisissez l'environnement (1 ou 2): "

if errorlevel 2 (
    echo.
    echo Configuration pour l'environnement de développement (Java 17)...
    
    REM Vérifier que Java 17 est disponible
    if not exist "C:\Program Files\Java\jdk-17\bin\java.exe" (
        echo.
        echo ⚠️ ERREUR: Java 17 non trouvé à l'emplacement: C:\Program Files\Java\jdk-17
        echo Téléchargez et installez Java 17 depuis:
        echo https://adoptium.net/temurin/releases/?version=17
        pause
        exit /b 1
    )
    
    REM Définition des variables d'environnement pour Java 17
    set JAVA_HOME=C:\Program Files\Java\jdk-17
    set PATH=C:\Program Files\Java\jdk-17\bin;%PATH%
    
    echo.
    echo ✓ Variables d'environnement définies pour Java 17
    echo   JAVA_HOME=%JAVA_HOME%
    echo.
    echo Pour ouvrir un terminal avec ces paramètres, exécutez:
    echo   terminal_java17.bat
    
    echo @echo off > terminal_java17.bat
    echo set JAVA_HOME=C:\Program Files\Java\jdk-17 >> terminal_java17.bat
    echo set PATH=C:\Program Files\Java\jdk-17\bin;%%PATH%% >> terminal_java17.bat
    echo echo. >> terminal_java17.bat
    echo echo Environnement Java 17 activé >> terminal_java17.bat
    echo java -version >> terminal_java17.bat
    echo echo. >> terminal_java17.bat
    echo cmd /k >> terminal_java17.bat
    
) else (
    echo.
    echo Configuration pour l'environnement de compilation Minecraft (Java 8)...
    
    REM Vérifier que Java 8 est disponible
    if not exist "C:\Users\hugo4\Documents\automodpack2\jdk8\bin\java.exe" (
        echo.
        echo ⚠️ ERREUR: Java 8 non trouvé à l'emplacement: C:\Users\hugo4\Documents\automodpack2\jdk8
        pause
        exit /b 1
    )
    
    REM Définition des variables d'environnement pour Java 8
    set JAVA_HOME=C:\Users\hugo4\Documents\automodpack2\jdk8
    set PATH=C:\Users\hugo4\Documents\automodpack2\jdk8\bin;%PATH%
    
    echo.
    echo ✓ Variables d'environnement définies pour Java 8
    echo   JAVA_HOME=%JAVA_HOME%
    echo.
    echo Pour ouvrir un terminal avec ces paramètres, exécutez:
    echo   terminal_java8.bat
    
    echo @echo off > terminal_java8.bat
    echo set JAVA_HOME=C:\Users\hugo4\Documents\automodpack2\jdk8 >> terminal_java8.bat
    echo set PATH=C:\Users\hugo4\Documents\automodpack2\jdk8\bin;%%PATH%% >> terminal_java8.bat
    echo echo. >> terminal_java8.bat
    echo echo Environnement Java 8 activé >> terminal_java8.bat
    echo java -version >> terminal_java8.bat
    echo echo. >> terminal_java8.bat
    echo cmd /k >> terminal_java8.bat
)

echo.
java -version
echo.

pause
