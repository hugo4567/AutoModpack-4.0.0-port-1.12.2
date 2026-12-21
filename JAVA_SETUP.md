# Configuration Java pour le développement AutoModpack

## Contexte du problème

AutoModpack pour Minecraft 1.12.2 avec Forge nécessite **Java 8** pour fonctionner correctement. Cependant, certains outils de développement modernes (comme Gradle ou les extensions Java de VS Code) nécessitent **Java 17** ou une version plus récente.

## Configuration des versions Java

Les modules du projet n'ont pas tous la même version Java :

- **Java 8** pour le mod Forge 1.12.2
- **Java 17** pour le module `core`, les tests et les outils de développement

## Configuration des fichiers

### Fichier `versions/1.12.2-forge/gradle.properties`

Ce fichier configure Java 8 pour la compilation et l'exécution du mod spécifique à Minecraft 1.12.2.

### Configuration VS Code (dossier `.vscode`)

Les fichiers de configuration dans le dossier `.vscode` permettent à l'IDE d'utiliser Java 17 pour les fonctionnalités d'édition avancées. La compilation du module `core` se fait avec Java 17 ; seul le module Forge 1.12.2 conserve Java 8.

## Comment utiliser cette configuration

### Pour le développement dans VS Code

1. Assurez-vous que **Java 17** est installé sur votre système
2. Ouvrez le projet dans VS Code avec les extensions Java recommandées
3. VS Code utilisera Java 17 pour l'analyse du code et les tests du module `core`

### Pour les tests du module core

Utilisez un JDK 17 pour Gradle, puis lancez :

```powershell
.\gradlew.bat :core:test
```

Le mod Forge 1.12.2 doit toujours être lancé avec Java 8.

## Résolution des problèmes

Si vous rencontrez des erreurs liées à la version Java :

- **Erreur "Dependency requires at least JVM runtime version 17"** : Assurez-vous que l'IDE utilise Java 17
- **Erreur "Unsupported class file major version 61"** : l'outil qui lit la classe doit utiliser Java 17 ; Java 8 reste réservé au module Forge 1.12.2

## Remarque importante

Les mods Forge pour Minecraft 1.12.2 requièrent strictement Java 8. Les versions plus récentes de Java peuvent causer des problèmes de compatibilité lors de l'exécution.
