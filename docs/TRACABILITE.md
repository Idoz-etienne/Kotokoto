# Tests et user stories

Tous les tests ci-dessous forment la régression : la CI les lance à chaque PR. Le nom de chaque test système commence par sa user story.

| US | Ce qui est vérifié | Tests |
| --- | --- | --- |
| US-01 | Thème du téléphone, recettes conservées à la fermeture | `HomeScreenTest`, `RecipeRepositoryTest`, `NotebookTest` |
| US-02 | Titre seul, tous les champs, titre manquant, ordre des lignes, question en quittant, saisie conservée | `NotebookTest`, `RecipeTest`, `AutoSaveTest` |
| US-03 | Carnet vide, tri, résumé, lecture, champs vides cachés, textes des ingrédients et des durées | `NotebookTest`, `HomeScreenTest`, `RecipeTest`, `RecipeTextTest` |
| US-04 | Enregistrement automatique, « Annuler » 5 secondes, retour immédiat, titre effacé | `NotebookTest`, `AutoSaveTest` |
| US-05 | Confirmation, suppression, correction en attente ignorée | `NotebookTest` |

## Non couvert par les tests

À vérifier sur le téléphone à chaque version :

- US-01 : installation par-dessus une version précédente, recettes conservées.
- US-02 : confort du déplacement au doigt et de la saisie avec le clavier Samsung.
