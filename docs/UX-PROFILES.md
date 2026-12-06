# Agent utilisateur PepsFood

L’agent ouvre le client web dans Chromium et crée **24 profils synthétiques** à partir de six situations d’usage et de quatre objectifs. Il parcourt les commandes visibles par leur libellé, saisit les données et vérifie le résultat obtenu. Chaque profil repart de son propre foyer en mémoire. Les rapports permettent d’examiner un blocage geste par geste.

## Situations générées

| Situation | Comportement joué |
| --- | --- |
| Premier inventaire sur petit téléphone | Écran de 360 px, saisie tactile de « courgete », entrée par le raccourci de l’accueil. |
| Inventaire habituel le soir | Écran sombre, navigation par les onglets, recherche de « spaghetti » parmi les pâtes. |
| Lecture agrandie | Téléphone, texte racine agrandi à 150 %, recherche par le préfixe « carot ». |
| Utilisation au clavier | Grand écran, déplacements par Tab, activation par Entrée, recherche « epinard ». |
| Cuisine sur tablette | Entrée tactile, pluriel « tomates », demande d’une salade lors de la proposition. |
| Bureau avec mouvements réduits | Souris, préférence système pour les mouvements réduits, « oeuf » au clavier et demande de soupe. |

Les quatre objectifs sont l’ajout d’un produit par son nom avec vérification de sa catégorie, la modification et l’enregistrement d’une proposition à partir du stock, l’abandon d’un brouillon sans écriture et la compréhension de l’état du carnet avec un stock vide.

## Mesure et observations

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

Le JSON contient l’empreinte du client web, la version de Chromium, chaque profil, ses gestes, le nombre de tabulations, les écritures métier et, en cas de blocage, le texte de l’écran. Le processus retourne 1 lorsqu’au moins un objectif échoue. Un profil peut réussir et signaler une friction.

Les résultats portent sur des parcours synthétiques guidés par les libellés, sur Chromium. Une étude avec des participants permettrait de mesurer la compréhension spontanée, les hésitations et le ressenti. La validation Android Compose, les lecteurs d’écran réels, la qualité gustative des suggestions et le fonctionnement du serveur relèvent de tests distincts.
