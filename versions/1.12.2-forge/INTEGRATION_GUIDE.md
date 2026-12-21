# Guide d'Intégration AutoModpack 1.12.2-Forge

## 📦 Installation

### 1. Placer le JAR
Mettez `automodpack-1.12.2-forge.jar` dans votre dossier `mods/`:
```
.minecraft/mods/automodpack-1.12.2-forge.jar
```

### 2. Vérifier le manifest
Le JAR doit contenir:
```
FMLCorePlugin: pl.skidam.automodpack_loader_core_forge.ForgeLoadingPlugin
```

### 3. Préparation des fichiers
Créez les répertoires:
- `mods/` (téléchargement des mods)
- `config/automodpack/` (configurations)

## 🔧 Configuration

### Fichier: `config/automodpack/automodpack_client.json`

```json
{
  "enabled": true,
  "selectedModpack": "NomDuModpack",
  "installedModpacks": {
    "NomDuModpack": "https://example.com/modpack.json"
  },
  "autoUpdate": true,
  "selfUpdater": false,
  "showChangelogOnUpdate": true
}
```

**Paramètres:**
- `enabled`: Active/désactive AutoModpack
- `selectedModpack`: Modpack à charger au démarrage
- `installedModpacks`: Map (nom → URL) des modpacks disponibles
- `autoUpdate`: Met à jour le modpack automatiquement
- `selfUpdater`: Met à jour AutoModpack (désactivé pour 1.12.2)
- `showChangelogOnUpdate`: Affiche le changelog après mise à jour

### Format du JSON de Modpack

Hébergez cette structure JSON sur un serveur web:

```json
{
  "modpackName": "ExempleModpack",
  "mcVersion": "1.12.2",
  "modpackVersion": "1.2.0",
  "description": "Un modpack exemple avec plusieurs mods",
  "mods": [
    {
      "name": "mod1-1.0.jar",
      "url": "https://example.com/files/mod1-1.0.jar",
      "sha1": "aabbccdd1111222233334444555566667777888899",
      "required": true
    },
    {
      "name": "mod2-optional.jar",
      "url": "https://example.com/files/mod2-optional.jar",
      "sha1": "bbccddee2222333344445555666677778888999900",
      "required": false
    }
  ],
  "configs": [
    {
      "path": "config/mod1.cfg",
      "url": "https://example.com/files/mod1.cfg",
      "sha1": "ccddeeee3333444455556666777788889999000011",
      "editable": true
    },
    {
      "path": "config/mods/mod2.conf",
      "url": "https://example.com/files/mod2.conf",
      "sha1": "ddeeeeee4444555566667777888889999900001111",
      "editable": false
    }
  ]
}
```

**Structure:**
- `mods`: Liste des fichiers MOD à télécharger
  - `name`: Nom du fichier (utilisé pour comparaison locale)
  - `url`: URL complète HTTP/HTTPS
  - `sha1`: Hash SHA-1 pour vérification d'intégrité
  - `required`: Si `true`, bloque le démarrage sans ce mod

- `configs`: Liste des fichiers de configuration
  - `path`: Chemin relatif depuis `.minecraft/`
  - `url`: URL de téléchargement
  - `sha1`: Hash SHA-1
  - `editable`: Si `true`, utilisateur peut modifier le fichier

## 🔐 Calculer les SHA-1

### Windows (PowerShell)
```powershell
$file = "C:\path\to\file.jar"
$hash = [System.Security.Cryptography.SHA1]::Create().ComputeHash([IO.File]::ReadAllBytes($file))
[System.BitConverter]::ToString($hash).Replace("-","").ToLower()
```

### Linux/Mac
```bash
sha1sum /path/to/file.jar
# ou
openssl sha1 /path/to/file.jar
```

### Python
```python
import hashlib
with open('file.jar', 'rb') as f:
    print(hashlib.sha1(f.read()).hexdigest())
```

## 📋 Fichiers de Logs

Les messages AutoModpack se trouvent dans:
- `logs/latest.log`
- Pattern: `[AutoModpack]`

**Niveaux de log:**
- `INFO`: Opérations normales
- `WARN`: Avertissements (fichier non trouvé, etc.)
- `ERROR`: Erreurs graves

## 🔍 Dépannage

### Le mod n'apparaît pas dans la liste FML

**Cause:** Manifest incorrect  
**Solution:** Vérifier que le JAR contient `FMLCorePlugin: pl.skidam.automodpack_loader_core_forge.ForgeLoadingPlugin`

```bash
# Extraire et vérifier
jar tf automodpack-1.12.2-forge.jar | grep MANIFEST.MF
unzip -p automodpack-1.12.2-forge.jar META-INF/MANIFEST.MF
```

### Mods ne se téléchargent pas

**Cause:** URL incorrecte ou SHA-1 invalide  
**Solution:**
1. Tester l'URL dans navigateur
2. Vérifier le SHA-1: `sha1sum file.jar`
3. Vérifier les logs dans `logs/latest.log`

### Erreur "Config file not found"

**Cause:** Normal au premier lancement  
**Solution:** AutoModpack crée automatiquement les fichiers au besoin

### Performance lente lors du téléchargement

**Cause:** Connexion internet ou serveur lent  
**Solution:**
- Augmenter timeout dans le code (modifier `TIMEOUT = 30000`)
- Utiliser un CDN plus rapide

## 📡 Implémentation Serveur

Pour une utilisation serveur, créez `config/automodpack/automodpack_server.json`:

```json
{
  "enabled": true,
  "modpackUrl": "https://example.com/modpack.json",
  "autoUpdate": true,
  "selfUpdater": false,
  "forceClientModpack": true
}
```

- `forceClientModpack`: Force tous les clients à utiliser ce modpack

## 🔄 Cycle de Mise à Jour

### Flux Complet

```
1. Démarrage du jeu
   ↓
2. Forge initialise les mods
   ↓
3. AutoModpackForgeMod.preInit() → LoaderManager créé
   ↓
4. Preload.init() démarre
   ↓
5. Config cliente chargée
   ↓
6. ModpackUtils.fetchModpackContent() télécharge le JSON
   ↓
7. Comparaison des versions locales vs distantes
   ↓
8. Si mise à jour: ModpackUpdater télécharge fichiers
   ↓
9. FileDownloadManager (4 threads) télécharge en parallèle
   ↓
10. Vérification SHA-1 de chaque fichier
   ↓
11. ModpackLoader charge les JARs du dossier mods/
   ↓
12. Métadonnées sauvegardées
   ↓
13. Jeu peut démarrer normalement
```

## 🎯 Cas d'Usage

### Modpack Simple
Hébergez quelques mods sans configuration:

```json
{
  "modpackName": "SimplePack",
  "mcVersion": "1.12.2",
  "modpackVersion": "1.0.0",
  "description": "Quelques mods essentiels",
  "mods": [...],
  "configs": []
}
```

### Modpack Avec Configs
Incluez configurations optimisées:

```json
{
  "modpackName": "OptimizedPack",
  "mcVersion": "1.12.2",
  "modpackVersion": "1.0.0",
  "description": "Mods avec configs optimisées",
  "mods": [...],
  "configs": [...]
}
```

### Mods Optionnels
Certains mods peuvent être optionnels:

```json
{
  "name": "optional-mod.jar",
  "url": "...",
  "sha1": "...",
  "required": false
}
```

## 📊 Métadonnées de Modpack

Après installation, AutoModpack créé `mods/modpack_metadata.json`:

```json
{
  "modpackName": "ExempleModpack",
  "mcVersion": "1.12.2",
  "modpackVersion": "1.2.0",
  "description": "...",
  "mods": [...],
  "configs": [...]
}
```

Ceci permet de détecter les mises à jour futures.

## 🚀 Optimisations Possibles

### Augmenter le Nombre de Threads
Dans [FileDownloadManager.java](src/main/java/pl/skidam/automodpack_loader_core_forge/client/FileDownloadManager.java):

```java
// Ligne ~: private static final ExecutorService executor = Executors.newFixedThreadPool(4);
// Changer 4 à 8 pour 8 téléchargements simultanés
private static final ExecutorService executor = Executors.newFixedThreadPool(8);
```

### Augmenter le Timeout
Passer de 30 secondes à 60:

```java
private static final int TIMEOUT = 60000;
```

### Ajouter un Miroir de Téléchargement
Implémenter la logique dans `FileDownloadManager.downloadFile()` pour essayer un miroir si l'URL primaire échoue.

## 📞 Support

Pour des questions ou problèmes:
1. Vérifier les logs: `logs/latest.log`
2. Vérifier le fichier FEATURES.md pour la documentation complète
3. Vérifier que toutes les URLs sont accessibles

---

**Version:** 4.0.0-beta13-for-1.12.2
