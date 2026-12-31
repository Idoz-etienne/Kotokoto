# Tests et user stories

Tous les tests ci-dessous forment la régression : la CI les lance à chaque PR. Le nom de chaque test système commence par sa user story.

| US | Ce qui est vérifié | Tests |
| --- | --- | --- |
| US-01 | Thème du téléphone, recettes conservées à la fermeture et au changement de version de la base | `HomeScreenTest`, `RecipeRepositoryTest`, `NotebookTest` |
| US-02 | Titre seul, tous les champs, fourchette de personnes, titre manquant, ordre des lignes, question en quittant, saisie conservée, clavier fermé en touchant à côté, saisie en cours juste au-dessus du clavier, ligne validée en touchant à côté, « Suivant » ajoute une ligne | `SearchTest`, `KeyboardTest`, `NotebookTest`, `RecipeTest`, `ServingsTest`, `AutoSaveTest` |
| US-03 | Carnet vide, tri, résumé, lecture, champs vides cachés, textes des ingrédients et des durées | `NotebookTest`, `HomeScreenTest`, `RecipeTest`, `RecipeTextTest` |
| US-04 | Enregistrement automatique, texte enregistré en quittant son champ, en rangeant le clavier ou en quittant l'app, « Annuler » 5 secondes, retour immédiat, titre effacé | `NotebookTest`, `KeyboardTest`, `AutoSaveTest` |
| US-05 | Confirmation, suppression, correction en attente ignorée | `NotebookTest` |
| US-06 | Essai de dictée, terminé et retiré en 0.12.0 | |
| US-07 | Titre, ingrédient ou auteur, accents, majuscules et pluriel ignorés, raison affichée, aucun résultat, recherche gardée au retour, clavier fermé en touchant à côté | `RecipeSearchTest`, `SearchTest` |
| US-08 | Catégories du carnet seulement, seules ou avec un mot, catégorie devenue vide | `RecipeSearchTest`, `SearchTest` |
| US-09 | Écran allumé sur une recette, et seulement là | `SearchTest` |
| US-10 | Contenu et nom du fichier, enregistrement, échec d'écriture, abandon, envoi du carnet, envoi d'une recette en texte ou en fichier, carnet vide | `RecipeFileTest`, `ExportTest` |
| US-11 | Aperçu, recettes nouvelles, connues et différentes, rien d'écrasé, même fichier importé deux fois, fichier illisible, trop récent ou disparu | `RecipeFileTest`, `RecipeImportTest`, `ImportTest` |
| US-12 | Android sauvegarde le carnet et les réglages, rien d'autre | `ExportTest` |
| US-13 | Thème comme le téléphone, clair ou sombre, choix gardé | `SettingsTest` |
| US-14 | App de test : clé vérifiée, gardée, masquée, changée, supprimée après « Changer », guide pour l'obtenir, dictée grisée sans clé | `KeySettingsTest`, `DictationTest`, `DictationPartsTest`, `GeminiMessagesTest` |
| US-15 | App de test : explication montrée une seule fois, avant la première dictée | `DictationTest` |
| US-16 | App de test : rond et boutons, pause, reprise, passage en arrière-plan, limite de 10 minutes, micro refusé ou occupé, quitter une dictée, une seule dictée gardée et retrouvée après la fermeture | `DictationTest`, `DictationStoreTest`, `DictationPartsTest` |
| US-16 | L'app publiée ne demande ni micro ni réseau | étape de la CI |
| US-17 | App de test : carnet utilisable pendant la mise en forme, dictée indisponible avec explication, réponse mise dans le formulaire sans rien inventer, quantités à compléter, réécoute, corrections gardées, enregistrement, dictée effacée ensuite, titre manquant, suppression, recette dictée avec la 0.12.0 | `ReviewedDraftTest`, `ReviewTest`, `GeminiMessagesTest` |
| US-18 | App de test : Gemini indisponible (trois tentatives espacées de 2 minutes, puis relance), limite du jour, pas de réseau, clé refusée ou manquante, dictée sans recette à compléter, réponse trop lente, raison de chaque échec | `AttemptsTest`, `AttemptsInAppTest`, `DictationTest`, `GeminiMessagesTest` |
| US-22 | App de test : dictée en échec supprimée, enregistrement effacé | `DictationTest` |
| US-23 | Liste des unités et noms complets, unité présélectionnée, unités liées, habitudes du carnet, choix à la main conservé, quantité en mots, autre unité, anciennes unités gardées, pluriel, saisie juste au-dessus du clavier | `KeyboardTest`, `IngredientFormTest`, `UnitSuggestionsTest`, `RecipeTextTest` |
| US-24 | Ordre des catégories, Apéritif, anciennes recettes, saisies et dictées en Goûter gardées sans catégorie | `NotebookTest`, `RecipeRepositoryTest`, `RecipeDraftTest`, `DictationStoreTest` |
| US-25 | Réglages en un appui depuis l'accueil, avec l'export et l'import ; une page remplace l'autre sans effet, geste retour d'Android compris | `SettingsTest` |

## Non couvert par les tests

À vérifier sur le téléphone à chaque version :

- US-01 : installation par-dessus une version précédente, recettes conservées.
- US-02 : confort du déplacement au doigt et de la saisie avec le clavier Samsung, tiret du clavier numérique.
- US-07 : place des résultats quand le clavier Samsung est ouvert.
- US-09 : écran vraiment allumé au-delà de la mise en veille du téléphone.
- US-10 : écran Android de choix du dossier, envoi réel par WhatsApp ou par mail.
- US-11 : écran Android de choix du fichier, fichier reçu par WhatsApp ou gardé dans Google Drive.
- US-12 : sauvegarde et restauration réelles par le compte Google.
- US-13 : écran de démarrage, qui suit toujours le téléphone, et lisibilité de la barre d'état.
- US-14 : vraie vérification d'une clé par Google, chiffrement par le téléphone, ouverture du navigateur.
- US-23 : place de la liste des unités à l'écran quand le clavier Samsung est ouvert.
- US-17 : réécoute par le haut-parleur, un casque ou le Bluetooth, et « Recette de » trouvé par le vrai Gemini.
- US-18 : tentatives quand le téléphone est en veille ou sur une autre app.
- US-16 : vrai micro, demande d'autorisation d'Android et retour des réglages du téléphone, compression du son, chiffrement de la clé, vraies réponses de Gemini, appel entrant. Les tests utilisent des faux pour ces points.
