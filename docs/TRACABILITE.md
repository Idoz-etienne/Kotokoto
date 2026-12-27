# Tests et user stories

Tous les tests ci-dessous forment la régression : la CI les lance à chaque PR.

| US | Ce qui est vérifié | Test |
| --- | --- | --- |
| US-01 | L'app suit le thème du téléphone | `HomeScreenTest` |
| US-03 | Un carnet vide invite à commencer | `HomeScreenTest` |
| US-02, US-03 | Règles d'une recette, tri, textes des ingrédients et des durées | `RecipeTest`, `RecipeTextTest` |

## Non couvert par les tests

- US-01, installation par-dessus une version précédente : à vérifier sur le téléphone à chaque version.
