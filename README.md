# SimpleChess

🇬🇧 English · [🇫🇷 Français](README.fr.md)

A simple chess game for Android (Kotlin, Jetpack Compose): play a friend on the same screen or
online, play the built-in Stockfish engine offline, learn classic openings with the Openings mode, or train
with the Exercises mode.

Source code: <https://github.com/cdelabrouhe/SimpleChess>

## Features

- Full chess rules.
- Five modes: **2 players**, **against the AI** (4 levels), **Openings** (110 openings grouped in
  families, studied move by move with the *Next move* button, or in *Test myself* mode where you
  replay the moves from memory; you can then play on against the AI from the final position) and
  **Exercises** (find the best move, with a *Hint* button): mate in 1, 2 and 3; fork, pin, skewer,
  double attack, discovered attack, undefended piece, sacrifice; king and queen or king and rook
  against king, opposition, pawn promotion and the active king in the endgame (about 775
  positions; the mates and the endgames are checked by exhaustive search).
- Chess clock (3+2, 5, 10, 15+10), resignation, and a limited number of *Advice* moves from
  Stockfish when playing against the AI.
- **Online**: private games against a friend, using an invitation code, with a clock, draw offers,
  rematches and recovery after a lost connection, and no account to create. The relay, which only
  keeps the game in progress, lives in `server/`; this is the only mode that uses the Internet.
- The game in progress is saved and can be resumed at the next launch; the exercise and opening
  you reached are remembered too.
- English, French and Spanish, following the system language.

## Build

Open the folder in Android Studio, let Gradle sync, then Run (or Build > Build APK(s)).
Tests: `./gradlew test`.

The online mode needs a relay: see [server/README.md](server/README.md) (in French) to run or deploy
it, then set its address in `gradle.properties` (`simplechess.relayUrl`). Without an address, the
mode is hidden.

## License

GNU GPL version 3 or later (see `LICENSE`). Copyright (C) 2026 Christophe de Labrouhe.
The app embeds [Stockfish](https://stockfishchess.org/) (GPLv3), so the complete source code must
be available to anyone who receives the app.

Support the project: [Ko-fi](https://ko-fi.com/cdelab).
