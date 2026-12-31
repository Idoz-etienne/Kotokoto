# Historique

## 0.14.0

Dans l'app de test seulement :

- Quand Gemini est indisponible, l'app annonce l'échec et fait deux autres tentatives, espacées de 2 minutes. Après trois échecs, « Relancer » en refait trois.
- Entre deux tentatives, le carnet reste utilisable et l'accueil montre le temps restant.
- Pas de réseau, limite du jour, clé refusée ou manquante, dictée sans recette : chaque écran dit que la dictée est gardée et quoi faire ensuite.
- Une dictée sans recette peut être reprise et complétée.
- Un Gemini trop lent n'est plus annoncé comme une absence de réseau.

## 0.13.1

- Le nombre de personnes accepte une fourchette, « 6-8 ». Le clavier numérique affiche le tiret.
- La fourchette suit la recette partout : lecture, envoi en texte, export, import. Les fichiers déjà exportés restent lisibles.
- App de test : « pour 6 à 8 personnes », dit pendant la dictée, remplit la fourchette.

## 0.13.0

Dans l'app de test seulement :

- La recette dictée se relit dans le formulaire, se corrige et s'enregistre dans le carnet. L'enregistrement de la voix est alors effacé.
- Les quantités qui n'ont pas été dites sont signalées « À compléter ».
- « Recette de » est rempli quand la personne est nommée dans la dictée.
- La dictée se réécoute pendant la relecture.
- Le carnet reste utilisable pendant la mise en forme. L'accueil montre la recette en cours, puis la recette à relire.
- Quitter la relecture propose de garder la recette pour plus tard, corrections comprises.
- Les dictées de l'ancien écran d'essai sont effacées.

Dans les deux apps :

- La ligne ouverte dans une nouvelle recette remonte au-dessus du clavier dans tous les cas.

## 0.12.0

Dans l'app de test seulement :

- « Dicter une recette » ouvre la vraie dictée, à la place de l'essai. Un écran explique une seule fois ce qui part chez Google.
- Toucher le rond commence la dictée, la met en pause ou la reprend, comme le bouton du bas.
- Quitter une dictée demande s'il faut la continuer, la garder ou la supprimer. Une dictée gardée se retrouve sur l'accueil, même après la fermeture de l'app.
- Une seule dictée est gardée à la fois.
- Micro refusé : l'app explique comment l'autoriser et propose d'écrire la recette.
- La recette tirée de la dictée se lit, mais ne s'enregistre pas encore dans le carnet.

## 0.11.4

- L'app de test s'appelle « Kotokoto test » sur le téléphone.

## 0.11.3

- « Suivant », sur le clavier, ajoute un ingrédient après la quantité, et une étape après une étape.

## 0.11.2

- Toucher à côté du formulaire d'un ingrédient ou d'une étape valide la ligne et le ferme. Une ligne vide disparaît.
- « Ajouter un ingrédient » reste visible au-dessus du clavier.
- « Ajouter un ingrédient » et « Ajouter une étape » sont alignés à droite.

## 0.11.1

- Toucher à côté d'un champ, ou une catégorie, ferme le clavier.
- L'ingrédient ou l'étape en cours de saisie remonte en entier juste au-dessus du clavier. « Ajouter une étape » reste visible sous l'étape.
- En correction, un texte s'enregistre, avec son message, seulement quand la saisie quitte le champ.
- Clavier ouvert, « Enregistrer » se cache dans le formulaire pour laisser la place à la saisie.

## 0.11.0

- Recherche sur l'accueil, par titre, ingrédient ou « recette de ». Les accents, les majuscules et le pluriel ne comptent pas.
- Filtre par catégorie, à combiner avec la recherche. Seules les catégories présentes dans le carnet sont proposées.
- L'écran reste allumé tant qu'une recette est ouverte.

## 0.10.2

- Une recette s'envoie en texte ou en fichier, avec deux boutons : WhatsApp ignore le texte joint à un fichier.
- Le geste et le bouton retour d'Android changent aussi de page sans effet.

## 0.10.1

- « Envoyer cette recette » transmet le texte et le fichier ensemble aussi aux apps qui ne lisaient que le fichier.

## 0.10.0

- Les pages changent sans effet, et l'accueil ne reste plus vide un instant au retour.
- « Exporter le carnet » et « Importer des recettes » sont dans les réglages. Une icône ouvre les réglages depuis l'accueil, à la place du menu.
- App de test seulement : « Comment obtenir une clé ? » et « Supprimer la clé » n'apparaissent qu'après « Changer », une fois la clé enregistrée.

## 0.9.0

- « Importer des recettes », dans le menu : l'app montre d'abord ce que contient le fichier, puis ajoute les recettes nouvelles.
- Une recette du carnet n'est jamais remplacée. Si celle du fichier est différente, elle s'ajoute à côté, avec « (importée) » dans son titre.
- « Envoyer cette recette » joint aussi la recette en toutes lettres dans le message.

## 0.8.0

- « Exporter le carnet », dans le menu : tout le carnet dans un fichier, à enregistrer ou à envoyer.
- « Envoyer cette recette », en bas de chaque recette.
- Android sauvegarde le carnet et le thème, si la sauvegarde est activée sur le téléphone. La clé Gemini et les dictées de l'app de test n'en font pas partie.
- Nouvelle icône, un couvercle qui tremble, et une police propre au nom de l'app.

## 0.7.0

- App de test seulement : la dictée n'envoie plus que la voix à Gemini, une seule fois. La transcription par le téléphone disparaît.
- App de test seulement : « Dicter une recette » sur l'accueil, grisée avec une explication tant qu'il n'y a pas de clé.

## 0.6.0

- Menu sur l'accueil, qui mène aux réglages.
- Thème : comme le téléphone, clair ou sombre.
- App de test seulement : la clé Gemini se saisit dans les réglages. Google la vérifie avant qu'elle soit gardée, et un guide montre comment l'obtenir.

## 0.5.0

- Catégories : « Apéritif » arrive en premier, « Goûter » disparaît. Une recette encore classée en Goûter reste dans le carnet, sans catégorie.

## 0.4.0

- Un ingrédient se saisit dans l'ordre : nom, quantité, unité. L'unité se choisit dans une liste, avec son nom complet et son abréviation. La recette n'affiche que l'abréviation.
- Jusqu'à 4 unités suggérées par ingrédient, la première présélectionnée : les habitudes du carnet d'abord, puis les unités liées. Une unité choisie à la main n'est jamais remplacée.
- « Autre unité » permet d'écrire la sienne. Les unités déjà saisies restent telles quelles.
- À la lecture, l'unité s'accorde : « 2 tranches de jambon ».

## 0.3.1

- App de test seulement : essai de dictée. Enregistrement avec pause et reprise, puis comparaison de deux chemins avec Gemini 3.8 Flash : la voix envoyée directement, ou la transcription faite par le téléphone. Avis et bilan.

La 0.3.0, une app de test avec Claude, n'a pas été publiée.

## 0.2.0

- Écrire une recette, avec le titre seul ou tous les champs. Les ingrédients et les étapes se réordonnent par leur poignée.
- Carnet trié par ordre alphabétique et lecture d'une recette, sans les champs vides.
- Corriger une recette : enregistrement automatique, « Annuler » pendant 5 secondes.
- Supprimer une recette, après une confirmation qui dit ce qui sera perdu.

## 0.1.0

- Socle du projet : app Android, thème clair et sombre selon le téléphone, logo.
- Accueil d'un carnet vide.
- Vérifications à chaque PR et publication signée à chaque fusion.
