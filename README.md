# SimpleChess

🇬🇧 English · [🇫🇷 Français](README.fr.md)

A simple chess game for Android (Kotlin, Jetpack Compose): play a friend on the same screen, play
the built-in Stockfish engine offline, learn classic openings with the Openings mode, or train
with the Exercises mode.

Source code: <https://github.com/cdelabrouhe/SimpleChess>

## Features

- Full chess rules.
- Four modes: **2 players**, **against the AI** (4 levels), **Openings** (110 openings, played
  move by move with the *Next move* button) and **Exercises** (find the best move, with a *Hint* button):
  mate in 1, 2 and 3; fork, pin, skewer, double attack, discovered attack, undefended piece,
  sacrifice; king and queen or king and rook against king, opposition, pawn promotion and the
  active king in the endgame (about 150 positions, each checked with Stockfish).
- English, French and Spanish, following the system language.

## Build

Open the folder in Android Studio, let Gradle sync, then Run (or Build > Build APK(s)).
Tests: `./gradlew test`.

## License

GNU GPL version 3 or later (see `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.
The app embeds [Stockfish](https://stockfishchess.org/) (GPLv3), so the complete source code must
be available to anyone who receives the app.

Support the project: [Ko-fi](https://ko-fi.com/cdelab).
