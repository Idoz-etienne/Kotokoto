# Kotokoto

Les recettes de famille, dans un carnet Android qui marche sans compte et sans réseau.

## Où en est l'app

Version 0.13.0 : on peut écrire, lire, chercher, corriger, supprimer, exporter et importer des recettes. L'app suggère l'unité de chaque ingrédient. Dans l'app de test, on peut aussi dicter une recette, la relire et l'enregistrer dans le carnet.
L'historique est dans [CHANGELOG.md](CHANGELOG.md).

## Organisation

| Dossier | Contenu |
| --- | --- |
| `core` | Règles métier en Kotlin pur, sans Android |
| `app` | Interface (Jetpack Compose, Material 3) et données |
| `docs` | [Traçabilité des tests](docs/TRACABILITE.md), [signature](docs/SIGNATURE.md) |

Les textes sont dans `app/src/main/res/values/strings.xml`, les couleurs dans `app/src/main/kotlin/app/kotokoto/ui/Theme.kt`.

Les recettes sont dans une base Room. Son schéma est suivi dans `app/schemas` : tout changement demande une migration testée.

## Export, import et sauvegarde

- Le fichier d'export est décrit dans `core/src/main/kotlin/app/kotokoto/core/RecipeFile.kt`. `core/src/test/resources/export-v1.json` en est un exemple figé : un ancien fichier doit toujours rester lisible.
- L'import ajoute et n'écrase jamais. Les règles de comparaison sont dans `RecipeImport.kt`, au même endroit.
- La sauvegarde d'Android ne prend que la base du carnet et les réglages (`data_extraction_rules.xml` et `backup_rules.xml`, à changer ensemble).

## Police du nom

Le nom de l'app est écrit en Baloo 2 Bold (licence SIL OFL 1.1, dans `app/src/main/assets/licences`). Le fichier ne contient que les lettres de « Kotokoto », avec une hauteur de ligne réduite : changer le nom demande de le refaire. Tout le reste utilise la police du téléphone.

## Compiler et tester

Il faut un JDK 21 et le SDK Android 37.2.

```
./gradlew test lintDebug assembleDebug
```

Les tests d'écran déposent des images dans `app/build/captures`.

## Dictée

Elle n'existe pour l'instant que dans l'app de test (`app/src/debug`). L'app publiée ne demande ni le micro ni le réseau, et la CI le vérifie.

- La voix enregistrée part chez Google, en une seule demande par dictée (Gemini 3.8 Flash). L'essai a montré que transcrire d'abord sur le téléphone n'apportait rien.
- Si Gemini est indisponible, l'app fait trois tentatives, espacées de 2 minutes, tant qu'elle reste ouverte (`Attempts.kt`). Les autres échecs ne sont jamais redemandés seuls.
- Sans clé, « Dicter une recette » est grisée et explique comment en obtenir une.
- Chaque personne saisit sa propre clé Gemini dans les réglages. Elle est chiffrée par le téléphone et n'apparaît ni dans le code, ni dans les journaux, ni dans une sauvegarde.
- Une seule dictée est gardée à la fois, dans le dossier privé de l'app (`DictationStore.kt`). Elle ne part ni dans l'export, ni dans la sauvegarde. Elle est effacée quand la recette entre dans le carnet.
- La relecture utilise le formulaire habituel (`EditorViewModel`), avec un brouillon gardé à côté de la dictée (`ReviewedDraft`).

## Livraison

- Chaque PR lance tous les tests.
- Chaque fusion avec un nouveau `versionName` publie une Release avec l'app signée et l'app de test.
- L'app de test (`app.kotokoto.debug`) s'installe à côté de l'app, avec ses propres données.
