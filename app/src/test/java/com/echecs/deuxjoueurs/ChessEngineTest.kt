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

import org.junit.Assert.assertEquals
import org.junit.Test

class ChessEngineTest {

    private fun fromFen(fen: String): Position {
        val parts = fen.split(" ")
        val board = arrayOfNulls<Piece>(64)
        var sq = 0
        for (ch in parts[0]) {
            when {
                ch == '/' -> {}
                ch.isDigit() -> sq += ch.digitToInt()
                else -> {
                    val side = if (ch.isUpperCase()) Side.WHITE else Side.BLACK
                    val kind = when (ch.lowercaseChar()) {
                        'k' -> Kind.KING; 'q' -> Kind.QUEEN; 'r' -> Kind.ROOK
                        'b' -> Kind.BISHOP; 'n' -> Kind.KNIGHT; else -> Kind.PAWN
                    }
                    board[sq++] = Piece(kind, side)
                }
            }
        }
        val turn = if (parts[1] == "w") Side.WHITE else Side.BLACK
        var rights = 0
        if ('K' in parts[2]) rights = rights or 1
        if ('Q' in parts[2]) rights = rights or 2
        if ('k' in parts[2]) rights = rights or 4
        if ('q' in parts[2]) rights = rights or 8
        val ep = if (parts[3] == "-") -1 else (8 - parts[3][1].digitToInt()) * 8 + (parts[3][0] - 'a')
        return Position(board, turn, rights, ep)
    }

    private fun perft(pos: Position, depth: Int): Long {
        if (depth == 0) return 1
        var n = 0L
        for (i in 0 until 64) {
            if (pos.board[i]?.side != pos.turn) continue
            for (m in pos.legalMovesFrom(i)) {
                n += if (depth == 1) 1 else perft(pos.applyMove(m), depth - 1)
            }
        }
        return n
    }

    @Test
    fun startPosition() {
        val p = Position.initial()
        assertEquals(20L, perft(p, 1))
        assertEquals(400L, perft(p, 2))
        assertEquals(8902L, perft(p, 3))
        assertEquals(197281L, perft(p, 4))
    }

    @Test
    fun kiwipeteCastlingAndPins() {
        val p = fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -")
        assertEquals(48L, perft(p, 1))
        assertEquals(2039L, perft(p, 2))
        assertEquals(97862L, perft(p, 3))
    }

    @Test
    fun enPassantAndCheckEdgeCases() {
        val p = fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -")
        assertEquals(14L, perft(p, 1))
        assertEquals(191L, perft(p, 2))
        assertEquals(2812L, perft(p, 3))
        assertEquals(43238L, perft(p, 4))
        assertEquals(674624L, perft(p, 5))
    }

    @Test
    fun promotionsAndCheckEvasion() {
        val p = fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -")
        assertEquals(6L, perft(p, 1))
        assertEquals(264L, perft(p, 2))
        assertEquals(9467L, perft(p, 3))
    }

    @Test
    fun foolsMateIsCheckmate() {
        var p = Position.initial()
        fun play(from: Int, to: Int) {
            p = p.applyMove(p.legalMovesFrom(from).first { it.to == to })
        }
        play(53, 45) // f2-f3
        play(12, 28) // e7-e5
        play(54, 38) // g2-g4
        play(3, 39)  // Dd8-h4
        assertEquals(Status.CHECKMATE, p.status())
    }

    @Test
    fun stalemateIsDetected() {
        val p = fromFen("7k/5Q2/6K1/8/8/8/8/8 b - -")
        assertEquals(Status.STALEMATE, p.status())
    }

    @Test
    fun checkRestrictsMoves() {
        val p = fromFen("rnbqk1nr/ppp2ppp/8/1B6/4P3/8/PPPP1PPP/RNBQK1NR b KQkq -")
        assertEquals(Status.CHECK, p.status())
        // Seuls les coups qui parent l'échec sont autorisés : c6 ou d7 (cavalier, dame, fou, pion c7).
        val all = (0 until 64).flatMap { p.legalMovesFrom(it) }
        assertEquals(true, all.isNotEmpty())
        for (m in all) assertEquals(false, p.applyMove(m).inCheck(Side.BLACK))
        // Aucun coup de tour (a8) ni de pion h7 : ils ne parent pas l'échec.
        assertEquals(true, all.none { it.from == 0 || it.from == 15 })
    }
}
