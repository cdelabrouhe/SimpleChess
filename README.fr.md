# SimpleChess

[🇬🇧 English](README.md) · 🇫🇷 Français

Un jeu d'échecs simple pour Android, en Kotlin et Jetpack Compose. On joue contre un ami sur le même
écran, contre le moteur Stockfish embarqué (hors ligne, 4 niveaux), ou on se laisse guider par le
mode Professeur à travers les grandes ouvertures.

Code source : <https://github.com/cdelabrouhe/SimpleChess>

## Fonctionnalités

- **Règles complètes** : roque, prise en passant, promotion, échec, échec et mat, pat et
  matériel insuffisant.
- **Trois modes de jeu**, proposés au lancement et via *Menu > Nouvelle partie…* :
  - **2 joueurs** sur le même appareil. La barre du joueur du haut, les pièces prises et le message
    de fin de partie sont retournés, et les pièces pivotent au tour des Noirs pour que chaque joueur
    lise le plateau dans le bon sens.
  - **Contre l'IA** (Stockfish) : choix du niveau (Facile, Moyen, Difficile, Maître) et de la
    couleur. Le coup de l'IA est montré par un glissement linéaire de la pièce et un trait rouge
    entre les deux cases pendant une seconde.
  - **Professeur** : choix parmi 110 ouvertures classiques (10 par page). Le joueur ne déplace pas
    les pièces ; le bouton **Coup suivant** joue l'ouverture coup par coup pour découvrir son
    déroulement.
- **Pièces prises** affichées dans une bande de chaque côté du plateau.
- **Menu** : redémarrer la partie, en commencer une nouvelle, ouvrir les Options ou quitter.
- **Options** : rappel des règles du jeu, lien vers les sources, et lien pour soutenir le projet sur
  [Ko-fi](https://ko-fi.com/cdelab).
- **Langues** : anglais, français et espagnol, selon la langue du système (anglais par défaut).

## Jouer contre l'IA

*Menu > Nouvelle partie… > Contre l'IA*, puis choisir le niveau et la couleur. Le moteur est la
bibliothèque `fr.axl-lvy:stockfish-multiplatform-lite` (Stockfish 18), embarquée dans l'application :
aucun accès réseau n'est nécessaire.

## Mode Professeur

*Menu > Nouvelle partie… > Professeur > Choisir une ouverture…* liste les ouvertures 10 par 10. Les
suites de coups (notation UCI) sont dans `Openings.kt` et les noms dans les fichiers `strings.xml`,
donc traduits comme le reste de l'application. Stockfish ne fournit pas de livre d'ouvertures : la
liste est tenue à la main, et chaque suite a été vérifiée coup par coup.

## Licence

SimpleChess est un logiciel libre, distribué sous licence **GNU GPL version 3 ou ultérieure**
(voir le fichier `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.

Il embarque [Stockfish](https://stockfishchess.org/) (GPLv3) via la bibliothèque
`fr.axl-lvy:stockfish-multiplatform-lite`, elle aussi sous GPLv3. Toute personne qui reçoit
l'application doit pouvoir obtenir son code source complet : en cas de distribution d'un APK,
publiez ce dépôt ou joignez-y le code.

## Construire l'APK

1. Ouvrir ce dossier dans Android Studio (Ladybug ou plus récent), laisser Gradle se synchroniser.
2. Brancher un téléphone (débogage USB) puis cliquer sur Run, ou Build > Build APK(s).
   L'APK se trouve ensuite dans `app/build/outputs/apk/debug/`.

## Tests

Les règles sont vérifiées par des tests perft (`app/src/test`) : Build > Run tests, ou
`./gradlew test`.
