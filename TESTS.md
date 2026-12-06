# Vérification de PepsFood 0.1.0

## Android

Android CLI officiel 1.1.17123800, JDK 21, SDK 35, Gradle 8.14.3 et Android Gradle Plugin 8.11.1. Les commandes `android build :app@debug` et `android build :app:testDebugUnitTest` réussissent. Un test de transcription de ticket couvre quantités, remises, TVA et absence de total. Les tests Robolectric API 33 vérifient la persistance Room après réouverture, l’isolation des comptes, la conservation de l’état de conflit et les trois calques de l’icône adaptative. Android Lint relève 0 erreur et 29 avertissements. Les ressources One UI sont disponibles en PNG 512 px, SVG et VectorDrawable.

Le scénario instrumenté `LocalKitchenTest` ouvre la cuisine locale, ajoute un article et recrée l’activité pour vérifier sa persistance. Ce parcours a réussi sur émulateur dans la [CI Android CLI](https://github.com/CorbetQ/PepsFood/actions/runs/47629243862). La lecture d’un ticket papier, la caméra, le déclenchement différé des notifications et le rendu sur un lanceur Samsung physique restent à contrôler sur appareil.

## Plateforme et web

- Baseline de la branche PepsID/Home avant les ajouts Food : typecheck, 38 tests, build web et scénario E2E historique passés.
- TypeScript, 56 tests Vitest partagés et serveur, build web et migrations Drizzle exécutés. Les tests Food couvrent FEFO, unités, DLC dépassée, DDM inconnue, doublon de ticket, remise, arrondi, annulation, restes, réservations, prix inconnu, transfert d’inventaire et seuil.
- PostgreSQL 16 isolé : deux sessions d’un compte Goal, écritures concurrentes idempotentes, conflit de révision, isolation propriétaire et membre, acceptation, révocation, recette, génération de courses, validation du repas et résumé Suite.
- Le test de projection Goal vérifie deux consommations du même événement, l’annulation du repas et le retrait du consentement. Le transfert confirmé d’un article ménager crée une seule fiche Home même après rejeu.
- Fournisseur OIDC TLS local : PKCE S256, state, nonce, signature, audience Food, refus d’un jeton Home pour un flow Food, mapping stable de l’utilisateur, cookie HttpOnly et rejet du second échange.
- Chromium en vue mobile 390 × 844 et bureau 1440 × 900 : authentification, ajout de lot, liste de courses, dépense connue et déconnexion. Le scénario magasin vérifie aussi la coupure réseau, le rechargement hors ligne et la synchronisation des coches après reconnexion.
- Sauvegarde PostgreSQL de test chiffrée avec une clé GnuPG éphémère, puis restauration isolée. Le nombre de foyers, la somme des versions et l’empreinte des dossiers concordent.

## Limites d’exploitation

L’environnement de test utilise uniquement des données synthétiques. Le domaine alimentaire est versionné comme un agrégat JSONB. Sur 100 ajouts de lots séquentiels dans le PostgreSQL de test, la latence locale médiane était de 10 ms et le 95e percentile de 18 ms, pour un instantané final de 46 337 octets. Les essais ne qualifient ni les charges de production, ni un fournisseur OIDC réel, ni un hébergement de données sensibles. Le serveur requiert l’activation explicite de FOOD_ENABLED. L’audit npm de l’arbre de production hérité de la plateforme signale 59 avis, dont 19 élevés et 2 critiques. Une revue des composants concernés est nécessaire avant une mise en production.

Les intégrations facultatives et les écarts fonctionnels détaillés figurent dans [le guide de la plateforme](https://github.com/CorbetQ/pepsgoal-platform/blob/feature/pepsfood/docs/FOOD.md).
