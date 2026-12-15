# CLAUDE.md

Ce fichier guide Claude Code (claude.ai/code) pour travailler sur ce dépôt.

## Présentation

SimpleChess est une appli Android de jeu d'échecs (Kotlin + Jetpack Compose, un seul module `:app`,
package `com.simplechess`). Licence GPL-3.0-or-later (Stockfish embarqué) : chaque fichier source
commence par l'en-tête de licence, à reproduire dans tout nouveau fichier.

Cinq modes (`GameMode`) : **2 joueurs** (même écran), **contre l'IA** (Stockfish, 4 niveaux,
conseils limités, pendule), **Ouvertures** (110 ouvertures par familles, mode « coup suivant » ou
« Me tester »), **Exercices** (~775 positions par thème : mats, tactiques, finales), **En ligne**
(partie privée par code d'invitation, via le relais de `server/`).

Les commentaires, noms de tests et messages d'assertion sont **en français** : suivre cette
convention. Les README existent en anglais et en français (`README.md`, `README.fr.md`).

## Commandes

- Tests unitaires JVM : `./gradlew test` (Windows : `gradlew.bat test`)
- Un seul test : `./gradlew :app:testDebugUnitTest --tests "com.simplechess.ExercisesTest"`
- APK debug : `./gradlew assembleDebug`
- Pas de lint/formatter configuré (`kotlin.code.style=official`).

Pile : AGP 9.4.1 (Kotlin intégré : pas de plugin `kotlin-android` ; version donnée par le plugin Compose), Kotlin 2.3.10, Compose BOM 2024.10.01, JVM 17, minSdk 26, targetSdk 35,
compileSdk 36 (imposé par la lib Stockfish). AGP 9.4 est le maximum accepté par Android Studio 2026.1.4. Dépendance IA : `fr.axl-lvy:stockfish-multiplatform-lite` (réseau NNUE léger).
Réseau : OkHttp, pour le mode en ligne seulement. Tests : JUnit 4 et `org.json`, aucune dépendance Android instrumentée.

## Architecture (`app/src/main/java/com/simplechess/`)

| Fichier | Rôle |
|---|---|
| `ChessEngine.kt` | Règles pures (sans dépendance Android) : `Position` immuable, `Move`, `Status`. `applyMove` renvoie une nouvelle `Position`. |
| `GameHistory.kt` | Partie en cours immuable (départ, coups, position) : `play`, `replay`, `status()` avec nulles par répétition et des 50 coups. |
| `StockfishPlayer.kt` | `AiLevel`, conversion FEN (`toFen`, `findMove(uci)`, `toUci`, `squareName`), `StockfishPlayer.bestMove` (suspend). |
| `Exercises.kt` | `ExerciseTheme`, `ExerciseState`, `Exercise`, `positionFromFen`, liste `EXERCISES` (données). |
| `Openings.kt` | `Opening`, `OpeningFamily`, `OpeningTestState`, liste `OPENINGS` (données), pagination (`OPENINGS_PER_PAGE`). |
| `ExerciseProgress.kt`, `OpeningProgress.kt` | Progression par thème/famille (SharedPreferences, clé `next_<NOM_ENUM>`). |
| `GameSave.kt` | `SavedGame` (encode/decode en chaîne) + `GameSaveStore` : reprise de partie 2 joueurs / IA. |
| `TimeControl.kt`, `GameEnd.kt` | Cadences, `formatClock`, `hasMatingMaterial` ; raisons de fin (`EndReason`, abandon/temps). |
| `OnlineProtocol.kt` | Mode en ligne, sans réseau : lecture/écriture des messages du relais, `syncOnline` (recalage de la partie locale sur l'état reçu). |
| `OnlineRoom.kt` | `RelayClient` (OkHttp), `OnlineRoom` (connexion, reconnexion, envoi), `OnlineTicketStore` (code + jeton pour reprendre). |
| `OnlineUi.kt` | Dialogues et bandeau du mode en ligne. |
| `PieceShapes.kt` | Pièces dessinées en vectoriel (`Path` sur grille 100×100, `drawPiece`), pas d'images. |
| `MainActivity.kt` (~2200 lignes) | Toute l'UI Compose : `ChessApp` (état global en `remember`), `Board`, dialogues, panneaux Ouvertures/Exercices. |

### Conventions clés

- **Plateau** : `Array<Piece?>(64)`, index `0 = a8`, `63 = h1` (`rang = 8 - sq/8`, `colonne = 'a' + sq%8`).
- **Roque** : masque de bits `K=1, Q=2, k=4, q=8` ; `enPassant` = index de case ou `-1`.
- **Coups UCI** (`"e2e4"`, `"e7e8q"`) pour les ouvertures et les solutions d'exercices ; convertir via `Position.findMove(uci)`, qui renvoie `null` si illégal.
- **Nulles** : `Position.status()` ne connaît que mat, pat et matériel insuffisant ; la triple répétition et les 50 coups (prononcées d'office) viennent de `GameHistory.status()`. Dans `ChessApp`, l'état est `history` ; `position` en est dérivée : jouer un coup = `history = history.play(move)`.
- `MainActivity.kt` concentre l'état d'écran (gros `ChessApp` avec beaucoup de `mutableStateOf`) : lire les variables d'état en tête de `ChessApp` avant de modifier un mode. Activité verrouillée en portrait, `configChanges` large (pas de recréation).
- Stockfish est lancé hors UI thread via coroutine ; `UCI_LimitStrength`/`UCI_Elo` selon `AiLevel` (`elo == null` = pleine force).

### Exercices

- `Exercise(theme, fen, "uci uci ...")` : les coups alternent joueur/adversaire, **la solution a toujours une longueur impaire** (le dernier coup est celui du joueur). Tout coup qui mate est accepté à la place du coup prévu.
- Mat en 1/2/3 : solution de longueur 1/3/5 finissant par mat ; KQ/KR vs K : suite complète jusqu'au mat.
- Un thème est ajouté à `ExerciseTheme` avec 3 ressources : `theme_*`, `theme_desc_*`, et éventuellement un `goalRes` (`exercises_find_mate` / `exercises_find_fast_mate` / `exercises_find_move` par défaut).
- L'ordre dans `EXERCISES` est l'ordre d'affichage ; la progression sauvegardée est un index (bornée par `clampIndex` si la liste change). Insérer en milieu de liste décale donc la progression des utilisateurs : préférer ajouter en fin de thème.
- `ExercisesTest` impose : solutions légales, positions de départ non terminées et légales (un seul roi par camp, adversaire pas en échec), mats réels, pas de « raccourci » mat en 1 dans un mat en 2/3, **≥ 4 exercices par thème**, **aucune position dupliquée** (FEN, 2 premiers champs), tous les thèmes de l'enum représentés. Lancer `ExercisesTest` après tout ajout.
- Les solutions des mats sont censées être vérifiées par recherche exhaustive, les autres avec Stockfish (coup unique et nettement meilleur) : garder cette rigueur pour les nouvelles positions.

### Ouvertures

- `Opening(R.string.opening_xxx, "uci uci ...", OpeningFamily.X)` ; suites vérifiées coup par coup (python-chess) — vérifier la légalité de toute nouvelle ligne. `OpeningFamiliesTest` contrôle le classement par famille.
- Ajouter une famille = valeur d'enum + `family_*` dans les strings.

### Internationalisation

Trois fichiers de ressources à tenir **synchronisés** (296 chaînes chacun) : `res/values/` (anglais, défaut), `res/values-fr/`, `res/values-es/`. Toute nouvelle chaîne (nom d'ouverture, thème, dialogue…) doit être ajoutée aux trois. Pas de texte en dur dans l'UI.

### Persistance

SharedPreferences uniquement : partie en cours (`GameSaveStore`), progression exercices, progression ouvertures. Si le format de `SavedGame.encode()` change, `decode` doit rester tolérant (renvoie `null` sur donnée invalide) ; voir `GameSaveTest`.

## Relais du mode en ligne (`server/`)

Worker Cloudflare en TypeScript (un Durable Object par partie), indépendant du build Gradle. Protocole, commandes et règles côté application : `server/README.md`, à tenir à jour avec le code. Dans `server/` : `npm test` et `npm run typecheck` après toute modification. `src/game.ts` contient la logique pure (l'heure `now` est toujours passée en paramètre), `src/index.ts` le réseau, le stockage et les alarmes. Le relais ne connaît pas les règles des échecs : ne pas y dupliquer `ChessEngine`. Les applications installées parlent `/v1/` : ne pas en casser le format.

Côté Android : le coup du joueur s'affiche tout de suite, puis `syncOnline` recale `history` sur chaque état reçu ; un coup joué hors connexion est renvoyé après la reconnexion. La connexion vit dans un `LaunchedEffect` de `ChessApp`, coupée en arrière-plan. La pendule en ligne est celle du relais, seulement affichée. Adresse du relais : `simplechess.relayUrl` (release) et `simplechess.relayUrl.debug` dans `gradle.properties` ; vide = mode masqué. Le http n'est autorisé qu'en debug (`src/debug/AndroidManifest.xml`). OkHttp est bloqué en 5.4.0 tant que `compileSdk` vaut 36.

## Tests (`app/src/test/java/com/simplechess/`)

`ChessEngineTest` (règles, perft-like, roque, prise en passant, promotion, statuts), `GameHistoryTest` (répétition, 50 coups), `ExercisesTest`, `ExerciseProgressTest`, `OpeningFamiliesTest`, `GameSaveTest`, `TimeControlTest`, `OnlineProtocolTest` (messages du relais, recalage), `StockfishPlayerTest` (FEN et `findMove` uniquement ; pas de lancement du moteur natif en JVM). Les tests utilisent `org.junit` et `assertEquals(message, attendu, réel)` avec messages en français citant le FEN fautif.

## Notes dépôt

- `ameliorations.patch` (~100 Ko, racine) est un diff historique versionné par erreur probable ; il ne fait pas partie du build. Ne pas l'appliquer ni le modifier sans demande.
- `.gitignore` exclut `build/`, `.gradle/`, `local.properties`, clés de signature, APK/AAB et `app/release/`.
- Le build release n'est pas minifié (`isMinifyEnabled = false`), `versionCode = 1`.
- Branche principale : `main`, messages de commit courts en anglais.
