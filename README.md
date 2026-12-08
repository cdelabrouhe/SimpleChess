# SimpleChess

Jeu d'échecs sur Android : à deux joueurs sur le même écran, ou contre l'IA (Stockfish embarqué,
hors ligne, 4 niveaux). Kotlin + Jetpack Compose.

## Jouer contre l'IA
Menu > Nouvelle partie… > « Contre l'IA », puis choisir le niveau (Facile, Moyen, Difficile, Maître)
et la couleur. Le moteur est la bibliothèque `fr.axl-lvy:stockfish-multiplatform-lite` (Stockfish 18).

**Licence** : Stockfish est sous GPLv3. L'appli est à usage personnel ; si elle est un jour
distribuée (Play Store, APK partagé), elle devra être publiée sous GPLv3 avec son code source.

## Construire l'APK
1. Ouvrir ce dossier dans Android Studio (Ladybug ou plus récent), laisser Gradle se synchroniser.
2. Brancher un téléphone (débogage USB) puis cliquer sur Run, ou Build > Build APK(s).
   L'APK se trouve ensuite dans app/build/outputs/apk/debug/.

## Tests
Les règles sont vérifiées par des tests perft (app/src/test) : Build > Run tests, ou `./gradlew test`.
