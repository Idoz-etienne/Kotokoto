# Kotokoto

Les recettes de famille, dans un carnet Android qui marche sans compte et sans réseau.

## Où en est l'app

Version 0.2.0 : le premier carnet. On peut écrire, lire, corriger et supprimer des recettes.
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

## Livraison

- Chaque PR lance tous les tests.
- Chaque fusion avec un nouveau `versionName` publie une Release avec l'app signée et l'app de test.
- L'app de test (`app.kotokoto.debug`) s'installe à côté de l'app, avec ses propres données.
