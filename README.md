# SimpleChess

🇬🇧 English · [🇫🇷 Français](README.fr.md)

A simple chess game for Android (Kotlin, Jetpack Compose): play a friend on the same screen, play
the built-in Stockfish engine offline, or learn classic openings with the Teacher mode.

Source code: <https://github.com/cdelabrouhe/SimpleChess>

## Features

- Full chess rules.
- Three modes: **2 players**, **against the AI** (4 levels) and **Teacher** (110 openings, played
  move by move with the *Next move* button).
- English, French and Spanish, following the system language.

## Build

Open the folder in Android Studio, let Gradle sync, then Run (or Build > Build APK(s)).
Tests: `./gradlew test`.

## License

GNU GPL version 3 or later (see `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.
The app embeds [Stockfish](https://stockfishchess.org/) (GPLv3), so the complete source code must
be available to anyone who receives the app.

Support the project: [Ko-fi](https://ko-fi.com/cdelab).
