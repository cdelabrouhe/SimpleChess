# SimpleChess

🇬🇧 English · [🇫🇷 Français](README.fr.md)

A simple chess game for Android, built with Kotlin and Jetpack Compose. Play against a friend on the
same screen, against the built-in Stockfish engine (offline, 4 levels), or let the Teacher mode walk
you through classic openings.

Source code: <https://github.com/cdelabrouhe/SimpleChess>

## Features

- **Full chess rules**: castling, en passant, promotion, check, checkmate, stalemate and
  insufficient material.
- **Three game modes**, chosen at launch and from *Menu > New game…*:
  - **2 players** on the same device. The top player's bar, captured pieces and the end-of-game
    message are turned upside down, and the pieces rotate on Black's turn so each player reads the
    board the right way up.
  - **Against the AI** (Stockfish): pick the level (Easy, Medium, Hard, Master) and your colour.
    The AI's move is shown with a linear slide of the piece and a red trail between the two squares
    for one second.
  - **Teacher**: pick one of 110 classic openings (10 per page). You cannot move the pieces; press
    **Next move** to play the opening one move at a time and discover how it unfolds.
- **Captured pieces** are shown in a strip on each side of the board.
- **Menu**: restart the game, start a new one, open Options or quit.
- **Options**: a reminder of the rules of chess, a link to the source code, and a link to support
  the project on [Ko-fi](https://ko-fi.com/cdelab).
- **Languages**: English, French and Spanish, following the system language (English by default).

## Playing against the AI

*Menu > New game… > Against the AI*, then choose the level and your colour. The engine is the
library `fr.axl-lvy:stockfish-multiplatform-lite` (Stockfish 18), embedded in the app: no network
access is needed.

## Teacher mode

*Menu > New game… > Teacher > Choose an opening…* lists the openings 10 at a time. Opening move
sequences are stored in `Openings.kt` (UCI notation) and their names in the `strings.xml` files, so
they are translated like the rest of the app. Stockfish does not ship an opening book, so this list
is maintained by hand; each sequence was checked move by move for legality.

## License

SimpleChess is free software, released under the **GNU GPL version 3 or later** (see the `LICENSE`
file). Copyright (C) 2026 Christophe de Labrouhe.

It embeds [Stockfish](https://stockfishchess.org/) (GPLv3) through the library
`fr.axl-lvy:stockfish-multiplatform-lite`, also under GPLv3. Anyone who receives the app must be
able to get its complete source code: if you distribute an APK, publish this repository or include
the code with it.

## Building the APK

1. Open this folder in Android Studio (Ladybug or newer) and let Gradle sync.
2. Plug in a phone (USB debugging) and click Run, or use Build > Build APK(s). The APK is then in
   `app/build/outputs/apk/debug/`.

## Tests

The rules are checked by perft tests (`app/src/test`): Build > Run tests, or `./gradlew test`.
