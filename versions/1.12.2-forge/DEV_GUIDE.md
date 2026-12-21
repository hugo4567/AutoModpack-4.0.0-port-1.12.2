# Guide de configuration pour le développement d'AutoModpack 1.12.2

Ce guide explique comment configurer correctement votre environnement pour développer et tester AutoModpack pour Minecraft 1.12.2.

## Prérequis

Pour développer et tester AutoModpack pour Minecraft 1.12.2, vous aurez besoin de :

- **Java 8 (JDK)** - Requis pour Forge 1.12.2
- **Java 17 (JDK)** - Pour les outils de développement modernes
- **Git** - Pour gérer le code source
- **VS Code** ou IntelliJ IDEA - Environnement de développement

## Configuration de l'environnement

### 1. Configuration pour démarrage rapide

Pour une configuration rapide, suivez ces étapes :

1. **Exécutez `setup_dev.bat`** - Ce script configurera automatiquement l'environnement ForgeGradle
2. **Utilisez la commande `gradlew runClient`** - Pour lancer un client Minecraft avec votre mod

### 2. Configuration de deux versions de Java

AutoModpack nécessite une configuration à double environnement Java :

- **Java 8** : Pour compiler et exécuter le mod (exigé par Forge 1.12.2)
- **Java 17** : Pour les outils de développement modernes

Le script `switch_java_env.bat` à la racine du projet vous permet de basculer entre ces deux versions.

## Commandes principales

Voici les commandes principales pour développer et tester AutoModpack :

- `gradlew build` - Compile le mod
- `gradlew runClient` - Démarre un client Minecraft avec le mod
- `gradlew runServer` - Démarre un serveur Minecraft avec le mod
- `gradlew installToMinecraft` - Installe le mod dans le dossier .minecraft

## Résolution des problèmes

### Erreur "Dependency requires at least JVM runtime version 17"

Cette erreur se produit car certains outils de développement nécessitent Java 17, mais votre environnement utilise Java 8.

**Solution** : 
1. Exécutez `switch_java_env.bat` et sélectionnez l'option 2 (Java 17)
2. Redémarrez VS Code
3. Pour compiler et exécuter, revenez à Java 8

### Erreur "Could not initialize class net.minecraftforge.gradle.GradleStartCommon"

Cette erreur indique un problème avec ForgeGradle.

**Solution** :
1. Exécutez `setup_dev.bat` pour reconfigurer ForgeGradle
2. Essayez de lancer avec `gradlew --refresh-dependencies runClient`

### Erreur "Unable to find method...TaskInputs.file" ou autres erreurs Gradle

Ces erreurs se produisent généralement en raison d'une incompatibilité entre Gradle et ForgeGradle.

**Solution** :
1. Utilisez exactement Gradle 4.9 ou la version fournie avec le wrapper
2. N'utilisez pas de version plus récente de Gradle, car ForgeGradle 2.3 n'est pas compatible

### Erreur "Unsupported class file major version 61" (ou similaire)

Cette erreur se produit lorsqu'une classe a été compilée avec une version de Java plus récente que celle utilisée pour l'exécution.

**Solution** :
1. Assurez-vous d'utiliser Java 8 pour la compilation avec `switch_java_env.bat`
2. Exécutez `gradlew clean` pour effacer les fichiers compilés
3. Recompilez avec `gradlew build`

## Assistance supplémentaire

Si vous rencontrez d'autres problèmes, consultez :

- La documentation officielle de Forge : [https://mcforge.readthedocs.io/](https://mcforge.readthedocs.io/)
- Le forum MinecraftForge : [https://forums.minecraftforge.net/](https://forums.minecraftforge.net/)
- Le Discord AutoModpack : [lien à ajouter]

---

## Configuration avancée pour le développement

### Configuration pour IntelliJ IDEA

1. Exécutez `gradlew genIntellijRuns` pour générer les configurations de lancement
2. Ouvrez le projet dans IntelliJ IDEA
3. Assurez-vous que le projet utilise JDK 1.8 dans les configurations du module

### Configuration pour Eclipse

1. Exécutez `gradlew eclipse` pour générer les fichiers de projet Eclipse
2. Importez le projet dans Eclipse
3. Configurez le projet pour utiliser Java 8 (Properties > Java Compiler > Compiler compliance level: 1.8)
