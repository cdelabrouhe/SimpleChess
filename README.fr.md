# SimpleChess

[🇬🇧 English](README.md) · 🇫🇷 Français

Un jeu d'échecs simple pour Android (Kotlin, Jetpack Compose) : jouez contre un ami sur le même
écran ou en ligne, contre le moteur Stockfish embarqué hors ligne, apprenez les grandes ouvertures avec le
mode Ouvertures, ou entraînez-vous avec le mode Exercices.

Code source : <https://github.com/cdelabrouhe/SimpleChess>

## Fonctionnalités

- Règles complètes des échecs.
- Cinq modes : **2 joueurs**, **contre l'IA** (4 niveaux), **Ouvertures** (110 ouvertures
  classées par familles, étudiées coup par coup avec le bouton *Coup suivant*, ou en mode
  *Me tester* où l'on rejoue les coups de mémoire ; on peut ensuite continuer contre l'IA depuis la
  position finale) et **Exercices** (trouver le meilleur coup, avec un bouton *Indice*) :
  mat en 1, 2 et 3 ; fourchette, clouage, enfilade, attaque double, attaque à la découverte,
  pièce non défendue, sacrifice ; roi et dame ou roi et tour contre roi, opposition, promotion d'un
  pion et roi actif dans les finales (environ 775 positions ; les mats et les finales sont vérifiés
  par recherche exhaustive).
- Pendule (3+2, 5, 10, 15+10), abandon, et un nombre limité de *Conseils* (coup suggéré par
  Stockfish) en jouant contre l'IA.
- **En ligne** : parties privées contre un ami, avec un code d'invitation ; pendule, proposition de
  nulle, revanche et reprise après une coupure, sans compte à créer. Le relais, qui ne garde que la
  partie en cours, est dans `server/` ; c'est le seul mode qui utilise Internet.
- La partie en cours est sauvegardée et peut être reprise au lancement suivant ; l'exercice et
  l'ouverture atteints sont aussi mémorisés.
- Anglais, français et espagnol, selon la langue du système.

## Compilation

Ouvrir le dossier dans Android Studio, laisser Gradle se synchroniser, puis Run (ou
Build > Build APK(s)). Tests : `./gradlew test`.

Le mode en ligne a besoin d'un relais : voir [server/README.md](server/README.md) pour le lancer ou
le mettre en ligne, puis indiquer son adresse dans `gradle.properties` (`simplechess.relayUrl`). Sans
adresse, le mode est masqué.

## Licence

GNU GPL version 3 ou ultérieure (voir `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.
L'application embarque [Stockfish](https://stockfishchess.org/) (GPLv3) : le code source complet
doit donc être accessible à toute personne qui reçoit l'application.

Soutenir le projet : [Ko-fi](https://ko-fi.com/cdelab).
