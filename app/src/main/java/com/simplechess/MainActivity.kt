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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BgDark = Color(0xFF1F1B18)
private val BarBg = Color(0xFF3A322C)
private val LightSquare = Color(0xFFEBD9B4)
private val DarkSquare = Color(0xFF9C6B45)
private val MoveGreen = Color(0xFF4CAF50)
private val CheckRed = Color(0xFFE53935)
private val SelectGold = Color(0xFFF2C94C)
private val TextCream = Color(0xFFF5EBD7)
private val InkDark = Color(0xFF2B2420)
private val QuitBg = Color(0xFF4A4038)

private const val DONATE_URL = "https://ko-fi.com/cdelab"
private const val SOURCES_URL = "https://github.com/cdelabrouhe/SimpleChess"

/** Écrans du menu Options. */
private enum class OptionsPage { MENU, RULES, DONATE }

/** Durée d'affichage du trait rouge qui montre le dernier coup de l'IA. */
private const val AI_TRAIL_MS = 1000L

/** Durée du glissement linéaire de la pièce jouée par l'IA (comprise dans AI_TRAIL_MS). */
private const val AI_SLIDE_MS = 350

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { ChessApp(onQuit = { finish() }) }
    }
}

/**
 * Réglages de la partie : 2 joueurs sur le même écran, un joueur contre Stockfish, ou le mode
 * Professeur (le joueur ne touche pas aux pièces : le bouton « Coup suivant » joue l'ouverture).
 */
enum class GameMode { TWO_PLAYERS, VS_AI, TEACHER }

data class GameSettings(
    val mode: GameMode = GameMode.TWO_PLAYERS,
    val humanSide: Side = Side.WHITE,
    val level: AiLevel = AiLevel.MEDIUM,
) {
    val vsAi: Boolean get() = mode == GameMode.VS_AI
    val aiSide: Side get() = humanSide.other
}

@Composable
fun ChessApp(onQuit: () -> Unit) {
    var settings by remember { mutableStateOf(GameSettings()) }
    var position by remember { mutableStateOf(Position.initial()) }
    var selected by remember { mutableIntStateOf(-1) }
    var pendingPromotion by remember { mutableStateOf<List<Move>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var optionsPage by remember { mutableStateOf<OptionsPage?>(null) }
    // Au lancement, on propose d'emblée de choisir le mode (2 joueurs ou contre l'IA).
    var firstLaunch by remember { mutableStateOf(true) }
    var newGameOpen by remember { mutableStateOf(true) }
    var aiError by remember { mutableStateOf<String?>(null) }
    // Mode Professeur : ouverture jouée, nombre de coups déjà joués, et réglages en attente du choix.
    var teacherOpening by remember { mutableStateOf<Opening?>(null) }
    var teacherStep by remember { mutableIntStateOf(0) }
    var pendingTeacher by remember { mutableStateOf<GameSettings?>(null) }
    // Dernier coup de l'IA : sert au trait rouge (1 s) et au glissement de la pièce.
    var aiMoveHint by remember { mutableStateOf<Move?>(null) }
    val slide = remember { Animatable(1f) }

    val status = remember(position) { position.status() }
    val gameOver = status == Status.CHECKMATE ||
        status == Status.STALEMATE ||
        status == Status.INSUFFICIENT_MATERIAL
    val legal = remember(position, selected) {
        if (selected >= 0) position.legalMovesFrom(selected) else emptyList()
    }
    val inCheck = status == Status.CHECK || status == Status.CHECKMATE
    val checkSquare = if (inCheck) position.kingSquare(position.turn) else -1

    val aiGame = settings.vsAi
    val teacher = settings.mode == GameMode.TEACHER
    val aiTurn = aiGame && !gameOver && position.turn == settings.aiSide

    fun restart() {
        position = Position.initial()
        selected = -1
        pendingPromotion = null
        aiMoveHint = null
        teacherStep = 0
    }

    // Mode Professeur : le bouton « Coup suivant » joue le coup suivant de l'ouverture choisie.
    fun advanceTeacher() {
        val opening = teacherOpening ?: return
        if (teacherStep >= opening.moves.size) return
        val move = position.findMove(opening.moves[teacherStep]) ?: return
        position = position.applyMove(move)
        selected = -1
        aiMoveHint = move
        teacherStep += 1
    }

    fun onSquareTapped(sq: Int) {
        // Mode Professeur : le joueur n'a pas la main sur les pièces.
        if (teacher) return
        val current = position
        if (aiTurn || pendingPromotion != null) return
        val currentStatus = current.status()
        if (currentStatus == Status.CHECKMATE ||
            currentStatus == Status.STALEMATE ||
            currentStatus == Status.INSUFFICIENT_MATERIAL
        ) return

        val from = selected
        val moves = if (from >= 0) current.legalMovesFrom(from).filter { it.to == sq } else emptyList()
        if (moves.size > 1) {
            pendingPromotion = moves
        } else if (moves.size == 1) {
            position = current.applyMove(moves.first())
            selected = -1
            aiMoveHint = null
        } else {
            val p = current.board[sq]
            selected = if (p != null && p.side == current.turn && sq != from) sq else -1
        }
    }

    // Tour de l'IA : Stockfish calcule hors du thread principal. Le calcul n'est jamais annulé en
    // plein milieu (NonCancellable) pour ne pas laisser de réponse périmée dans le moteur ; si la
    // partie a changé entre-temps, le résultat est simplement ignoré.
    LaunchedEffect(position, settings) {
        if (!aiTurn) return@LaunchedEffect
        val snapshot = position
        val level = settings.level
        try {
            val move = withContext(NonCancellable + Dispatchers.Default) {
                StockfishPlayer.bestMove(snapshot, level)
            }
            if (position !== snapshot) return@LaunchedEffect
            if (move == null) error("AI move not found")
            position = snapshot.applyMove(move)
            selected = -1
            aiMoveHint = move
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            aiError = e.message ?: e.javaClass.simpleName
            settings = settings.copy(mode = GameMode.TWO_PLAYERS)
        }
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
    val topSide = if (aiGame) settings.aiSide else Side.BLACK
    val bottomSide = if (aiGame) settings.humanSide else Side.WHITE
    val boardRotated = aiGame && settings.humanSide == Side.BLACK
    val singleViewer = aiGame || teacher
    // Fin de l'ouverture : plus de joueur « actif », c'est le bouton Menu qui est mis en avant.
    val teacherDone = teacher && teacherOpening != null && teacherStep >= teacherOpening!!.moves.size
    val piecesFlipped = if (aiGame) boardRotated else if (teacher) false else position.turn == Side.BLACK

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
                plain = teacher,
                dimmed = teacherDone,
            )
            Spacer(Modifier.height(6.dp))
            CapturedStrip(
                capturedBy = topSide,
                position = position,
                modifier = if (singleViewer) Modifier else Modifier.rotate(180f),
            )
            Spacer(Modifier.height(6.dp))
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
                )
            }
            Spacer(Modifier.height(6.dp))
            CapturedStrip(capturedBy = bottomSide, position = position)
            Spacer(Modifier.height(6.dp))
            PlayerBar(bottomSide, position.turn, status, plain = teacher, dimmed = teacherDone)
        }
        Spacer(Modifier.height(8.dp))
        if (teacher) {
            TeacherPanel(opening = teacherOpening, step = teacherStep)
            Spacer(Modifier.height(8.dp))
            if (teacherStep < (teacherOpening?.moves?.size ?: 0)) {
                ActionButton(
                    label = stringResource(R.string.teacher_next_move),
                    onClick = { advanceTeacher() },
                )
            } else {
                // Ouverture terminée : le bouton laisse place à un message bien visible.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.teacher_done),
                        color = SelectGold,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        MenuButton(onClick = { menuOpen = true }, highlighted = teacherDone)
    }

    if (menuOpen) {
        MenuDialog(
            onRestart = {
                restart()
                menuOpen = false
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
            onStart = { chosen ->
                if (chosen.mode == GameMode.TEACHER) {
                    // Le mode Professeur demande d'abord de choisir une ouverture.
                    pendingTeacher = chosen
                    newGameOpen = false
                } else {
                    settings = chosen
                    teacherOpening = null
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

    pendingTeacher?.let { chosen ->
        OpeningPickerDialog(
            onPick = { opening ->
                settings = chosen
                teacherOpening = opening
                restart()
                firstLaunch = false
                pendingTeacher = null
            },
            onBack = {
                pendingTeacher = null
                newGameOpen = true
            },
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
                position = position.applyMove(move)
                selected = -1
                pendingPromotion = null
                aiMoveHint = null
            },
            onCancel = { pendingPromotion = null },
        )
    }

    if (gameOver) {
        val (title, message) = when (status) {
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
    onStart: (GameSettings) -> Unit,
    onCancel: () -> Unit,
    onOptions: () -> Unit,
    onQuit: () -> Unit,
    cancellable: Boolean = true,
) {
    var mode by remember { mutableStateOf(initial.mode) }
    var humanSide by remember { mutableStateOf(initial.humanSide) }
    var level by remember { mutableStateOf(initial.level) }
    val levels = AiLevel.entries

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
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.new_game), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            SectionLabel(stringResource(R.string.mode))
            ChoiceRow(
                listOf(stringResource(R.string.mode_two_players), stringResource(R.string.mode_vs_ai)),
                if (mode == GameMode.TEACHER) -1 else mode.ordinal,
            ) { mode = GameMode.entries[it] }
            Spacer(Modifier.height(8.dp))
            ChoiceRow(listOf(stringResource(R.string.mode_teacher)), if (mode == GameMode.TEACHER) 0 else -1) {
                mode = GameMode.TEACHER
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
            Spacer(Modifier.height(20.dp))
            DialogButton(
                stringResource(if (mode == GameMode.TEACHER) R.string.teacher_start else R.string.start),
                SelectGold,
                InkDark,
                { onStart(GameSettings(mode, humanSide, level)) },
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
private fun SectionLabel(text: String) {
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
private fun ChoiceRow(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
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
    onRestart: () -> Unit,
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
            DialogButton(stringResource(R.string.menu_restart), SelectGold, InkDark, onRestart, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton(stringResource(R.string.menu_new_game), QuitBg, TextCream, onNewGame, Modifier.fillMaxWidth())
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
    plain: Boolean = false,
    dimmed: Boolean = false,
) {
    val sideName = stringResource(if (side == Side.WHITE) R.string.white else R.string.black)
    val name = if (isAi) stringResource(R.string.name_ai, sideName) else sideName
    val active = side == turn && !dimmed
    val text = when {
        plain -> name
        active && status == Status.CHECKMATE -> stringResource(R.string.bar_checkmate, name)
        active && status == Status.CHECK -> stringResource(R.string.bar_check, name)
        active && (status == Status.STALEMATE || status == Status.INSUFFICIENT_MATERIAL) ->
            stringResource(R.string.bar_draw, name)
        active && isAi -> stringResource(R.string.bar_thinking, name)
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

/** Bandeau du mode Professeur : ouverture en cours, avancement et dernier coup joué. */
@Composable
private fun TeacherPanel(opening: Opening?, step: Int) {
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
        var progress = stringResource(R.string.teacher_progress, step, total)
        if (last != null) {
            progress += " · " + stringResource(R.string.teacher_last, last.substring(0, 2), last.substring(2, 4))
        }
        Text(progress, color = TextCream, fontSize = 13.sp)
        if (step < total) {
            Text(
                stringResource(R.string.teacher_hint),
                color = TextCream.copy(alpha = 0.7f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Liste des ouvertures du mode Professeur, par pages de [OPENINGS_PER_PAGE]. */
@Composable
private fun OpeningPickerDialog(onPick: (Opening) -> Unit, onBack: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    val pages = (OPENINGS.size + OPENINGS_PER_PAGE - 1) / OPENINGS_PER_PAGE
    val items = OPENINGS.drop(page * OPENINGS_PER_PAGE).take(OPENINGS_PER_PAGE)
    Dialog(onDismissRequest = onBack) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.teacher_choose_title), color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { opening ->
                    DialogButton(stringResource(opening.nameRes), InkDark, TextCream, { onPick(opening) }, Modifier.fillMaxWidth())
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
private fun DialogButton(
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
