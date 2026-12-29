# Kotokoto

Les recettes de famille, dans un carnet Android qui marche sans compte et sans réseau.

## Où en est l'app

Version 0.7.0 : on peut écrire, lire, corriger et supprimer des recettes. L'app suggère l'unité de chaque ingrédient. Un essai de dictée existe dans l'app de test.
Il n'y a encore ni export ni sauvegarde : ils arrivent dans l'incrément 2.
L'historique est dans [CHANGELOG.md](CHANGELOG.md).

## Organisation

| Dossier | Contenu |
| --- | --- |
| `core` | Règles métier en Kotlin pur, sans Android |
| `app` | Interface (Jetpack Compose, Material 3) et données |
| `docs` | [Traçabilité des tests](docs/TRACABILITE.md), [signature](docs/SIGNATURE.md) |

Les textes sont dans `app/src/main/res/values/strings.xml`, les couleurs dans `app/src/main/kotlin/app/kotokoto/ui/Theme.kt`.

Les recettes sont dans une base Room. Son schéma est suivi dans `app/schemas` : tout changement demande une migration testée.

## Compiler et tester

Il faut un JDK 21 et le SDK Android 37.2.

```
./gradlew test lintDebug assembleDebug
```

Les tests d'écran déposent des images dans `app/build/captures`.

## Essai de dictée

Il n'existe que dans l'app de test (`app/src/debug`). L'app publiée ne demande ni le micro ni le réseau, et la CI le vérifie.

- La voix enregistrée part chez Google, en une seule demande par dictée (Gemini 3.8 Flash). L'essai a montré que transcrire d'abord sur le téléphone n'apportait rien.
- Sans clé, « Dicter une recette » est grisée et explique comment en obtenir une.
- Chaque personne saisit sa propre clé Gemini dans les réglages. Elle est chiffrée par le téléphone et n'apparaît ni dans le code, ni dans les journaux, ni dans une sauvegarde.
- Les échanges avec Gemini (`core/dictation`) serviront à la vraie dictée. Le reste sera supprimé après l'essai.

## Livraison

- Chaque PR lance tous les tests.
- Chaque fusion avec un nouveau `versionName` publie une Release avec l'app signée et l'app de test.
- L'app de test (`app.kotokoto.debug`) s'installe à côté de l'app, avec ses propres données.
