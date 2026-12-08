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

package com.echecs.deuxjoueurs

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { ChessApp(onQuit = { finish() }) }
    }
}

/** Réglages de la partie : 2 joueurs sur le même écran, ou un joueur contre Stockfish. */
data class GameSettings(
    val vsAi: Boolean = false,
    val humanSide: Side = Side.WHITE,
    val level: AiLevel = AiLevel.MEDIUM,
) {
    val aiSide: Side get() = humanSide.other
}

@Composable
fun ChessApp(onQuit: () -> Unit) {
    var settings by remember { mutableStateOf(GameSettings()) }
    var position by remember { mutableStateOf(Position.initial()) }
    var selected by remember { mutableIntStateOf(-1) }
    var pendingPromotion by remember { mutableStateOf<List<Move>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    // Au lancement, on propose d'emblée de choisir le mode (2 joueurs ou contre l'IA).
    var firstLaunch by remember { mutableStateOf(true) }
    var newGameOpen by remember { mutableStateOf(true) }
    var aiError by remember { mutableStateOf<String?>(null) }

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
    val aiTurn = aiGame && !gameOver && position.turn == settings.aiSide

    fun restart() {
        position = Position.initial()
        selected = -1
        pendingPromotion = null
    }

    fun onSquareTapped(sq: Int) {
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
            if (move == null) error("coup de l'IA introuvable")
            position = snapshot.applyMove(move)
            selected = -1
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            aiError = e.message ?: e.javaClass.simpleName
            settings = settings.copy(vsAi = false)
        }
    }

    // Deux joueurs : le joueur noir lit la barre du haut à l'envers. Contre l'IA : un seul joueur
    // face à l'écran ; s'il joue les Noirs, le plateau est tourné pour qu'il soit en bas.
    val topSide = if (aiGame) settings.aiSide else Side.BLACK
    val bottomSide = if (aiGame) settings.humanSide else Side.WHITE
    val boardRotated = aiGame && settings.humanSide == Side.BLACK
    val piecesFlipped = if (aiGame) boardRotated else position.turn == Side.BLACK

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
                modifier = if (aiGame) Modifier else Modifier.rotate(180f),
                isAi = aiGame,
            )
            Spacer(Modifier.height(8.dp))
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
                )
            }
            Spacer(Modifier.height(8.dp))
            PlayerBar(bottomSide, position.turn, status)
        }
        Spacer(Modifier.height(8.dp))
        MenuButton(onClick = { menuOpen = true })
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
            onQuit = onQuit,
            onClose = { menuOpen = false },
        )
    }

    if (newGameOpen) {
        NewGameDialog(
            initial = settings,
            onStart = { chosen ->
                settings = chosen
                restart()
                firstLaunch = false
                newGameOpen = false
            },
            onCancel = { newGameOpen = false },
            cancellable = !firstLaunch,
        )
    }

    aiError?.let { message ->
        MessageDialog(
            title = "IA indisponible",
            message = "Stockfish n'a pas pu jouer ($message). La partie continue à deux joueurs.",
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
            },
            onCancel = { pendingPromotion = null },
        )
    }

    if (gameOver) {
        val (title, message) = when (status) {
            Status.CHECKMATE -> {
                val loser = position.turn
                "Échec et mat" to when {
                    aiGame && loser == settings.humanSide -> "L'IA gagne la partie"
                    aiGame -> "Vous gagnez la partie !"
                    loser == Side.WHITE -> "Les Noirs gagnent la partie"
                    else -> "Les Blancs gagnent la partie"
                }
            }
            Status.STALEMATE -> "Pat" to "Partie nulle : aucun coup possible."
            else -> "Partie nulle" to "Il ne reste pas assez de pièces pour mater."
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
    cancellable: Boolean = true,
) {
    var vsAi by remember { mutableStateOf(initial.vsAi) }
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
            Text("Nouvelle partie", color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            SectionLabel("Mode")
            ChoiceRow(listOf("2 joueurs", "Contre l'IA"), if (vsAi) 1 else 0) { vsAi = it == 1 }
            if (vsAi) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("Niveau")
                ChoiceRow(levels.take(2).map { it.label }, levels.indexOf(level)) { level = levels[it] }
                Spacer(Modifier.height(8.dp))
                ChoiceRow(levels.drop(2).map { it.label }, levels.indexOf(level) - 2) { level = levels[it + 2] }
                Spacer(Modifier.height(14.dp))
                SectionLabel("Vous jouez")
                ChoiceRow(listOf("Les Blancs", "Les Noirs"), if (humanSide == Side.WHITE) 0 else 1) {
                    humanSide = if (it == 0) Side.WHITE else Side.BLACK
                }
            }
            Spacer(Modifier.height(20.dp))
            DialogButton(
                "Commencer",
                SelectGold,
                InkDark,
                { onStart(GameSettings(vsAi, humanSide, level)) },
                Modifier.fillMaxWidth(),
            )
            if (cancellable) {
                Spacer(Modifier.height(10.dp))
                DialogButton("Annuler", InkDark, TextCream, onCancel, Modifier.fillMaxWidth())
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
            DialogButton("OK", SelectGold, InkDark, onOk, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun MenuButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(BarBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("Menu", color = TextCream, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun MenuDialog(onRestart: () -> Unit, onNewGame: () -> Unit, onQuit: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Menu", color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(16.dp))
            DialogButton("Redémarrer la partie", SelectGold, InkDark, onRestart, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton("Nouvelle partie…", QuitBg, TextCream, onNewGame, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton("Quitter le jeu", QuitBg, TextCream, onQuit, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DialogButton("Reprendre", InkDark, TextCream, onClose, Modifier.fillMaxWidth())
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
) {
    val name = (if (side == Side.WHITE) "Blancs" else "Noirs") + if (isAi) " · IA" else ""
    val active = side == turn
    val text = when {
        active && status == Status.CHECKMATE -> "$name · échec et mat"
        active && status == Status.CHECK -> "$name · échec au roi"
        active && (status == Status.STALEMATE || status == Status.INSUFFICIENT_MATERIAL) -> "$name · partie nulle"
        active && isAi -> "$name · réfléchit…"
        active -> "$name · à vous de jouer"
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

@Composable
fun Board(
    position: Position,
    selected: Int,
    targets: Set<Int>,
    checkSquare: Int,
    flipped: Boolean,
    onTap: (Int) -> Unit,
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

        for (sq in 0 until 64) {
            val piece = position.board[sq] ?: continue
            val origin = Offset((sq % 8) * cell, (sq / 8) * cell)
            // Tour des Noirs : chaque pièce pivote de 180° sur sa case pour être lue à l'endroit.
            withTransform({
                if (flipped) rotate(180f, pivot = origin + Offset(cell / 2f, cell / 2f))
            }) {
                drawPiece(piece, origin, cell)
            }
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
                DialogButton("Rejouer", SelectGold, InkDark, onRestart, Modifier.weight(1f))
                DialogButton("Quitter", QuitBg, TextCream, onQuit, Modifier.weight(1f))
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
            Text("Promotion", color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Text("Choisissez une pièce", color = TextCream, fontSize = 15.sp)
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
        Text(label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
