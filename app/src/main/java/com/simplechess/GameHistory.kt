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

/**
 * Partie en cours, immuable : position de départ, coups joués et position courante. Complète
 * [Position], qui ne connaît pas le passé, avec les nulles qui en dépendent : triple répétition et
 * règle des 50 coups. [play] renvoie un nouvel historique.
 */
class GameHistory private constructor(
    val start: Position,
    val moves: List<Move>,
    val position: Position,
    /** Demi-coups joués depuis la dernière prise ou le dernier coup de pion. */
    val halfmoveClock: Int,
    /** Clés des positions rencontrées depuis le dernier coup irréversible, la courante comprise. */
    private val keys: List<String>,
) {
    constructor(start: Position) : this(start, emptyList(), start, 0, listOf(start.repetitionKey()))

    fun play(move: Move): GameHistory {
        val after = position.applyMove(move)
        // La prise en passant est un coup de pion : inutile de la traiter à part.
        val irreversible = position.board[move.to] != null || position.board[move.from]?.kind == Kind.PAWN
        val key = after.repetitionKey()
        return GameHistory(
            start = start,
            moves = moves + move,
            position = after,
            halfmoveClock = if (irreversible) 0 else halfmoveClock + 1,
            keys = if (irreversible) listOf(key) else keys + key,
        )
    }

    /**
     * État de la partie. La nulle est prononcée d'office à la troisième répétition ou après 50 coups
     * de chaque camp sans prise ni coup de pion ; le mat et le pat passent avant.
     */
    fun status(): Status {
        val status = position.status()
        return when {
            status.isOver -> status
            keys.count { it == keys.last() } >= 3 -> Status.THREEFOLD_REPETITION
            halfmoveClock >= 100 -> Status.FIFTY_MOVES
            else -> status
        }
    }

    companion object {
        /** Rejoue des coups en notation UCI depuis [start] ; `null` si l'un d'eux est illégal. */
        fun replay(start: Position, uciMoves: List<String>): GameHistory? {
            var history = GameHistory(start)
            for (uci in uciMoves) {
                history = history.play(history.position.findMove(uci) ?: return null)
            }
            return history
        }
    }
}

/**
 * Deux positions sont identiques pour la répétition si elles ont les mêmes pièces, le même trait et
 * les mêmes droits de roque et de prise en passant. Cette dernière ne compte que si elle est jouable.
 */
private fun Position.repetitionKey(): String {
    val enPassantPlayable = enPassant in 0..63 && board.indices.any { sq ->
        board[sq] == Piece(Kind.PAWN, turn) && legalMovesFrom(sq).any { it.to == enPassant }
    }
    return if (enPassantPlayable) toFen() else Position(board, turn, castling, -1).toFen()
}
