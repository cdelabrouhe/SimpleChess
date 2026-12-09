# SimpleChess

[🇬🇧 English](README.md) · 🇫🇷 Français

Un jeu d'échecs simple pour Android (Kotlin, Jetpack Compose) : jouez contre un ami sur le même
écran, contre le moteur Stockfish embarqué hors ligne, ou apprenez les grandes ouvertures avec le
mode Professeur.

Code source : <https://github.com/cdelabrouhe/SimpleChess>

## Fonctionnalités

- Règles complètes des échecs.
- Trois modes : **2 joueurs**, **contre l'IA** (4 niveaux) et **Professeur** (110 ouvertures,
  jouées coup par coup avec le bouton *Coup suivant*).
- Anglais, français et espagnol, selon la langue du système.

## Compilation

Ouvrir le dossier dans Android Studio, laisser Gradle se synchroniser, puis Run (ou
Build > Build APK(s)). Tests : `./gradlew test`.

## Licence

GNU GPL version 3 ou ultérieure (voir `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.
L'application embarque [Stockfish](https://stockfishchess.org/) (GPLv3) : le code source complet
doit donc être accessible à toute personne qui reçoit l'application.

Soutenir le projet : [Ko-fi](https://ko-fi.com/cdelab).
