# PepsFood Android

Application Kotlin et Jetpack Compose pour suivre les lots alimentaires, préparer des recettes, planifier les repas, générer les courses et suivre les pertes. Le thème initial est terracotta. Les icônes de lanceur adaptatives incluent un calque monochrome pour les lanceurs compatibles.

![Icône PepsFood](artwork/pepsfood.png)

## Premier lancement

**Utiliser sur cet appareil** ouvre une cuisine locale vide. **Se connecter** ouvre un compte Goal existant avec les mêmes identifiants. Le mode connecté nécessite l’activation de Food sur la plateforme. La connexion SSO via navigateur apparaît lorsqu’un fournisseur PepsID est configuré. L’import du stock invité vers le compte passe par une confirmation dans Plus. La copie locale, ses recettes et son historique restent sur l’appareil.

Dans **Stocks**, confirmez un achat avec sa quantité, son unité et les informations que vous connaissez. Dans **Recettes**, choisissez des produits du catalogue, ajoutez chaque ingrédient, enregistrez puis planifiez le repas. Le calcul du menu et la consultation des étapes laissent les quantités disponibles. **Confirmer les quantités utilisées** déduit les lots en transaction. Dans **Courses**, une case cochée signale un article pris en magasin. Les achats sont confirmés séparément.

## Compiler et tester avec Android CLI

Installer Android CLI, le SDK 35, les build-tools 35 et un JDK 17 ou 21. Le projet utilise le wrapper Gradle versionné. Depuis la racine du dépôt, exécuter :

```sh
android --no-metrics build :app@debug
android --no-metrics build :app:testDebugUnitTest
android --no-metrics build :app:lintDebug
android --no-metrics build :app:connectedDebugAndroidTest
```

La dernière commande nécessite un émulateur démarré ou un appareil de test. L’APK de débogage se trouve dans `app/build/outputs/apk/debug/app-debug.apk`. La CI utilise Android CLI et conserve l’APK en artefact. Pour une plateforme de développement HTTPS, passer `-- -Ppepsfood.api=https://votre-api.example` à la commande de compilation. L’identifiant d’application de développement est `fr.pepsfood.app.debug`.

## Architecture et ressources

Room persiste l’état et la file de commandes séparément pour chaque compte. WorkManager reprend les envois après une coupure. Chaque commande porte l’UUID d’opération et une révision. Une divergence affiche un conflit avant toute nouvelle écriture. Les calculs hors ligne emploient le réducteur de la plateforme, embarqué dans un moteur JavaScript local avec réseau désactivé. Les écrans, formulaires, notifications, OCR et contrôles sont natifs. Pour réactualiser le réducteur après installation des dépendances du dépôt voisin, lancer `scripts/update-domain.sh ../pepsgoal-platform`.

- [Icône couleur](artwork/pepsfood.svg) et [silhouette monochrome](artwork/pepsfood-mono.svg)
- [Tests et limites de cette version](TESTS.md)
- [Serveur, web, guide local, confidentialité et ADR](https://github.com/CorbetQ/pepsgoal-platform/blob/feature/pepsfood/docs/FOOD.md)

Les dates de péremption, les prix et les allergènes ne sont jamais déduits d’une photo du produit. Le scan emploie le lecteur Google sur appareil compatible. L’OCR ML Kit est local et chaque ticket doit être corrigé puis confirmé. Les recherches catalogue sont attribuées à Open Food Facts (ODbL).

## Version 0.3.0

Dans **Stocks**, saisissez le nom du produit puis vérifiez la quantité et la catégorie proposée. Le scan, le prix et les dates figurent dans **Détails facultatifs**. Dans **Recettes**, décrivez votre envie et touchez **Proposer une recette**. Relisez le brouillon avant de l’enregistrer. L’assistant fonctionne sur l’appareil, y compris dans la cuisine locale en mode avion.

Le [rapport de l’agent utilisateur](docs/UX-PROFILES.md) décrit les profils synthétiques, les résultats et la commande pour rejouer l’évaluation.
