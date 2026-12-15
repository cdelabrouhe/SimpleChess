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

import androidx.annotation.StringRes
import fr.axl_lvy.stockfish_multiplatform.getStockfish

/**
 * Niveaux de l'IA. [elo] limite la force de Stockfish (options UCI_LimitStrength / UCI_Elo,
 * valeurs acceptées par Stockfish : 1320 à 3190). `null` = force maximale.
 * [moveTimeMs] borne le temps de réflexion par coup.
 */
enum class AiLevel(@StringRes val labelRes: Int, val elo: Int?, val moveTimeMs: Long) {
    EASY(R.string.level_easy, 1350, 300L),
    MEDIUM(R.string.level_medium, 1800, 600L),
    HARD(R.string.level_hard, 2400, 1000L),
    MASTER(R.string.level_master, null, 1500L),
}

private fun fenLetter(p: Piece): Char {
    val c = when (p.kind) {
        Kind.KING -> 'k'
        Kind.QUEEN -> 'q'
        Kind.ROOK -> 'r'
        Kind.BISHOP -> 'b'
        Kind.KNIGHT -> 'n'
        Kind.PAWN -> 'p'
    }
    return if (p.side == Side.WHITE) c.uppercaseChar() else c
}

/** Nom algébrique d'une case : 0 -> "a8", 63 -> "h1". */
fun squareName(sq: Int): String = "${'a' + sq % 8}${8 - sq / 8}"

private fun squareIndex(file: Char, rank: Char): Int {
    val c = file - 'a'
    val r = 8 - (rank - '0')
    return if (c in 0..7 && r in 0..7) r * 8 + c else -1
}

/**
 * Position au format FEN. Le compteur de demi-coups et le numéro de coup ne sont pas suivis par
 * [Position] : ils valent "0 1" (voir [GameHistory] pour les répétitions et la règle des 50 coups).
 */
fun Position.toFen(): String {
    val sb = StringBuilder()
    for (r in 0 until 8) {
        var empty = 0
        for (c in 0 until 8) {
            val p = board[r * 8 + c]
            if (p == null) {
                empty++
            } else {
                if (empty > 0) {
                    sb.append(empty)
                    empty = 0
                }
                sb.append(fenLetter(p))
            }
        }
        if (empty > 0) sb.append(empty)
        if (r < 7) sb.append('/')
    }
    sb.append(if (turn == Side.WHITE) " w " else " b ")

    val rights = StringBuilder()
    if ((castling and 1) != 0) rights.append('K')
    if ((castling and 2) != 0) rights.append('Q')
    if ((castling and 4) != 0) rights.append('k')
    if ((castling and 8) != 0) rights.append('q')
    sb.append(if (rights.isEmpty()) "-" else rights.toString())

    sb.append(' ')
    sb.append(if (enPassant in 0..63) squareName(enPassant) else "-")
    sb.append(" 0 1")
    return sb.toString()
}

/**
 * Retrouve, parmi les coups légaux, celui qui correspond à une notation UCI ("e2e4", "e7e8q").
 * Le roque s'écrit comme un déplacement du roi de deux cases ("e1g1"), comme dans [Position].
 * Renvoie `null` si la notation est invalide ou si le coup n'est pas légal.
 */
fun Position.findMove(uci: String): Move? {
    if (uci.length < 4) return null
    val from = squareIndex(uci[0], uci[1])
    val to = squareIndex(uci[2], uci[3])
    if (from < 0 || to < 0) return null
    val promotion = if (uci.length >= 5) {
        when (uci[4].lowercaseChar()) {
            'q' -> Kind.QUEEN
            'r' -> Kind.ROOK
            'b' -> Kind.BISHOP
            'n' -> Kind.KNIGHT
            else -> return null
        }
    } else {
        null
    }
    return legalMovesFrom(from).firstOrNull { it.to == to && it.promotion == promotion }
}

/** Coup en notation UCI ("e2e4", "e7e8q"), l'inverse de [findMove]. */
fun Move.toUci(): String = squareName(from) + squareName(to) + when (promotion) {
    null -> ""
    Kind.KNIGHT -> "n"
    else -> promotion.name.take(1).lowercase()
}

/** Joueur contrôlé par Stockfish (moteur embarqué dans l'appli, aucun accès réseau). */
object StockfishPlayer {

    /**
     * Calcule le coup de l'IA pour la position courante de [history]. Le moteur reçoit tous les coups
     * joués, pour tenir compte des répétitions et de la règle des 50 coups. À appeler depuis une
     * coroutine : la recherche dure au plus [AiLevel.moveTimeMs]. Renvoie `null` s'il n'y a aucun
     * coup à jouer.
     */
    suspend fun bestMove(history: GameHistory, level: AiLevel): Move? {
        val engine = getStockfish()
        engine.setOption("UCI_LimitStrength", (level.elo != null).toString())
        level.elo?.let { engine.setOption("UCI_Elo", it.toString()) }
        engine.setPosition(history.start.toFen(), history.moves.map { it.toUci() })
        val result = engine.search(moveTime = level.moveTimeMs)
        return history.position.findMove(result.bestMove)
    }
}
