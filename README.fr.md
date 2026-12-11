# SimpleChess

[🇬🇧 English](README.md) · 🇫🇷 Français

Un jeu d'échecs simple pour Android (Kotlin, Jetpack Compose) : jouez contre un ami sur le même
écran, contre le moteur Stockfish embarqué hors ligne, apprenez les grandes ouvertures avec le
mode Ouvertures, ou entraînez-vous avec le mode Exercices.

Code source : <https://github.com/cdelabrouhe/SimpleChess>

## Fonctionnalités

- Règles complètes des échecs.
- Quatre modes : **2 joueurs**, **contre l'IA** (4 niveaux), **Ouvertures** (110 ouvertures,
  jouées coup par coup avec le bouton *Coup suivant*) et **Exercices** (trouver le meilleur coup, avec un bouton *Indice*) :
  mat en 1, 2 et 3 ; fourchette, clouage, enfilade, attaque double, attaque à la découverte,
  pièce non défendue, sacrifice ; roi et dame ou roi et tour contre roi, opposition, promotion d'un
  pion et roi actif dans les finales (environ 150 positions, chacune vérifiée avec Stockfish).
- Anglais, français et espagnol, selon la langue du système.

## Compilation

Ouvrir le dossier dans Android Studio, laisser Gradle se synchroniser, puis Run (ou
Build > Build APK(s)). Tests : `./gradlew test`.

## Licence

GNU GPL version 3 ou ultérieure (voir `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.
L'application embarque [Stockfish](https://stockfishchess.org/) (GPLv3) : le code source complet
doit donc être accessible à toute personne qui reçoit l'application.

Soutenir le projet : [Ko-fi](https://ko-fi.com/cdelab).
