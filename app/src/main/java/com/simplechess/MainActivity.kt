/*
 * SimpleChess - jeu d'échecs pour Android
 * Copyright (C) 2026 Christophe de Labrouhe
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.simplechess

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BgDark = Color(0xFF1F1B18)
internal val BarBg = Color(0xFF3A322C)
private val LightSquare = Color(0xFFEBD9B4)
private val DarkSquare = Color(0xFF9C6B45)
private val MoveGreen = Color(0xFF4CAF50)
internal val CheckRed = Color(0xFFE53935)
internal val SelectGold = Color(0xFFF2C94C)
internal val TextCream = Color(0xFFF5EBD7)
internal val InkDark = Color(0xFF2B2420)
internal val QuitBg = Color(0xFF4A4038)

private const val DONATE_URL = "https://ko-fi.com/cdelab"
private const val SOURCES_URL = "https://github.com/cdelabrouhe/SimpleChess"

/** Écrans du menu Options. */
private enum class OptionsPage { MENU, RULES, DONATE }

/** Durée d'affichage du trait rouge qui montre le dernier coup de l'IA. */
private const val AI_TRAIL_MS = 1000L

/** Durée du glissement linéaire de la pièce jouée par l'IA (comprise dans AI_TRAIL_MS). */
private const val AI_SLIDE_MS = 350

/** Pause avant la réponse de l'adversaire dans le mode Exercices. */
private const val EXERCISE_REPLY_DELAY_MS = 600L

/** Durée d'affichage de la flèche et de la coche vertes quand un exercice est résolu. */
private const val EXERCISE_SOLVED_MS = 1000L

/** Nombre de conseils (coup suggéré par Stockfish) disponibles par partie contre l'IA. */
private const val ADVICE_PER_GAME = 3

/** Pas de rafraîchissement de la pendule. */
private const val CLOCK_TICK_MS = 100L

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { ChessApp(onQuit = { finish() }) }
    }
}

/**
 * Réglages de la partie : 2 joueurs sur le même écran, un joueur contre Stockfish, ou le mode
 * Ouvertures (le joueur ne touche pas aux pièces : le bouton « Coup suivant » joue l'ouverture),
 * ou le mode Exercices (le joueur doit trouver le bon coup d'une position imposée), ou une partie en
 * ligne contre un autre joueur ([GameSettings.humanSide] est alors donné par le relais).
 */
enum class GameMode { TWO_PLAYERS, VS_AI, OPENINGS, EXERCISES, ONLINE }

data class GameSettings(
    val mode: GameMode = GameMode.TWO_PLAYERS,
    val humanSide: Side = Side.WHITE,
    val level: AiLevel = AiLevel.MEDIUM,
    val timeControl: TimeControl = TimeControl.NONE,
) {
    val vsAi: Boolean get() = mode == GameMode.VS_AI
    val aiSide: Side get() = humanSide.other
}

@Composable
fun ChessApp(onQuit: () -> Unit) {
    val context = LocalContext.current
    val exerciseProgress = remember { ExerciseProgress(context) }
    val openingProgress = remember { OpeningProgress(context) }
    var settings by remember { mutableStateOf(GameSettings()) }
    // Coups joués depuis la position de départ ; la position affichée en découle.
    var history by remember { mutableStateOf(GameHistory(Position.initial())) }
    val position by remember { derivedStateOf { history.position } }
    var selected by remember { mutableIntStateOf(-1) }
    var pendingPromotion by remember { mutableStateOf<List<Move>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var optionsPage by remember { mutableStateOf<OptionsPage?>(null) }
    // Au lancement, on propose d'emblée de choisir le mode (2 joueurs ou contre l'IA).
    var firstLaunch by remember { mutableStateOf(true) }
    var newGameOpen by remember { mutableStateOf(true) }
    var aiError by remember { mutableStateOf<String?>(null) }
    // Mode Ouvertures : ouverture jouée, nombre de coups déjà joués, et réglages en attente du choix.
    var currentOpening by remember { mutableStateOf<Opening?>(null) }
    var openingStep by remember { mutableIntStateOf(0) }
    var pendingOpenings by remember { mutableStateOf<GameSettings?>(null) }
    // Famille d'ouvertures choisie (étape 2 du choix : famille, puis ouverture de la famille).
    var pendingOpeningFamily by remember { mutableStateOf<OpeningFamily?>(null) }
    // Mode Exercices : exercices du thème choisi, exercice en cours, coups de la solution déjà
    // joués (les deux camps), état de l'exercice et réglages en attente du choix du thème.
    var exerciseList by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var exerciseIndex by remember { mutableIntStateOf(0) }
    var exerciseStep by remember { mutableIntStateOf(0) }
    var exerciseState by remember { mutableStateOf(ExerciseState.PLAYING) }
    var pendingExercises by remember { mutableStateOf<GameSettings?>(null) }
    // Exercice résolu : dernier coup du joueur, affichage de la flèche et de la coche (1 s), puis
    // fenêtre « exercice suivant / autre thème ».
    var solvedMove by remember { mutableStateOf<Move?>(null) }
    var showSolvedMark by remember { mutableStateOf(false) }
    var exerciseDialog by remember { mutableStateOf(false) }
    // Explication du thème, affichée une seule fois à l'entrée dans le thème (pas à l'exercice suivant).
    var introTheme by remember { mutableStateOf<ExerciseTheme?>(null) }
    // Mauvais coup : case visée, marquée d'une croix rouge avant que l'exercice recommence.
    var wrongSquare by remember { mutableIntStateOf(-1) }
    // Dernier coup de l'IA : sert au trait rouge (1 s) et au glissement de la pièce.
    var aiMoveHint by remember { mutableStateOf<Move?>(null) }
    val slide = remember { Animatable(1f) }
    // Pendule : temps restant de chaque camp (parties à 2 joueurs ou contre l'IA avec une cadence).
    var whiteMs by remember { mutableLongStateOf(0L) }
    var blackMs by remember { mutableLongStateOf(0L) }
    // Fin de partie par abandon ou au temps ; l'abandon attend d'abord une confirmation.
    var manualEnd by remember { mutableStateOf<ManualEnd?>(null) }
    var resignOpen by remember { mutableStateOf(false) }
    // Application masquée : la pendule s'arrête.
    var appPaused by remember { mutableStateOf(false) }
    // Partie en cours sauvegardée, proposée dans la fenêtre « Nouvelle partie ».
    val gameSaveStore = remember { GameSaveStore(context) }
    var savedGame by remember { mutableStateOf(gameSaveStore.load()) }
    // Position de départ d'une partie contre l'IA lancée depuis une ouverture (null = initiale).
    var customStart by remember { mutableStateOf<Position?>(null) }
    // Conseils : coups suggérés restants, conseil affiché, calcul en cours.
    var adviceLeft by remember { mutableIntStateOf(ADVICE_PER_GAME) }
    var adviceMove by remember { mutableStateOf<Move?>(null) }
    var adviceLoading by remember { mutableStateOf(false) }
    var adviceRequest by remember { mutableIntStateOf(0) }
    // Test d'ouverture : le joueur rejoue les coups de son camp, l'application joue l'autre camp.
    var openingTest by remember { mutableStateOf(false) }
    var testSide by remember { mutableStateOf(Side.WHITE) }
    var testState by remember { mutableStateOf(OpeningTestState.PLAYING) }
    var testErrors by remember { mutableIntStateOf(0) }
    var testRun by remember { mutableIntStateOf(0) }
    var testSidePicker by remember { mutableStateOf(false) }
    var continueAiOpen by remember { mutableStateOf(false) }
    // Mode en ligne. L'adresse du relais est vide dans un build sans mode en ligne.
    val relay = remember { BuildConfig.RELAY_URL.takeIf { it.isNotEmpty() }?.let { RelayClient(it) } }
    val ticketStore = remember { OnlineTicketStore(context) }
    var onlineRoom by remember { mutableStateOf<OnlineRoom?>(null) }
    // Numéro, dans la salle, de la partie contenue dans [history] ; 0 avant le premier état reçu.
    var onlineGameNumber by remember { mutableIntStateOf(0) }
    var onlineSetupOpen by remember { mutableStateOf(false) }
    var onlineFailure by remember { mutableStateOf<OnlineFailure?>(null) }

    val exerciseMode = settings.mode == GameMode.EXERCISES
    val exercise = exerciseList.getOrNull(exerciseIndex)

    val status = remember(history) { history.status() }
    // Mode Exercices : un mat est la solution, pas la fin d'une partie (pas de boîte de fin).
    val onlineGame = settings.mode == GameMode.ONLINE
    val onlineState = onlineRoom?.state
    val gameOver = manualEnd != null || (!exerciseMode && status.isOver) || (onlineGame && onlineState?.result != null)
    val legal = remember(position, selected) {
        if (selected >= 0) position.legalMovesFrom(selected) else emptyList()
    }
    val inCheck = status == Status.CHECK || status == Status.CHECKMATE
    val checkSquare = if (inCheck) position.kingSquare(position.turn) else -1

    val aiGame = settings.vsAi
    val openingsMode = settings.mode == GameMode.OPENINGS
    val aiTurn = aiGame && !gameOver && position.turn == settings.aiSide
    val openingTestMode = openingsMode && openingTest
    // Un seul joueur devant l'écran, face à un adversaire : l'IA ou un joueur en ligne.
    val facingOpponent = aiGame || onlineGame
    val clockEnabled = settings.timeControl.enabled && (settings.mode == GameMode.TWO_PLAYERS || aiGame)
    // En ligne, c'est le relais qui tient la pendule : elle est seulement affichée.
    val showClock = clockEnabled || (onlineGame && (onlineState?.baseSeconds ?: 0) > 0)

    // Recommence la partie, ou l'exercice en cours dans le mode Exercices.
    fun restart() {
        history = GameHistory(
            exerciseList.getOrNull(exerciseIndex)?.let { positionFromFen(it.fen) }
                ?: customStart
                ?: Position.initial(),
        )
        selected = -1
        pendingPromotion = null
        aiMoveHint = null
        openingStep = 0
        exerciseStep = 0
        exerciseState = ExerciseState.PLAYING
        solvedMove = null
        showSolvedMark = false
        exerciseDialog = false
        wrongSquare = -1
        whiteMs = settings.timeControl.baseMs
        blackMs = settings.timeControl.baseMs
        manualEnd = null
        resignOpen = false
        adviceLeft = ADVICE_PER_GAME
        adviceMove = null
        testState = OpeningTestState.PLAYING
        testErrors = 0
        testRun += 1
    }

    // Partie à 2 joueurs ou contre l'IA : on garde la partie en cours pour la reprendre au prochain
    // lancement, et on l'efface dès qu'elle est terminée.
    fun persistGame() {
        val mode = settings.mode
        if (firstLaunch || (mode != GameMode.TWO_PLAYERS && mode != GameMode.VS_AI)) return
        if (manualEnd != null || history.status().isOver) {
            gameSaveStore.clear()
            savedGame = null
            return
        }
        val game = SavedGame(
            mode = mode,
            humanSide = settings.humanSide,
            level = settings.level,
            timeControl = settings.timeControl,
            fen = position.toFen(),
            startFen = customStart?.toFen(),
            whiteMs = whiteMs,
            blackMs = blackMs,
            adviceLeft = adviceLeft,
            moves = history.moves.map { it.toUci() },
        )
        gameSaveStore.save(game)
        savedGame = game
    }

    fun resumeSavedGame() {
        val game = savedGame ?: return
        val restored = runCatching { game.restoreHistory() }.getOrNull() ?: return
        settings = GameSettings(game.mode, game.humanSide, game.level, game.timeControl)
        currentOpening = null
        openingTest = false
        exerciseList = emptyList()
        customStart = game.startFen?.let { runCatching { positionFromFen(it) }.getOrNull() }
        history = restored
        selected = -1
        pendingPromotion = null
        aiMoveHint = null
        manualEnd = null
        whiteMs = game.whiteMs
        blackMs = game.blackMs
        adviceLeft = game.adviceLeft
        adviceMove = null
        firstLaunch = false
        newGameOpen = false
    }

    // Prend une place dans une salle en ligne ; la partie elle-même arrive avec le premier état.
    fun enterOnline(ticket: OnlineTicket) {
        val client = relay ?: return
        settings = settings.copy(mode = GameMode.ONLINE, timeControl = TimeControl.NONE)
        currentOpening = null
        openingTest = false
        customStart = null
        exerciseList = emptyList()
        restart()
        onlineGameNumber = 0
        onlineRoom = OnlineRoom(client, ticket)
        onlineSetupOpen = false
        firstLaunch = false
    }

    // Quitte définitivement la salle et revient au choix d'une partie.
    fun leaveOnline() {
        onlineRoom = null
        ticketStore.clear()
        firstLaunch = true
        newGameOpen = true
    }

    // État reçu du relais. [refused] : il vient de refuser un message, son état fait foi. Renvoie faux
    // si l'adversaire a envoyé un coup illégal.
    fun onOnlineState(room: OnlineRoom, state: OnlineState, refused: Boolean): Boolean {
        ticketStore.save(room.ticket)
        if (settings.humanSide != state.you) settings = settings.copy(humanSide = state.you)
        val sync = syncOnline(history, onlineGameNumber, state, keepPending = !refused) ?: return false
        onlineGameNumber = state.game
        if (sync.history !== history) {
            selected = -1
            pendingPromotion = null
            history = sync.history
            aiMoveHint = sync.opponentMove
        }
        if (state.phase != OnlinePhase.PLAYING) {
            selected = -1
            pendingPromotion = null
            resignOpen = false
        }
        if (sync.pending) room.sendLastMove(history)
        // Fin annoncée par l'adversaire : on la confirme si l'échiquier dit la même chose.
        if (state.claim != null && state.claim == OnlineEndReason.of(history.status()) && history.position.turn == state.you) {
            room.send(OnlineAction.CONFIRM)
        }
        return true
    }

    // Temps ajouté à la pendule de [mover] après son coup (incrément de la cadence).
    fun addIncrement(mover: Side) {
        val control = settings.timeControl
        val timed = settings.mode == GameMode.TWO_PLAYERS || settings.mode == GameMode.VS_AI
        if (!timed || control.incrementMs <= 0L) return
        if (mover == Side.WHITE) whiteMs += control.incrementMs else blackMs += control.incrementMs
    }

    // Ouverture étudiée ou testée jusqu'au bout : la suivante sera suggérée au prochain lancement.
    fun finishOpening(opening: Opening) {
        val inFamily = openingsOf(opening.family)
        val idx = inFamily.indexOf(opening)
        if (idx >= 0) openingProgress.markFinished(opening.family, idx, inFamily.size)
    }

    // Mode Ouvertures, test : « Indice » désigne la pièce à jouer, sans dire où elle va.
    fun openingHint() {
        val opening = currentOpening ?: return
        if (testState != OpeningTestState.PLAYING) return
        val mover = if (openingStep % 2 == 0) Side.WHITE else Side.BLACK
        if (mover != testSide) return
        val move = opening.moves.getOrNull(openingStep)?.let { position.findMove(it) } ?: return
        selected = move.from
    }

    // Conseil : Stockfish (force maximale) suggère un coup au joueur contre l'IA.
    fun requestAdvice() {
        if (settings.mode != GameMode.VS_AI || position.turn != settings.humanSide) return
        if (adviceLeft <= 0 || adviceLoading || adviceMove != null) return
        adviceLoading = true
        adviceRequest += 1
    }

    fun loadExercises(list: List<Exercise>, index: Int) {
        exerciseList = list
        exerciseIndex = index
        restart()
    }

    fun nextExercise() {
        if (exerciseIndex + 1 < exerciseList.size) {
            exerciseIndex += 1
            restart()
        } else {
            // Dernier exercice du thème : on propose un autre thème.
            pendingExercises = settings
        }
    }

    // Mode Exercices : « Indice » désigne la pièce à jouer, sans dire où elle va.
    fun exerciseHint() {
        if (exerciseState != ExerciseState.PLAYING && exerciseState != ExerciseState.WRONG) return
        val expected = exerciseList.getOrNull(exerciseIndex)?.moves?.getOrNull(exerciseStep) ?: return
        val move = position.findMove(expected) ?: return
        exerciseState = ExerciseState.PLAYING
        wrongSquare = -1
        selected = move.from
    }

    // Coup du joueur. Dans le mode Exercices il n'est joué que s'il est dans la solution (ou s'il
    // donne mat) ; sinon la position ne change pas et l'état passe à WRONG.
    fun playHumanMove(move: Move) {
        val current = position
        val after = current.applyMove(move)
        selected = -1
        // Mode Ouvertures, test : seul le coup de l'ouverture est accepté.
        if (settings.mode == GameMode.OPENINGS && openingTest) {
            val opening = currentOpening ?: return
            val bookMove = opening.moves.getOrNull(openingStep)?.let { current.findMove(it) }
            if (move != bookMove) {
                testErrors += 1
                wrongSquare = move.to
                testState = OpeningTestState.WRONG
                return
            }
            history = history.play(move)
            aiMoveHint = null
            openingStep += 1
            if (openingStep >= opening.moves.size) {
                testState = OpeningTestState.DONE
                finishOpening(opening)
            } else {
                testState = OpeningTestState.REPLYING
            }
            return
        }
        // Lecture directe de l'état (et non des valeurs calculées à la composition) : cette
        // fonction peut être appelée depuis une closure périmée du plateau.
        val inExercise = settings.mode == GameMode.EXERCISES
        val exercise = exerciseList.getOrNull(exerciseIndex)
        if (inExercise) {
            val expected = exercise?.moves?.getOrNull(exerciseStep)?.let { current.findMove(it) }
            val mate = after.status() == Status.CHECKMATE
            if (!mate && move != expected) {
                wrongSquare = move.to
                exerciseState = ExerciseState.WRONG
                return
            }
            history = history.play(move)
            aiMoveHint = null
            exerciseStep += 1
            if (mate || exerciseStep >= (exercise?.moves?.size ?: 0)) {
                solvedMove = move
                exerciseState = ExerciseState.SOLVED
            } else {
                exerciseState = ExerciseState.REPLYING
            }
            return
        }
        addIncrement(current.turn)
        history = history.play(move)
        aiMoveHint = null
        if (settings.mode == GameMode.ONLINE) onlineRoom?.sendLastMove(history)
    }

    // Mode Ouvertures : le bouton « Coup suivant » joue le coup suivant de l'ouverture choisie.
    fun advanceOpening() {
        val opening = currentOpening ?: return
        if (openingStep >= opening.moves.size) return
        val move = position.findMove(opening.moves[openingStep]) ?: return
        history = history.play(move)
        selected = -1
        aiMoveHint = move
        openingStep += 1
        // Ouverture terminée : au prochain lancement, le sélecteur proposera la suivante.
        if (openingStep >= opening.moves.size) finishOpening(opening)
    }

    fun onSquareTapped(sq: Int) {
        val mode = settings.mode
        // Mode Ouvertures : le joueur n'a la main que pendant un test, sur les coups de son camp.
        if (mode == GameMode.OPENINGS) {
            val mover = if (openingStep % 2 == 0) Side.WHITE else Side.BLACK
            if (!openingTest || testState != OpeningTestState.PLAYING || mover != testSide) return
        }
        val current = position
        val liveAiTurn = mode == GameMode.VS_AI && current.turn == settings.aiSide &&
            !history.status().isOver
        if (liveAiTurn || pendingPromotion != null) return
        // En ligne : seulement ses propres coups, et tant que la partie est en cours.
        if (mode == GameMode.ONLINE) {
            val state = onlineRoom?.state ?: return
            if (state.phase != OnlinePhase.PLAYING || current.turn != state.you) return
        }
        // Mode Exercices : pas de jeu pendant la réponse de l'adversaire ni une fois résolu.
        if (mode == GameMode.EXERCISES) {
            if (exerciseState == ExerciseState.REPLYING || exerciseState == ExerciseState.SOLVED ||
                exerciseState == ExerciseState.WRONG
            ) return
        }
        if (history.status().isOver) return

        val from = selected
        val moves = if (from >= 0) current.legalMovesFrom(from).filter { it.to == sq } else emptyList()
        if (moves.size > 1) {
            pendingPromotion = moves
        } else if (moves.size == 1) {
            playHumanMove(moves.first())
        } else {
            val p = current.board[sq]
            selected = if (p != null && p.side == current.turn && sq != from) sq else -1
        }
    }

    // Tour de l'IA : Stockfish calcule hors du thread principal. Le calcul n'est jamais annulé en
    // plein milieu (NonCancellable) pour ne pas laisser de réponse périmée dans le moteur ; si la
    // partie a changé entre-temps, le résultat est simplement ignoré.
    LaunchedEffect(history, settings) {
        if (!aiTurn) return@LaunchedEffect
        val snapshot = history
        val level = settings.level
        try {
            val move = withContext(NonCancellable + Dispatchers.Default) {
                StockfishPlayer.bestMove(snapshot, level)
            }
            if (history !== snapshot || manualEnd != null) return@LaunchedEffect
            if (move == null) error("AI move not found")
            addIncrement(snapshot.position.turn)
            history = snapshot.play(move)
            selected = -1
            aiMoveHint = move
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            aiError = e.message ?: e.javaClass.simpleName
            settings = settings.copy(mode = GameMode.TWO_PLAYERS)
        }
    }

    // Pendule : le camp qui a le trait perd du temps ; le drapeau tombe à zéro. Elle s'arrête quand
    // un menu est ouvert ou que l'application passe à l'arrière-plan.
    val clockPaused = appPaused || menuOpen || newGameOpen || optionsPage != null || resignOpen ||
        pendingOpenings != null || pendingExercises != null
    val clockRunning = clockEnabled && !gameOver && !clockPaused
    LaunchedEffect(clockRunning) {
        if (!clockRunning) return@LaunchedEffect
        var last = SystemClock.elapsedRealtime()
        while (true) {
            delay(CLOCK_TICK_MS)
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - last
            last = now
            val side = position.turn
            val left = (if (side == Side.WHITE) whiteMs else blackMs) - elapsed
            if (left <= 0L) {
                if (side == Side.WHITE) whiteMs = 0L else blackMs = 0L
                val reason = if (hasMatingMaterial(position, side.other)) EndReason.TIMEOUT else EndReason.TIMEOUT_DRAW
                manualEnd = ManualEnd(reason, side)
                return@LaunchedEffect
            }
            if (side == Side.WHITE) whiteMs = left else blackMs = left
        }
    }

    // Mode en ligne : connexion à la salle, coupée quand l'application est à l'arrière-plan. La place
    // est gardée par le relais : au retour, la partie est rechargée en entier.
    LaunchedEffect(settings.mode) {
        if (settings.mode != GameMode.ONLINE) onlineRoom = null
    }
    LaunchedEffect(onlineRoom, appPaused) {
        val room = onlineRoom ?: return@LaunchedEffect
        if (appPaused) return@LaunchedEffect
        val failure = room.run { state, refused -> onOnlineState(room, state, refused) }
        if (failure.isFinal && ticketStore.load() == room.ticket) ticketStore.clear()
        onlineFailure = failure
        onlineRoom = null
    }
    // Pendule du relais : décompte local entre deux états, sans jamais faire tomber le drapeau.
    LaunchedEffect(onlineState) {
        val state = onlineState ?: return@LaunchedEffect
        val received = SystemClock.elapsedRealtime()
        whiteMs = state.whiteMs
        blackMs = state.blackMs
        while (state.running != null) {
            delay(CLOCK_TICK_MS)
            val elapsed = SystemClock.elapsedRealtime() - received
            if (state.running == Side.WHITE) whiteMs = (state.whiteMs - elapsed).coerceAtLeast(0L)
            else blackMs = (state.blackMs - elapsed).coerceAtLeast(0L)
        }
    }

    // Sauvegarde de la partie à chaque changement, et quand l'application passe à l'arrière-plan.
    LaunchedEffect(history, settings, manualEnd, firstLaunch) {
        persistGame()
    }
    val lifecycle = (context as? ComponentActivity)?.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    appPaused = true
                    persistGame()
                }
                Lifecycle.Event.ON_START -> appPaused = false
                else -> {}
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    // Conseil : le coup suggéré disparaît dès que la position change.
    LaunchedEffect(history) {
        adviceMove = null
    }
    LaunchedEffect(adviceRequest) {
        if (adviceRequest == 0) return@LaunchedEffect
        val snapshot = history
        try {
            val move = withContext(NonCancellable + Dispatchers.Default) {
                StockfishPlayer.bestMove(snapshot, AiLevel.MASTER)
            }
            if (history === snapshot && move != null) {
                adviceMove = move
                adviceLeft -= 1
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Pas de conseil possible : le joueur garde son conseil et poursuit la partie.
        }
        adviceLoading = false
    }

    // Test d'ouverture : l'application joue les coups de l'autre camp, après une courte pause.
    LaunchedEffect(openingTest, openingStep, testState, testRun) {
        if (!openingTest || settings.mode != GameMode.OPENINGS) return@LaunchedEffect
        if (testState != OpeningTestState.PLAYING && testState != OpeningTestState.REPLYING) return@LaunchedEffect
        val opening = currentOpening ?: return@LaunchedEffect
        if (openingStep >= opening.moves.size) return@LaunchedEffect
        val mover = if (openingStep % 2 == 0) Side.WHITE else Side.BLACK
        if (mover == testSide) {
            if (testState == OpeningTestState.REPLYING) testState = OpeningTestState.PLAYING
            return@LaunchedEffect
        }
        delay(EXERCISE_REPLY_DELAY_MS)
        val move = position.findMove(opening.moves[openingStep]) ?: return@LaunchedEffect
        history = history.play(move)
        selected = -1
        aiMoveHint = move
        openingStep += 1
        if (openingStep >= opening.moves.size) {
            testState = OpeningTestState.DONE
            finishOpening(opening)
        } else {
            testState = OpeningTestState.PLAYING
        }
    }

    // Test d'ouverture : mauvais coup. Croix rouge pendant 1 s ; la position ne change pas.
    LaunchedEffect(testState) {
        if (testState != OpeningTestState.WRONG) return@LaunchedEffect
        delay(EXERCISE_SOLVED_MS)
        wrongSquare = -1
        testState = OpeningTestState.PLAYING
    }

    // Mode Exercices : après un bon coup, l'adversaire répond avec le coup prévu par la solution.
    LaunchedEffect(exerciseState, exerciseStep) {
        if (exerciseState != ExerciseState.REPLYING) return@LaunchedEffect
        val current = exerciseList.getOrNull(exerciseIndex) ?: return@LaunchedEffect
        val reply = current.moves.getOrNull(exerciseStep) ?: return@LaunchedEffect
        delay(EXERCISE_REPLY_DELAY_MS)
        val move = position.findMove(reply) ?: return@LaunchedEffect
        history = history.play(move)
        selected = -1
        aiMoveHint = move
        exerciseStep += 1
        exerciseState = if (exerciseStep >= (current.moves.size)) {
            ExerciseState.SOLVED
        } else {
            ExerciseState.PLAYING
        }
    }

    // Mode Exercices : exercice résolu. Flèche et coche vertes pendant 1 s, puis soit la fenêtre
    // « exercice suivant / autre thème », soit (dernier exercice du thème) le choix du thème.
    LaunchedEffect(exerciseState) {
        if (exerciseState != ExerciseState.SOLVED) return@LaunchedEffect
        showSolvedMark = true
        // On mémorise tout de suite l'exercice résolu : au prochain lancement, le thème reprend au suivant.
        exerciseList.getOrNull(exerciseIndex)?.let {
            exerciseProgress.markSolved(it.theme, exerciseIndex, exerciseList.size)
        }
        delay(EXERCISE_SOLVED_MS)
        showSolvedMark = false
        if (exerciseIndex + 1 >= exerciseList.size) {
            pendingExercises = settings
        } else {
            exerciseDialog = true
        }
    }

    // Mode Exercices : mauvais coup. La pièce reste en place, une croix rouge marque la case visée
    // pendant 1 s, puis l'exercice recommence automatiquement.
    LaunchedEffect(exerciseState) {
        if (exerciseState != ExerciseState.WRONG) return@LaunchedEffect
        delay(EXERCISE_SOLVED_MS)
        restart()
    }

    // Animation du coup de l'IA, dans un effet à part : l'effet ci-dessus est relancé dès que la
    // position change. La pièce glisse linéairement, le trait rouge reste affiché AI_TRAIL_MS.
    LaunchedEffect(aiMoveHint) {
        if (aiMoveHint == null) {
            slide.snapTo(1f)
            return@LaunchedEffect
        }
        slide.snapTo(0f)
        launch { slide.animateTo(1f, tween(AI_SLIDE_MS, easing = LinearEasing)) }
        delay(AI_TRAIL_MS)
        aiMoveHint = null
    }

    // Deux joueurs : le joueur noir lit la barre du haut à l'envers. Contre l'IA : un seul joueur
    // face à l'écran ; s'il joue les Noirs, le plateau est tourné pour qu'il soit en bas.
    // Exercices : un seul joueur, le camp qui a le trait est en bas.
    val exerciseSide = exercise?.playerSide ?: Side.WHITE
    val topSide = if (facingOpponent) settings.humanSide.other
    else if (exerciseMode) exerciseSide.other
    else if (openingTestMode) testSide.other
    else Side.BLACK
    val bottomSide = if (facingOpponent) settings.humanSide
    else if (exerciseMode) exerciseSide
    else if (openingTestMode) testSide
    else Side.WHITE
    val boardRotated = (facingOpponent && settings.humanSide == Side.BLACK) ||
        (exerciseMode && exerciseSide == Side.BLACK) ||
        (openingTestMode && testSide == Side.BLACK)
    val singleViewer = facingOpponent || openingsMode || exerciseMode
    // Exercice résolu : flèche verte de la pièce qui a joué jusqu'au roi mat (ou, sans mat, de la
    // case de départ à la case d'arrivée) et coche verte sur sa cible.
    val solvedMark = solvedMove?.takeIf { showSolvedMark }?.let { m ->
        if (status == Status.CHECKMATE) {
            SolvedMark(from = m.to, to = position.kingSquare(position.turn))
        } else {
            SolvedMark(from = m.from, to = m.to)
        }
    }
    // Fin de l'ouverture : plus de joueur « actif », c'est le bouton Menu qui est mis en avant.
    val openingDone = openingsMode && currentOpening != null && openingStep >= currentOpening!!.moves.size
    val piecesFlipped = if (facingOpponent || exerciseMode || openingTestMode) boardRotated else if (openingsMode) false else position.turn == Side.BLACK
    // Conseil : flèche verte (sans coche) du coup suggéré.
    val adviceMark = adviceMove?.let { SolvedMark(from = it.from, to = it.to, tick = false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .systemBarsPadding()
            .padding(12.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
        ) {
            PlayerBar(
                side = topSide,
                turn = position.turn,
                status = status,
                modifier = if (singleViewer) Modifier else Modifier.rotate(180f),
                isAi = aiGame,
                isRemote = onlineGame,
                plain = openingsMode || exerciseMode,
                dimmed = openingDone,
                clockMs = if (showClock) (if (topSide == Side.WHITE) whiteMs else blackMs) else null,
            )
            Spacer(Modifier.height(6.dp))
            // Pas de pièces capturées dans les exercices : la position de départ est incomplète.
            if (!exerciseMode) {
                CapturedStrip(
                    capturedBy = topSide,
                    position = position,
                    modifier = if (singleViewer) Modifier else Modifier.rotate(180f),
                )
                Spacer(Modifier.height(6.dp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rotate(if (boardRotated) 180f else 0f),
            ) {
                Board(
                    position = position,
                    selected = selected,
                    targets = legal.map { it.to }.toSet(),
                    checkSquare = checkSquare,
                    flipped = piecesFlipped,
                    onTap = ::onSquareTapped,
                    aiMove = aiMoveHint,
                    slideProgress = { slide.value },
                    solvedMark = solvedMark ?: adviceMark,
                    wrongSquare = if (exerciseState == ExerciseState.WRONG ||
                        (openingTestMode && testState == OpeningTestState.WRONG)
                    ) wrongSquare else -1,
                )
            }
            Spacer(Modifier.height(6.dp))
            if (!exerciseMode) {
                CapturedStrip(capturedBy = bottomSide, position = position)
                Spacer(Modifier.height(6.dp))
            }
            PlayerBar(
                bottomSide, position.turn, status,
                plain = openingsMode || exerciseMode,
                dimmed = openingDone,
                clockMs = if (showClock) (if (bottomSide == Side.WHITE) whiteMs else blackMs) else null,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (openingsMode) {
            OpeningPanel(
                opening = currentOpening,
                step = openingStep,
                test = if (openingTest) testState else null,
                errors = testErrors,
            )
            Spacer(Modifier.height(8.dp))
            val openingTotal = currentOpening?.moves?.size ?: 0
            if (openingTest) {
                if (testState == OpeningTestState.DONE) {
                    ActionButton(
                        label = stringResource(R.string.openings_play_ai),
                        onClick = { continueAiOpen = true },
                    )
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        label = stringResource(R.string.openings_study),
                        onClick = {
                            openingTest = false
                            restart()
                        },
                    )
                } else {
                    ActionButton(
                        label = stringResource(R.string.exercises_hint),
                        onClick = { openingHint() },
                    )
                }
            } else {
                if (openingStep < openingTotal) {
                    ActionButton(
                        label = stringResource(R.string.openings_next_move),
                        onClick = { advanceOpening() },
                    )
                } else {
                    // Ouverture terminée : un message bien visible, puis la suite possible.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.openings_done),
                            color = SelectGold,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    ActionButton(
                        label = stringResource(R.string.openings_play_ai),
                        onClick = { continueAiOpen = true },
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    label = stringResource(R.string.openings_test),
                    onClick = { testSidePicker = true },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        if (exerciseMode && exercise != null) {
            ExercisePanel(
                exercise = exercise,
                index = exerciseIndex,
                total = exerciseList.size,
                state = exerciseState,
            )
            Spacer(Modifier.height(8.dp))
            if (exerciseState == ExerciseState.SOLVED) {
                val last = exerciseIndex + 1 >= exerciseList.size
                ActionButton(
                    label = stringResource(if (last) R.string.exercises_other_theme else R.string.exercises_next),
                    onClick = { nextExercise() },
                )
            } else {
                ActionButton(
                    label = stringResource(R.string.exercises_hint),
                    onClick = { exerciseHint() },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        onlineRoom?.let { room ->
            OnlinePanel(room)
            Spacer(Modifier.height(8.dp))
        }
        if (aiGame && !gameOver && (adviceLeft > 0 || adviceLoading)) {
            ActionButton(
                label = if (adviceLoading) {
                    stringResource(R.string.advice_thinking)
                } else {
                    stringResource(R.string.advice_button, adviceLeft)
                },
                onClick = { requestAdvice() },
            )
            Spacer(Modifier.height(8.dp))
        }
        MenuButton(onClick = { menuOpen = true }, highlighted = openingDone)
    }

    if (menuOpen) {
        // Hors connexion, le relais ne recevrait ni l'abandon ni la proposition de nulle.
        val onlinePlaying = onlineGame && onlineRoom?.connected == true && onlineState?.phase == OnlinePhase.PLAYING
        val canResign = (settings.mode == GameMode.TWO_PLAYERS || aiGame || onlinePlaying) && !gameOver
        val canOfferDraw = onlinePlaying && !gameOver && onlineState.drawOffer == null
        val resignAction: (() -> Unit)? = if (canResign) {
            {
                menuOpen = false
                resignOpen = true
            }
        } else {
            null
        }
        MenuDialog(
            onResign = resignAction,
            onOfferDraw = if (canOfferDraw) {
                {
                    menuOpen = false
                    onlineRoom?.send(OnlineAction.DRAW)
                }
            } else {
                null
            },
            onRestart = if (onlineGame) {
                null
            } else {
                {
                    restart()
                    menuOpen = false
                }
            },
            onNewGame = {
                menuOpen = false
                newGameOpen = true
            },
            onOptions = {
                menuOpen = false
                optionsPage = OptionsPage.MENU
            },
            onQuit = onQuit,
            onClose = { menuOpen = false },
        )
    }

    if (newGameOpen) {
        NewGameDialog(
            initial = settings,
            canResume = savedGame != null &&
                (firstLaunch || settings.mode == GameMode.OPENINGS || settings.mode == GameMode.EXERCISES || onlineGame),
            onResume = { resumeSavedGame() },
            onlineAvailable = relay != null,
            onStart = { chosen ->
                if (chosen.mode == GameMode.OPENINGS) {
                    // Le mode Ouvertures demande d'abord de choisir une famille, puis une ouverture.
                    pendingOpenings = chosen
                    newGameOpen = false
                } else if (chosen.mode == GameMode.ONLINE) {
                    // Le mode en ligne demande d'abord de créer une partie ou d'en rejoindre une.
                    onlineSetupOpen = true
                    newGameOpen = false
                } else if (chosen.mode == GameMode.EXERCISES) {
                    // Le mode Exercices demande d'abord de choisir un thème.
                    pendingExercises = chosen
                    newGameOpen = false
                } else {
                    settings = chosen
                    currentOpening = null
                    openingTest = false
                    customStart = null
                    exerciseList = emptyList()
                    restart()
                    firstLaunch = false
                    newGameOpen = false
                }
            },
            onCancel = { newGameOpen = false },
            onOptions = { optionsPage = OptionsPage.MENU },
            onQuit = onQuit,
            cancellable = !firstLaunch,
        )
    }

    if (onlineSetupOpen && relay != null) {
        OnlineSetupDialog(
            relay = relay,
            resumable = remember { ticketStore.load() },
            onEnter = { enterOnline(it) },
            onBack = {
                onlineSetupOpen = false
                newGameOpen = true
            },
        )
    }

    onlineRoom?.let { room ->
        if (!newGameOpen && !onlineSetupOpen && (room.state == null || room.state?.phase == OnlinePhase.WAITING)) {
            OnlineWaitingDialog(
                room,
                onCancel = {
                    if (room.state == null) {
                        // Pas encore connecté : une partie à reprendre doit rester disponible.
                        onlineRoom = null
                        firstLaunch = true
                        onlineSetupOpen = true
                    } else {
                        leaveOnline()
                    }
                },
            )
        }
    }

    onlineFailure?.let { failure ->
        MessageDialog(
            title = stringResource(R.string.online_title),
            message = stringResource(failure.messageRes),
            onOk = {
                onlineFailure = null
                firstLaunch = true
                onlineSetupOpen = true
            },
        )
    }

    optionsPage?.let { page ->
        when (page) {
            OptionsPage.MENU -> OptionsDialog(
                onRules = { optionsPage = OptionsPage.RULES },
                onDonate = { optionsPage = OptionsPage.DONATE },
                onClose = { optionsPage = null },
            )
            OptionsPage.RULES -> InfoDialog(
                title = stringResource(R.string.rules_title),
                body = stringResource(R.string.rules_text),
                onBack = { optionsPage = OptionsPage.MENU },
            )
            OptionsPage.DONATE -> DonateDialog(onBack = { optionsPage = OptionsPage.MENU })
        }
    }

    pendingOpenings?.let { chosen ->
        val family = pendingOpeningFamily
        if (family == null) {
            OpeningFamilyDialog(
                onPick = { pendingOpeningFamily = it },
                onBack = {
                    pendingOpenings = null
                    newGameOpen = true
                },
            )
        } else {
            val inFamily = openingsOf(family)
            OpeningPickerDialog(
                family = family,
                openings = inFamily,
                suggested = openingProgress.nextIndex(family, inFamily.size),
                onPick = { opening ->
                    settings = chosen
                    currentOpening = opening
                    openingTest = false
                    customStart = null
                    exerciseList = emptyList()
                    restart()
                    firstLaunch = false
                    pendingOpenings = null
                    pendingOpeningFamily = null
                },
                onBack = { pendingOpeningFamily = null },
            )
        }
    }

    if (exerciseDialog) {
        ExerciseSolvedDialog(
            onNext = {
                exerciseDialog = false
                nextExercise()
            },
            onThemes = {
                exerciseDialog = false
                pendingExercises = settings
            },
            onClose = { exerciseDialog = false },
        )
    }

    pendingExercises?.let { chosen ->
        ExerciseThemeDialog(
            onPick = { theme ->
                settings = chosen
                currentOpening = null
                openingTest = false
                customStart = null
                val list = exercisesOf(theme)
                loadExercises(list, exerciseProgress.nextIndex(theme, list.size))
                introTheme = theme
                firstLaunch = false
                pendingExercises = null
            },
            onBack = {
                pendingExercises = null
                newGameOpen = true
            },
        )
    }

    introTheme?.let { theme ->
        MessageDialog(
            title = stringResource(theme.labelRes),
            message = stringResource(theme.descRes),
            onOk = { introTheme = null },
        )
    }

    aiError?.let { message ->
        MessageDialog(
            title = stringResource(R.string.ai_unavailable_title),
            message = stringResource(R.string.ai_unavailable_message, message),
            onOk = { aiError = null },
        )
    }

    pendingPromotion?.let { moves ->
        PromotionDialog(
            side = position.turn,
            onChoose = { kind ->
                val move = moves.firstOrNull { it.promotion == kind } ?: moves.first()
                pendingPromotion = null
                playHumanMove(move)
            },
            onCancel = { pendingPromotion = null },
        )
    }

    if (resignOpen) {
        ResignDialog(
            singlePlayer = facingOpponent,
            humanSide = settings.humanSide,
            onResign = { loser ->
                if (onlineGame) onlineRoom?.send(OnlineAction.RESIGN) else manualEnd = ManualEnd(EndReason.RESIGN, loser)
                resignOpen = false
            },
            onCancel = { resignOpen = false },
        )
    }

    if (testSidePicker) {
        TestSideDialog(
            onPick = { side ->
                testSidePicker = false
                testSide = side
                openingTest = true
                restart()
            },
            onCancel = { testSidePicker = false },
        )
    }

    if (continueAiOpen) {
        ContinueAiDialog(
            initialSide = if (openingTest) testSide else Side.WHITE,
            initialLevel = settings.level,
            onStart = { side, level ->
                continueAiOpen = false
                val start = position
                settings = GameSettings(GameMode.VS_AI, side, level)
                currentOpening = null
                openingTest = false
                exerciseList = emptyList()
                customStart = start
                restart()
            },
            onCancel = { continueAiOpen = false },
        )
    }

    if (gameOver && onlineGame) {
        onlineRoom?.let { room ->
            if (!newGameOpen) OnlineEndDialog(room, position, status, onLeave = { leaveOnline() })
        }
    } else if (gameOver) {
        val end = manualEnd
        val (title, message) = if (end != null) {
            when (end.reason) {
                EndReason.RESIGN -> stringResource(R.string.resign_title) to when {
                    aiGame -> stringResource(R.string.resign_end_you)
                    end.loser == Side.WHITE -> stringResource(R.string.resign_end_white)
                    else -> stringResource(R.string.resign_end_black)
                }
                EndReason.TIMEOUT -> stringResource(R.string.timeout_title) to when {
                    aiGame && end.loser == settings.humanSide -> stringResource(R.string.ai_wins)
                    aiGame -> stringResource(R.string.you_win)
                    end.loser == Side.WHITE -> stringResource(R.string.black_wins)
                    else -> stringResource(R.string.white_wins)
                }
                EndReason.TIMEOUT_DRAW -> stringResource(R.string.draw_title) to stringResource(R.string.timeout_draw_message)
            }
        } else when (status) {
            Status.CHECKMATE -> {
                val loser = position.turn
                stringResource(R.string.checkmate_title) to when {
                    aiGame && loser == settings.humanSide -> stringResource(R.string.ai_wins)
                    aiGame -> stringResource(R.string.you_win)
                    loser == Side.WHITE -> stringResource(R.string.black_wins)
                    else -> stringResource(R.string.white_wins)
                }
            }
            Status.STALEMATE -> stringResource(R.string.stalemate_title) to stringResource(R.string.stalemate_message)
            Status.THREEFOLD_REPETITION -> stringResource(R.string.draw_title) to stringResource(R.string.threefold_message)
            Status.FIFTY_MOVES -> stringResource(R.string.draw_title) to stringResource(R.string.fifty_moves_message)
            else -> stringResource(R.string.draw_title) to stringResource(R.string.insufficient_message)
        }
        EndDialog(
            title = title,
            message = message,
            onRestart = ::restart,
            onQuit = onQuit,
            mirrored = !aiGame,
        )
    }
}

@Composable
fun NewGameDialog(
    initial: GameSettings,
    canResume: Boolean = false,
    onResume: () -> Unit = {},
    onlineAvailable: Boolean = false,
    onStart: (GameSettings) -> Unit,
    onCancel: () -> Unit,
    onOptions: () -> Unit,
    onQuit: () -> Unit,
    cancellable: Boolean = true,
) {
    var mode by remember { mutableStateOf(initial.mode) }
    var humanSide by remember { mutableStateOf(initial.humanSide) }
    var level by remember { mutableStateOf(initial.level) }
    var timeControl by remember { mutableStateOf(initial.timeControl) }
    val levels = AiLevel.entries
    val controls = TimeControl.entries

    Dialog(
        onDismissRequest = { if (cancellable) onCancel() },
        properties = DialogProperties(
            dismissOnBackPress = cancellable,
            dismissOnClickOutside = cancellable,
        ),
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.new_game), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            if (canResume) {
                DialogButton(stringResource(R.string.resume_game), SelectGold, InkDark, onResume, Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
            }
            SectionLabel(stringResource(R.string.mode))
            ChoiceRow(
                listOf(stringResource(R.string.mode_two_players), stringResource(R.string.mode_vs_ai)),
                if (mode == GameMode.TWO_PLAYERS || mode == GameMode.VS_AI) mode.ordinal else -1,
            ) { mode = GameMode.entries[it] }
            Spacer(Modifier.height(8.dp))
            ChoiceRow(
                listOf(stringResource(R.string.mode_openings), stringResource(R.string.mode_exercises)),
                when (mode) {
                    GameMode.OPENINGS -> 0
                    GameMode.EXERCISES -> 1
                    else -> -1
                },
            ) { mode = if (it == 0) GameMode.OPENINGS else GameMode.EXERCISES }
            if (onlineAvailable) {
                Spacer(Modifier.height(8.dp))
                ChoiceRow(listOf(stringResource(R.string.mode_online)), if (mode == GameMode.ONLINE) 0 else -1) {
                    mode = GameMode.ONLINE
                }
            }
            if (mode == GameMode.VS_AI) {
                Spacer(Modifier.height(14.dp))
                SectionLabel(stringResource(R.string.level))
                ChoiceRow(levels.take(2).map { stringResource(it.labelRes) }, levels.indexOf(level)) { level = levels[it] }
                Spacer(Modifier.height(8.dp))
                ChoiceRow(levels.drop(2).map { stringResource(it.labelRes) }, levels.indexOf(level) - 2) { level = levels[it + 2] }
                Spacer(Modifier.height(14.dp))
                SectionLabel(stringResource(R.string.you_play))
                ChoiceRow(listOf(stringResource(R.string.play_white), stringResource(R.string.play_black)), if (humanSide == Side.WHITE) 0 else 1) {
                    humanSide = if (it == 0) Side.WHITE else Side.BLACK
                }
            }
            if (mode == GameMode.TWO_PLAYERS || mode == GameMode.VS_AI) {
                Spacer(Modifier.height(14.dp))
                SectionLabel(stringResource(R.string.clock_section))
                ChoiceRow(controls.take(3).map { stringResource(it.labelRes) }, controls.indexOf(timeControl)) { timeControl = controls[it] }
                Spacer(Modifier.height(8.dp))
                ChoiceRow(controls.drop(3).map { stringResource(it.labelRes) }, controls.indexOf(timeControl) - 3) { timeControl = controls[it + 3] }
            }
            Spacer(Modifier.height(20.dp))
            DialogButton(
                stringResource(
                    when (mode) {
                        GameMode.OPENINGS -> R.string.openings_start
                        GameMode.EXERCISES -> R.string.exercises_start
                        GameMode.ONLINE -> R.string.online_start
                        else -> R.string.start
                    },
                ),
                SelectGold,
                InkDark,
                { onStart(GameSettings(mode, humanSide, level, timeControl)) },
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.menu_options), QuitBg, TextCream, onOptions, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.quit), QuitBg, TextCream, onQuit, Modifier.fillMaxWidth())
            if (cancellable) {
                Spacer(Modifier.height(10.dp))
                DialogButton(stringResource(R.string.cancel), InkDark, TextCream, onCancel, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text,
        color = TextCream.copy(alpha = 0.7f),
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
    )
}

/** Une rangée de choix exclusifs ; [selectedIndex] hors de la rangée = aucun choix surligné. */
@Composable
internal fun ChoiceRow(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selectedIndex
            DialogButton(
                label,
                if (sel) SelectGold else InkDark,
                if (sel) InkDark else TextCream,
                { onSelect(i) },
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun MessageDialog(title: String, message: String, onOk: () -> Unit) {
    Dialog(onDismissRequest = onOk) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text(message, color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            DialogButton(stringResource(R.string.ok), SelectGold, InkDark, onOk, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun MenuButton(onClick: () -> Unit, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) SelectGold else BarBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.menu), color = if (highlighted) InkDark else TextCream, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

/** Bouton secondaire (gris) sur toute la largeur. */
@Composable
fun SecondaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(QuitBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = TextCream,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Bouton doré sur toute la largeur. */
@Composable
fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SelectGold)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = InkDark,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun MenuDialog(
    onResign: (() -> Unit)? = null,
    onOfferDraw: (() -> Unit)? = null,
    onRestart: (() -> Unit)?,
    onNewGame: () -> Unit,
    onOptions: () -> Unit,
    onQuit: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.menu), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            if (onRestart != null) {
                DialogButton(stringResource(R.string.menu_restart), SelectGold, InkDark, onRestart, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            DialogButton(stringResource(R.string.menu_new_game), QuitBg, TextCream, onNewGame, Modifier.fillMaxWidth())
            if (onOfferDraw != null) {
                Spacer(Modifier.height(10.dp))
                DialogButton(stringResource(R.string.menu_offer_draw), QuitBg, TextCream, onOfferDraw, Modifier.fillMaxWidth())
            }
            if (onResign != null) {
                Spacer(Modifier.height(10.dp))
                DialogButton(stringResource(R.string.menu_resign), QuitBg, TextCream, onResign, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.menu_options), QuitBg, TextCream, onOptions, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.menu_quit), QuitBg, TextCream, onQuit, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.menu_resume), InkDark, TextCream, onClose, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun PlayerBar(
    side: Side,
    turn: Side,
    status: Status,
    modifier: Modifier = Modifier,
    isAi: Boolean = false,
    isRemote: Boolean = false,
    plain: Boolean = false,
    dimmed: Boolean = false,
    clockMs: Long? = null,
) {
    val sideName = stringResource(if (side == Side.WHITE) R.string.white else R.string.black)
    val name = when {
        isAi -> stringResource(R.string.name_ai, sideName)
        isRemote -> stringResource(R.string.name_opponent, sideName)
        else -> sideName
    }
    val active = side == turn && !dimmed
    val text = when {
        plain -> name
        active && status == Status.CHECKMATE -> stringResource(R.string.bar_checkmate, name)
        active && status == Status.CHECK -> stringResource(R.string.bar_check, name)
        active && status.isDraw -> stringResource(R.string.bar_draw, name)
        active && (isAi || isRemote) -> stringResource(R.string.bar_thinking, name)
        active -> stringResource(R.string.bar_your_turn, name)
        else -> name
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) SelectGold else BarBg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (active) InkDark else TextCream,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        if (clockMs != null) {
            Text(
                text = formatClock(clockMs),
                color = if (clockMs < 10_000L) CheckRed else if (active) InkDark else TextCream,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
            )
        }
    }
}

/** Pièces de [side] qui ne sont plus sur l'échiquier, de la plus forte à la plus faible. */
private fun capturedPieces(position: Position, side: Side): List<Piece> {
    val initial = mapOf(
        Kind.QUEEN to 1,
        Kind.ROOK to 2,
        Kind.BISHOP to 2,
        Kind.KNIGHT to 2,
        Kind.PAWN to 8,
    )
    val counts = mutableMapOf<Kind, Int>()
    for (sq in 0 until 64) {
        val p = position.board[sq] ?: continue
        if (p.side == side) counts[p.kind] = (counts[p.kind] ?: 0) + 1
    }
    // Les pièces en surplus sont des pions promus : ils ne comptent pas comme des pions pris.
    val promoted = initial.keys.filter { it != Kind.PAWN }
        .sumOf { maxOf(0, (counts[it] ?: 0) - initial.getValue(it)) }
    val result = ArrayList<Piece>()
    for (kind in listOf(Kind.QUEEN, Kind.ROOK, Kind.BISHOP, Kind.KNIGHT, Kind.PAWN)) {
        val have = counts[kind] ?: 0
        val missing = if (kind == Kind.PAWN) {
            initial.getValue(kind) - have - promoted
        } else {
            initial.getValue(kind) - have
        }
        repeat(maxOf(0, missing)) { result.add(Piece(kind, side)) }
    }
    return result
}

/** Bande des pièces adverses prises par [capturedBy], affichée entre la barre du joueur et l'échiquier. */
@Composable
fun CapturedStrip(capturedBy: Side, position: Position, modifier: Modifier = Modifier) {
    val captured = remember(position) { capturedPieces(position, capturedBy.other) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DarkSquare),
    ) {
        val pieceSize = size.height * 0.88f
        val step = pieceSize * 0.62f
        val top = (size.height - pieceSize) / 2f
        var x = size.height * 0.15f
        var previous: Kind? = null
        for (piece in captured) {
            // Petit espace entre deux types de pièces différents.
            if (previous != null && previous != piece.kind) x += step * 0.5f
            drawPiece(piece, Offset(x, top), pieceSize)
            x += step
            previous = piece.kind
        }
    }
}

/**
 * Exercice résolu : flèche verte de [from] à [to] et coche verte sur la case [to]. Sans [tick],
 * seule la flèche est dessinée (coup conseillé).
 */
class SolvedMark(val from: Int, val to: Int, val tick: Boolean = true)

private fun DrawScope.drawSolvedMark(mark: SolvedMark, cell: Float, flipped: Boolean) {
    fun center(sq: Int) = Offset((sq % 8 + 0.5f) * cell, (sq / 8 + 0.5f) * cell)
    val start = center(mark.from)
    val end = center(mark.to)
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = kotlin.math.sqrt(dx * dx + dy * dy)
    if (length > 0f) {
        val ux = dx / length
        val uy = dy / length
        val headLength = cell * 0.4f
        val headHalf = cell * 0.24f
        // La flèche s'arrête au bord de la case cible, pour ne pas cacher le roi.
        val tip = end - Offset(ux, uy) * (cell * 0.32f)
        val baseCenter = tip - Offset(ux, uy) * headLength
        val shaftStart = start + Offset(ux, uy) * (cell * 0.3f)
        val arrowColor = MoveGreen.copy(alpha = 0.92f)
        // Flèche trop courte (cases voisines) : on ne dessine que la pointe.
        if ((baseCenter.x - shaftStart.x) * ux + (baseCenter.y - shaftStart.y) * uy > 0f) {
            drawLine(arrowColor, shaftStart, baseCenter, strokeWidth = cell * 0.16f, cap = StrokeCap.Round)
        }
        val head = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(baseCenter.x - uy * headHalf, baseCenter.y + ux * headHalf)
            lineTo(baseCenter.x + uy * headHalf, baseCenter.y - ux * headHalf)
            close()
        }
        drawPath(head, arrowColor)
    }
    if (!mark.tick) return
    // Coche verte sur la cible ; elle pivote avec les pièces pour rester à l'endroit.
    val c = center(mark.to)
    withTransform({ if (flipped) rotate(180f, pivot = c) }) {
        val o = c - Offset(cell / 2f, cell / 2f)
        val tick = Path().apply {
            moveTo(o.x + cell * 0.2f, o.y + cell * 0.52f)
            lineTo(o.x + cell * 0.42f, o.y + cell * 0.74f)
            lineTo(o.x + cell * 0.82f, o.y + cell * 0.26f)
        }
        drawPath(tick, Color.White, style = Stroke(cell * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(tick, MoveGreen, style = Stroke(cell * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun Board(
    position: Position,
    selected: Int,
    targets: Set<Int>,
    checkSquare: Int,
    flipped: Boolean,
    onTap: (Int) -> Unit,
    aiMove: Move? = null,
    slideProgress: () -> Float = { 1f },
    solvedMark: SolvedMark? = null,
    wrongSquare: Int = -1,
) {
    val measurer = rememberTextMeasurer()
    val currentOnTap by rememberUpdatedState(onTap)
    val labelStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val cell = size.width / 8f
                    val c = (o.x / cell).toInt().coerceIn(0, 7)
                    val r = (o.y / cell).toInt().coerceIn(0, 7)
                    currentOnTap(r * 8 + c)
                }
            },
    ) {
        val cell = size.width / 8f
        val selectedPiece = if (selected >= 0) position.board[selected] else null

        for (sq in 0 until 64) {
            val r = sq / 8
            val c = sq % 8
            val light = (r + c) % 2 == 0
            val topLeft = Offset(c * cell, r * cell)
            drawRect(if (light) LightSquare else DarkSquare, topLeft, Size(cell, cell))
            if (sq == checkSquare) drawRect(CheckRed, topLeft, Size(cell, cell))
            if (sq == selected) {
                drawRect(
                    SelectGold,
                    topLeft + Offset(cell * 0.04f, cell * 0.04f),
                    Size(cell * 0.92f, cell * 0.92f),
                    style = Stroke(cell * 0.08f),
                )
            }
        }

        // Tour des Noirs : chaque pièce pivote de 180° sur sa case pour être lue à l'endroit.
        fun drawPieceAt(piece: Piece, origin: Offset) {
            withTransform({
                if (flipped) rotate(180f, pivot = origin + Offset(cell / 2f, cell / 2f))
            }) {
                drawPiece(piece, origin, cell)
            }
        }

        // La pièce que l'IA vient de jouer glisse en ligne droite de sa case de départ à sa case
        // d'arrivée ; elle est dessinée en dernier pour passer au-dessus des autres pièces.
        for (sq in 0 until 64) {
            if (aiMove != null && sq == aiMove.to) continue
            val piece = position.board[sq] ?: continue
            drawPieceAt(piece, Offset((sq % 8) * cell, (sq / 8) * cell))
        }
        if (aiMove != null) {
            val moving = position.board[aiMove.to]
            if (moving != null) {
                val start = Offset((aiMove.from % 8) * cell, (aiMove.from / 8) * cell)
                val end = Offset((aiMove.to % 8) * cell, (aiMove.to / 8) * cell)
                val t = slideProgress().coerceIn(0f, 1f)
                drawPieceAt(moving, start + (end - start) * t)
            }
            // Trait rouge entre l'ancienne et la nouvelle case, pour repérer le coup de l'IA.
            drawLine(
                color = CheckRed,
                start = Offset((aiMove.from % 8 + 0.5f) * cell, (aiMove.from / 8 + 0.5f) * cell),
                end = Offset((aiMove.to % 8 + 0.5f) * cell, (aiMove.to / 8 + 0.5f) * cell),
                strokeWidth = cell * 0.12f,
                cap = StrokeCap.Round,
            )
        }

        if (solvedMark != null) drawSolvedMark(solvedMark, cell, flipped)
        if (wrongSquare >= 0) {
            val o = Offset((wrongSquare % 8) * cell, (wrongSquare / 8) * cell)
            val a = cell * 0.22f
            val b = cell * 0.78f
            val w = cell * 0.16f
            drawLine(Color.White, o + Offset(a, a), o + Offset(b, b), strokeWidth = w * 1.6f, cap = StrokeCap.Round)
            drawLine(Color.White, o + Offset(b, a), o + Offset(a, b), strokeWidth = w * 1.6f, cap = StrokeCap.Round)
            drawLine(CheckRed, o + Offset(a, a), o + Offset(b, b), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(CheckRed, o + Offset(b, a), o + Offset(a, b), strokeWidth = w, cap = StrokeCap.Round)
        }

        for (sq in targets) {
            val center = Offset((sq % 8 + 0.5f) * cell, (sq / 8 + 0.5f) * cell)
            val isCapture = position.board[sq] != null ||
                (selectedPiece?.kind == Kind.PAWN && sq == position.enPassant)
            if (isCapture) {
                drawCircle(MoveGreen, radius = cell * 0.44f, center = center, style = Stroke(cell * 0.09f))
            } else {
                drawCircle(MoveGreen, radius = cell * 0.17f, center = center)
            }
        }

        for (sq in 0 until 64) {
            val r = sq / 8
            val c = sq % 8
            val light = (r + c) % 2 == 0
            val color = if (light) DarkSquare else LightSquare
            if (c == 0) {
                val layout = measurer.measure((8 - r).toString(), labelStyle.copy(color = color))
                val topLeft = Offset(c * cell + cell * 0.05f, r * cell + cell * 0.02f)
                withTransform({
                    if (flipped) {
                        rotate(
                            180f,
                            pivot = topLeft + Offset(layout.size.width / 2f, layout.size.height / 2f),
                        )
                    }
                }) {
                    drawText(layout, topLeft = topLeft)
                }
            }
            if (r == 7) {
                val layout = measurer.measure(('a' + c).toString(), labelStyle.copy(color = color))
                val topLeft = Offset(
                    (c + 1) * cell - layout.size.width - cell * 0.05f,
                    (r + 1) * cell - layout.size.height - cell * 0.02f,
                )
                withTransform({
                    if (flipped) {
                        rotate(
                            180f,
                            pivot = topLeft + Offset(layout.size.width / 2f, layout.size.height / 2f),
                        )
                    }
                }) {
                    drawText(layout, topLeft = topLeft)
                }
            }
        }
    }
}

@Composable
fun EndDialog(
    title: String,
    message: String,
    onRestart: () -> Unit,
    onQuit: () -> Unit,
    mirrored: Boolean = true,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (mirrored) {
                // Copie retournée, lisible par le joueur assis en face (les Noirs).
                Column(
                    modifier = Modifier.rotate(180f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(title, color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text(message, color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(title, color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text(message, color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton(stringResource(R.string.replay), SelectGold, InkDark, onRestart, Modifier.weight(1f))
                DialogButton(stringResource(R.string.quit), QuitBg, TextCream, onQuit, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun PromotionDialog(side: Side, onChoose: (Kind) -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.promotion), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.choose_piece), color = TextCream, fontSize = 15.sp)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Kind.QUEEN, Kind.ROOK, Kind.BISHOP, Kind.KNIGHT).forEach { kind ->
                    Canvas(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DarkSquare)
                            .clickable { onChoose(kind) },
                    ) {
                        drawPiece(Piece(kind, side), Offset.Zero, size.width)
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionsDialog(onRules: () -> Unit, onDonate: () -> Unit, onClose: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.menu_options), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            DialogButton(stringResource(R.string.options_rules), QuitBg, TextCream, onRules, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(
                stringResource(R.string.options_sources),
                QuitBg,
                TextCream,
                { uriHandler.openUri(SOURCES_URL) },
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.options_donate), QuitBg, TextCream, onDonate, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.back), InkDark, TextCream, onClose, Modifier.fillMaxWidth())
        }
    }
}

/** Page de texte défilable (règles du jeu). */
@Composable
private fun InfoDialog(title: String, body: String, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(body, color = TextCream, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
            DialogButton(stringResource(R.string.back), InkDark, TextCream, onBack, Modifier.fillMaxWidth())
        }
    }
}

/** Bandeau du mode Ouvertures : ouverture en cours, avancement et dernier coup joué. */
@Composable
private fun OpeningPanel(opening: Opening?, step: Int, test: OpeningTestState? = null, errors: Int = 0) {
    val total = opening?.moves?.size ?: 0
    val last = opening?.moves?.getOrNull(step - 1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BarBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (opening != null) {
            Text(
                stringResource(opening.nameRes),
                color = SelectGold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
        var progress = stringResource(R.string.openings_progress, step, total)
        if (last != null) {
            progress += " · " + stringResource(R.string.openings_last, last.substring(0, 2), last.substring(2, 4))
        }
        Text(progress, color = TextCream, fontSize = 13.sp)
        if (test != null) {
            val (message, color) = when (test) {
                OpeningTestState.PLAYING -> stringResource(R.string.openings_test_play) to TextCream.copy(alpha = 0.7f)
                OpeningTestState.WRONG -> stringResource(R.string.openings_test_wrong) to CheckRed
                OpeningTestState.REPLYING -> stringResource(R.string.exercises_good_move) to MoveGreen
                OpeningTestState.DONE -> stringResource(R.string.openings_test_done, errors) to SelectGold
            }
            Text(message, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        } else if (step < total) {
            Text(
                stringResource(R.string.openings_hint),
                color = TextCream.copy(alpha = 0.7f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Ouvertures d'une famille, par pages de [OPENINGS_PER_PAGE] ; la suggérée est en doré. */
@Composable
private fun OpeningPickerDialog(
    family: OpeningFamily,
    openings: List<Opening>,
    suggested: Int,
    onPick: (Opening) -> Unit,
    onBack: () -> Unit,
) {
    // Le sélecteur s'ouvre sur la page de l'ouverture suggérée (celle qui suit la dernière terminée).
    var page by remember { mutableIntStateOf(suggested / OPENINGS_PER_PAGE) }
    val pages = (openings.size + OPENINGS_PER_PAGE - 1) / OPENINGS_PER_PAGE
    val items = openings.drop(page * OPENINGS_PER_PAGE).take(OPENINGS_PER_PAGE)
    Dialog(onDismissRequest = onBack) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(family.labelRes), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { opening ->
                    val isSuggested = openings.indexOf(opening) == suggested
                    DialogButton(
                        stringResource(opening.nameRes),
                        if (isSuggested) SelectGold else InkDark,
                        if (isSuggested) InkDark else TextCream,
                        { onPick(opening) },
                        Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogButton(
                    stringResource(R.string.page_previous),
                    if (page > 0) SelectGold else InkDark,
                    if (page > 0) InkDark else TextCream.copy(alpha = 0.4f),
                    { if (page > 0) page-- },
                    Modifier.weight(1f),
                )
                Text(stringResource(R.string.page_indicator, page + 1, pages), color = TextCream, fontSize = 13.sp)
                DialogButton(
                    stringResource(R.string.page_next),
                    if (page < pages - 1) SelectGold else InkDark,
                    if (page < pages - 1) InkDark else TextCream.copy(alpha = 0.4f),
                    { if (page < pages - 1) page++ },
                    Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.back), QuitBg, TextCream, onBack, Modifier.fillMaxWidth())
        }
    }
}

/** Bandeau du mode Exercices : thème, numéro de l'exercice, camp à jouer et message d'état. */
@Composable
private fun ExercisePanel(exercise: Exercise, index: Int, total: Int, state: ExerciseState) {
    val side = stringResource(if (exercise.playerSide == Side.WHITE) R.string.exercises_white_to_play else R.string.exercises_black_to_play)
    val (message, color) = when (state) {
        ExerciseState.PLAYING -> stringResource(exercise.theme.goalRes) to TextCream.copy(alpha = 0.7f)
        ExerciseState.WRONG -> stringResource(R.string.exercises_wrong) to CheckRed
        ExerciseState.REPLYING -> stringResource(R.string.exercises_good_move) to MoveGreen
        ExerciseState.SOLVED -> stringResource(R.string.exercises_solved) to SelectGold
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BarBg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(exercise.theme.labelRes),
            color = SelectGold,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.exercises_progress, index + 1, total) + " · " + side,
            color = TextCream,
            fontSize = 13.sp,
        )
        Text(message, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

/** Choix du thème des exercices (chaque thème en affiche le nombre). */
/** Fenêtre affichée 1 s après la résolution d'un exercice (sauf le dernier d'un thème). */
@Composable
private fun ExerciseSolvedDialog(onNext: () -> Unit, onThemes: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.exercises_solved),
                color = TextCream,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            DialogButton(stringResource(R.string.exercises_next), SelectGold, InkDark, onNext, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            DialogButton(stringResource(R.string.exercises_other_theme), QuitBg, TextCream, onThemes, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun OpeningFamilyDialog(onPick: (OpeningFamily) -> Unit, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.openings_choose_family_title), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OpeningFamily.entries.forEach { family ->
                    DialogButton(
                        stringResource(R.string.exercises_theme_entry, stringResource(family.labelRes), openingsOf(family).size),
                        InkDark,
                        TextCream,
                        { onPick(family) },
                        Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            DialogButton(stringResource(R.string.back), QuitBg, TextCream, onBack, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ExerciseThemeDialog(onPick: (ExerciseTheme) -> Unit, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.exercises_choose_title), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableThemes().forEach { theme ->
                    DialogButton(
                        stringResource(R.string.exercises_theme_entry, stringResource(theme.labelRes), exercisesOf(theme).size),
                        InkDark,
                        TextCream,
                        { onPick(theme) },
                        Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            DialogButton(stringResource(R.string.back), QuitBg, TextCream, onBack, Modifier.fillMaxWidth())
        }
    }
}

/** Abandon : contre l'IA une simple confirmation, à deux joueurs on choisit qui abandonne. */
@Composable
private fun ResignDialog(singlePlayer: Boolean, humanSide: Side, onResign: (Side) -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.resign_title), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            if (singlePlayer) {
                Text(stringResource(R.string.resign_confirm_ai), color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                DialogButton(stringResource(R.string.menu_resign), SelectGold, InkDark, { onResign(humanSide) }, Modifier.fillMaxWidth())
            } else {
                Text(stringResource(R.string.resign_which), color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                DialogButton(stringResource(R.string.resign_white), SelectGold, InkDark, { onResign(Side.WHITE) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                DialogButton(stringResource(R.string.resign_black), SelectGold, InkDark, { onResign(Side.BLACK) }, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(8.dp))
            DialogButton(stringResource(R.string.cancel), InkDark, TextCream, onCancel, Modifier.fillMaxWidth())
        }
    }
}

/** Test d'ouverture : choix du camp que le joueur rejoue. */
@Composable
private fun TestSideDialog(onPick: (Side) -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.openings_test), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            SectionLabel(stringResource(R.string.you_play))
            ChoiceRow(listOf(stringResource(R.string.play_white), stringResource(R.string.play_black)), -1) {
                onPick(if (it == 0) Side.WHITE else Side.BLACK)
            }
            Spacer(Modifier.height(12.dp))
            DialogButton(stringResource(R.string.cancel), InkDark, TextCream, onCancel, Modifier.fillMaxWidth())
        }
    }
}

/** Fin d'une ouverture : continuer la partie contre Stockfish depuis la position atteinte. */
@Composable
private fun ContinueAiDialog(
    initialSide: Side,
    initialLevel: AiLevel,
    onStart: (Side, AiLevel) -> Unit,
    onCancel: () -> Unit,
) {
    var side by remember { mutableStateOf(initialSide) }
    var level by remember { mutableStateOf(initialLevel) }
    val levels = AiLevel.entries
    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.continue_ai_title), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            SectionLabel(stringResource(R.string.level))
            ChoiceRow(levels.take(2).map { stringResource(it.labelRes) }, levels.indexOf(level)) { level = levels[it] }
            Spacer(Modifier.height(8.dp))
            ChoiceRow(levels.drop(2).map { stringResource(it.labelRes) }, levels.indexOf(level) - 2) { level = levels[it + 2] }
            Spacer(Modifier.height(14.dp))
            SectionLabel(stringResource(R.string.you_play))
            ChoiceRow(listOf(stringResource(R.string.play_white), stringResource(R.string.play_black)), if (side == Side.WHITE) 0 else 1) {
                side = if (it == 0) Side.WHITE else Side.BLACK
            }
            Spacer(Modifier.height(20.dp))
            DialogButton(stringResource(R.string.start), SelectGold, InkDark, { onStart(side, level) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.cancel), InkDark, TextCream, onCancel, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DonateDialog(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Dialog(onDismissRequest = onBack) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.options_donate), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.donate_text), color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            DialogButton(
                stringResource(R.string.donate_open),
                SelectGold,
                InkDark,
                { uriHandler.openUri(DONATE_URL) },
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.back), InkDark, TextCream, onBack, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun DialogButton(
    label: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
