# Guide d'installation de l'environnement de développement pour AutoModpack 1.12.2

Ce guide vous montre comment configurer votre environnement de développement pour travailler sur AutoModpack pour Minecraft 1.12.2 avec VS Code sans dépendre de plugins externes comme Stonecutter.

## Configuration VS Code (Mise à jour)

### Prérequis

1. **Java 8** installé sur votre système (obligatoire pour Forge 1.12.2)
   - Téléchargez depuis [AdoptOpenJDK](https://adoptium.net/temurin/releases/?version=8)
   - Ou utilisez une installation existante
   - Définissez la variable d'environnement `JAVA8_HOME` pointant vers votre installation Java 8

2. **Visual Studio Code** avec les extensions Java recommandées:
   - [Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack)
   - [Gradle for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-gradle)
   - [Debugger for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-debug)

### Méthode de configuration rapide

1. **Exécutez le script `setup_vscode.bat`**
   - Ce script génère automatiquement les configurations nécessaires pour VS Code
   - Il crée tous les fichiers requis dans le dossier `.vscode` sans dépendre de Stonecutter

2. **Ouvrez le dossier dans VS Code**
   ```
   code "C:\Users\hugo4\Documents\automodpack2\AutoModpack-4.0.0-beta13\versions\1.12.2-forge"
   ```

### Configuration manuelle (alternative)

Si vous préférez configurer manuellement:

1. **Générez les fichiers de configuration VS Code**
   ```
   ./gradlew genVSCodeRuns
   ```
   
2. **Ouvrez le dossier dans VS Code**
   ```
   code "C:\Users\hugo4\Documents\automodpack2\AutoModpack-4.0.0-beta13\versions\1.12.2-forge"
   ```

## Utilisation

Une fois VS Code configuré, vous pouvez:

1. **Compiler le projet**
   - Utilisez la tâche `Build Project`
   - Ou exécutez `./gradlew build` dans le terminal

2. **Lancer Minecraft en mode développement**
   - Utilisez la configuration de lancement `Run Minecraft Client`
   - Alternative: exécutez la tâche `Run Client`

3. **Lancer un serveur de test**
   - Utilisez la configuration de lancement `Run Minecraft Server`
   - Alternative: exécutez la tâche `Run Server`

4. **Installer le mod dans votre dossier Minecraft**
   - Exécutez la tâche `Install To Minecraft`

## Résolution des problèmes

Si vous rencontrez des problèmes avec VS Code:

1. **Vérifiez votre version Java**
   - Assurez-vous que Java 8 est correctement installé et configuré
   - Vérifiez les chemins dans `.vscode/settings.json`

2. **Régénérez les configurations**
   - Supprimez le dossier `.vscode` et relancez `setup_vscode.bat`
   - Ou exécutez manuellement `./gradlew genVSCodeRuns`

## Configuration avec IntelliJ IDEA

Si vous préférez utiliser IntelliJ IDEA :

1. **Exécutez la tâche `genIntellijRuns`**
   ```
   gradlew genIntellijRuns
   ```

2. **Ouvrez le projet dans IntelliJ IDEA**
   - Ouvrez IntelliJ IDEA
   - Sélectionnez "Open" et choisissez le dossier du mod
   - Assurez-vous d'utiliser Java 8 pour le projet

3. **Testez la configuration**
   - Utilisez la configuration de lancement "Run Client" pour démarrer le client Minecraft
   - Utilisez la configuration de lancement "Run Server" pour démarrer le serveur Minecraft

## Commandes utiles

- `gradlew build` - Compile le mod
- `gradlew runClient` - Lance le client Minecraft avec le mod
- `gradlew runServer` - Lance un serveur Minecraft avec le mod
- `gradlew installToMinecraft` - Installe le mod dans votre dossier .minecraft

## Résolution des problèmes

### Erreur avec le plugin Stonecutter

Si vous rencontrez des erreurs liées au plugin Stonecutter dans `settings.gradle.kts`, utilisez cette approche alternative qui ne dépend pas de ce plugin.

### Erreur "ClassNotFoundException: GradleStart"

Cette erreur est normale si vous essayez de lancer directement les configurations sans avoir exécuté ForgeGradle. Utilisez toujours les tâches Gradle pour lancer le jeu.

### Erreur "Could not initialize class net.minecraftforge.gradle.GradleStartCommon"

Cela indique un problème avec ForgeGradle. Solutions:

1. Assurez-vous d'utiliser Java 8
2. Exécutez `gradlew --refresh-dependencies runClient`

### Problème avec les chemins des fichiers

Si les chemins générés sont incorrects, vous pouvez modifier manuellement les fichiers dans le dossier `.vscode` ou `.idea`.

## Remarques importantes

- **Utilisez toujours Java 8** pour la compilation et l'exécution de Minecraft Forge 1.12.2
- Ne mettez pas à jour Gradle au-delà de la version 4.9 car ForgeGradle 2.3 n'est pas compatible avec les versions plus récentes
- Les scripts et configurations générés sont spécifiques à l'environnement Windows
