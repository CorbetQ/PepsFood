# Agent utilisateur PepsFood

L’agent ouvre le client web dans Chromium et crée **50 profils synthétiques** en croisant dix situations d’usage et cinq intentions. Il parcourt les commandes visibles par leur libellé, saisit les données et vérifie le résultat obtenu. Chaque profil repart de son propre foyer en mémoire. Les rapports permettent d’examiner un blocage geste par geste.

## Qui utilise l’interface dans les scénarios ?

Ces 50 identités sont fictives. Chaque colonne correspond à une situation de départ. Le rapport associe à chaque prénom un âge, une tranche d’âge, un degré d’aisance numérique, une stratégie d’interaction et les réglages réellement utilisés.

| Population et aisance numérique | Produit | Recette | Abandon | Stock vide | Courses directes |
| --- | --- | --- | --- | --- | --- |
| Enfant accompagné d’un adulte · débutante | Mila, 7 ans | Ilyes, 9 ans | Lou, 10 ans | Noé, 8 ans | Inès, 11 ans |
| Senior habitué aux applications · aguerrie | Odile, 68 ans | Jacques, 75 ans | Nour, 70 ans | Annie, 81 ans | Pierre, 66 ans |
| Personne malvoyante, lecture agrandie · intermédiaire | Myriam, 41 ans | Gabin, 58 ans | Anna, 35 ans | Farid, 72 ans | Cléo, 29 ans |
| Personne avec un handicap moteur, sans dispositif de pointage · aguerrie | Arthur, 32 ans | Maëlle, 45 ans | Mehdi, 56 ans | Éva, 24 ans | Serge, 64 ans |
| Senior découvrant les applications de cuisine · débutante | Monique, 78 ans | Ali, 69 ans | Irène, 83 ans | Claude, 74 ans | Suzanne, 86 ans |
| Adulte sensible aux animations · intermédiaire | Lina, 31 ans | Bruno, 50 ans | Camille, 27 ans | Yanis, 36 ans | Anne, 54 ans |
| Adolescent autonome · aguerrie | Léo, 14 ans | Dina, 17 ans | Solal, 15 ans | Axelle, 16 ans | Malo, 13 ans |
| Personne ayant besoin d’un texte plus grand et d’un accès au clavier · intermédiaire | Dan, 60 ans | Sarah, 44 ans | Sofia, 67 ans | Rémi, 34 ans | Elsa, 39 ans |
| Adulte peu familiarisé avec les services numériques · débutante | Samir, 52 ans | Jeanne, 48 ans | Xavier, 61 ans | Julie, 30 ans | Nadia, 42 ans |
| Adulte qui prépare les repas du foyer · intermédiaire | Lucie, 37 ans | Karim, 46 ans | André, 63 ans | Elvire, 55 ans | Hugo, 25 ans |

Les enfants accompagnés commencent sur l’accueil d’un petit écran tactile avec une faute de frappe dans le parcours produit. Les seniors débutants cherchent un raccourci sur tablette. Les seniors aguerris utilisent directement les onglets du téléphone. Les personnes malvoyantes ont une taille de texte réglée à 150 %. Les utilisateurs ayant un handicap moteur naviguent sans souris par Tab, Entrée, Espace et Échap. Les autres stratégies comprennent la navigation au clavier avec texte à 125 %, les mouvements réduits et la faible hauteur d’affichage en paysage.

Ces essais vérifient les modes d’interaction associés aux personnages. Comprendre les effets vécus de l’âge, du handicap ou de l’accompagnement demande des observations avec de véritables participants.

## Les parcours du catalogue

Les 50 profils ouvrent le catalogue depuis Recettes, appliquent une recherche et un filtre, lisent une fiche et vérifient les ingrédients envoyés aux courses. Chaque intention est rejouée dans les dix situations.

| Intention | Vérifications propres au groupe |
| --- | --- |
| Compléter le stock avant les courses | Chercher un produit et vérifier sa catégorie enregistrée. Dans le catalogue, chercher « farine » sous Desserts et retirer le beurre déjà disponible. |
| Préparer deux recettes | Relire, renommer et enregistrer une proposition issue du stock. Retrouver ensuite « Crêpes du mercredi » par son titre saisi sans accent, dans la catégorie Desserts. |
| Explorer avant de choisir | Abandonner une suggestion locale. Dans le catalogue, décocher un ingrédient, revenir aux résultats et rouvrir la fiche. Vérifier la réinitialisation de la sélection et l’absence d’écriture pendant l’exploration. |
| Planifier sans stock | Vérifier le message et le raccourci de l’état vide. Chercher un terme sans résultat, reformuler avec « farine », puis ajouter uniquement la farine. |
| Préparer directement les courses | Chercher par ingrédient et catégorie, désélectionner tout, vérifier que l’envoi vide est désactivé, puis choisir deux ingrédients non contigus. |

Le catalogue de test contient une crêpe et une galette à base de farine dans deux catégories ainsi qu’un dessert sans farine. Une seule fiche correspond aux deux critères « farine » et « Desserts ». L’agent contrôle les paramètres envoyés, le nombre de résultats et le titre choisi. Après confirmation, il vérifie les noms, les quantités, les unités et le nombre exact d’écritures dans le foyer, puis retrouve les articles dans l’écran Courses. La recherche SQL du serveur et la disponibilité du catalogue en production doivent être évaluées séparément.

## Résultats du panel de 50 profils

Le 6 décembre 2026, **50 profils sur 50 ont atteint leur objectif** sous Chromium 156.0.8078.79. Les 50 listes de courses contenaient exactement les ingrédients choisis avec les quantités et unités attendues. La sélection seule n’a déclenché aucune écriture. Le tableau compte les gestes et tabulations de la partie catalogue, y compris son accès depuis l’écran où se trouve le profil.

| Intention préalable | Réussite | Gestes du catalogue | Tabulations avant correction du focus | Tabulations après correction |
| --- | ---: | ---: | ---: | ---: |
| Ajout d’un produit | 10/10 | 9 | 24 | 18 |
| Proposition enregistrée | 10/10 | 8 | 9 | 9 |
| Abandon, puis exploration d’une fiche | 10/10 | 11 | 19 avec Échap, 23 avec le bouton | 10 avec Échap, 14 avec le bouton |
| Stock vide et recherche infructueuse | 10/10 | 12 | 21 | 15 |
| Courses depuis l’accueil | 10/10 | 11 | 17 | 11 |

**Six des dix profils au clavier dépassaient 18 tabulations avant correction. Tous restent désormais dans cette limite pour chaque séquence.** En arrivant dans Recettes par le clavier, le focus se place sur le catalogue. Après l’abandon d’un brouillon, une commande contextuelle ouvre le catalogue et place le focus dans la recherche. Les 50 parcours se terminent sans débordement horizontal et toutes les cibles activées au tactile atteignent le seuil contrôlé de 44 pixels CSS.

## Retour depuis une fiche au clavier

Sur une fiche à trois ingrédients, revenir de la première case à la liste demandait 16 tabulations puis Entrée. Après ajustement de l’interface, Échap suffit et redonne le focus à la recette dans les résultats. Le bouton « Choisir une autre recette », placé après les ingrédients, est accessible en quatre tabulations puis Entrée depuis la même case. L’agent vérifie le retour de focus dans les deux parcours. Les distances indiquées correspondent à la navigation avant par Tab.

## Historique du panel initial de 24 profils

Comparaison du web 0.2.0 et de la refonte du 6 décembre 2026 avec les mêmes profils, le même stock et le même navigateur. Pour les deux essais, les appels externes étaient bloqués.

| Objectif | Web 0.2.0 | Web refondu |
| --- | ---: | ---: |
| Sélectionner un produit par nom et confirmer sa catégorie | 0/6 | 6/6 |
| Relire, renommer et enregistrer une proposition locale | 0/6 | 6/6 |
| Abandonner une proposition sans modifier le foyer | 0/6 | 6/6 |
| Comprendre le prochain geste sans produit en stock | 6/6 | 6/6 |

Les trois premiers objectifs requièrent des fonctionnalités introduites par la refonte. Le score de l’ancienne version mesure leur disponibilité. Sur le même brouillon refondu, l’agent au clavier a également permis d’identifier la distance entre la génération et les commandes de décision. La modification et l’enregistrement sont passés de **26 à 12 tabulations**, l’abandon de **27 à 11**, après le déplacement des commandes et du focus. La nouvelle page de stock vide propose un accès direct aux stocks.

Un geste désigne l’activation d’une commande ou la saisie complète d’un champ. Les tabulations sont comptées séparément. Les seuils de revue sont de 7 gestes pour ajouter un produit ou enregistrer une recette, 6 pour l’abandon, 3 pour le stock vide et 18 tabulations pour chaque objectif. L’agent signale aussi les cibles tactiles activées de moins de 44 pixels CSS et les débordements horizontaux détectés à la fin du parcours. Ces seuils sont des choix de conception pour cet audit.

## Rejouer l’agent

Installer Node.js 22+, Python 3, Playwright Python et Chromium. Le script accepte un exécutable Chromium via `--chromium`. Disposer des dépôts PepsFood et pepsgoal-platform côte à côte.

Dans le dépôt de la plateforme, générer et servir le client. Le serveur HTTP peut utiliser n’importe quel port local libre.

```sh
npm ci
npm run build -w packages/shared
FOOD_ENABLED=true PEPSGOAL_API=http://localhost:3216 npm run build:web
python3 -m http.server 3000 --bind 127.0.0.1 --directory apps/web/dist
```

Dans le dépôt Android, lancer le panel complet ou un profil particulier.

```sh
python3 -m pip install playwright
python3 scripts/ux-agent/run.py --web http://localhost:3000/food/ --out /tmp/pepsfood-ux.json
python3 scripts/ux-agent/run.py --profil recette/clavier-bureau --out /tmp/pepsfood-clavier.json
```

L’option `--platform` accepte un autre chemin vers le dépôt de la plateforme. Aucun serveur d’authentification ni base de données ne sont nécessaires. Le navigateur intercepte les appels locaux au foyer de test et applique les mutations dans le réducteur livré par PepsFood. La proposition de recette et la recherche s’exécutent dans le client comme en utilisation normale.

Le JSON contient les empreintes des scripts et des styles du client web, la version de Chromium, chaque profil, ses gestes, le nombre de tabulations, les écritures métier et, en cas de blocage, le texte de l’écran. Le processus retourne 1 lorsqu’au moins un objectif échoue. Un profil peut réussir et signaler une friction. Le panel actuel distingue le coût du parcours initial et celui du catalogue, avec un seuil de revue de 18 gestes pour le catalogue. Le clavier active les cases par la barre d’espace.

Les résultats portent sur des parcours synthétiques guidés par les libellés, sur Chromium. Une étude avec des participants permettrait de mesurer la compréhension spontanée, les hésitations et le ressenti. La validation Android Compose, les lecteurs d’écran réels, la qualité gustative des suggestions et le fonctionnement du serveur relèvent de tests distincts.
