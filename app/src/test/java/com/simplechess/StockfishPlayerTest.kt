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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StockfishPlayerTest {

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

    @Test
    fun fenOfInitialPosition() {
        assertEquals(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            Position.initial().toFen(),
        )
    }

    @Test
    fun fenAfterE4HasEnPassantSquare() {
        val e4 = Position.initial().findMove("e2e4")
        assertNotNull(e4)
        assertEquals(
            "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
            Position.initial().applyMove(e4!!).toFen(),
        )
    }

    @Test
    fun fenRoundTrip() {
        val fens = listOf(
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
            "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq c6 0 1",
            "r3k2r/8/8/8/8/8/8/R3K2R b Kq - 0 1",
        )
        for (fen in fens) assertEquals(fen, fromFen(fen).toFen())
    }

    @Test
    fun findMoveParsesNormalMovesAndCastling() {
        val start = Position.initial()
        assertEquals(Move(52, 36), start.findMove("e2e4"))
        assertEquals(Move(62, 45), start.findMove("g1f3"))
        assertNull(start.findMove("e2e5"))
        assertNull(start.findMove("zz"))

        val castle = fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        assertEquals(Move(60, 62), castle.findMove("e1g1"))
        assertEquals(Move(60, 58), castle.findMove("e1c1"))
    }

    @Test
    fun findMoveParsesPromotion() {
        val pos = fromFen("8/P6k/8/8/8/8/8/4K3 w - - 0 1")
        assertEquals(Move(8, 0, Kind.QUEEN), pos.findMove("a7a8q"))
        assertEquals(Move(8, 0, Kind.KNIGHT), pos.findMove("a7a8n"))
        assertNull(pos.findMove("a7a8"))
    }

    @Test
    fun toUciIsTheInverseOfFindMove() {
        val start = Position.initial()
        assertEquals("e2e4", start.findMove("e2e4")?.toUci())
        val pos = fromFen("8/P6k/8/8/8/8/8/4K3 w - - 0 1")
        for (uci in listOf("a7a8q", "a7a8r", "a7a8b", "a7a8n")) assertEquals(uci, pos.findMove(uci)?.toUci())
    }

    @Test
    fun squareNames() {
        assertEquals("a8", squareName(0))
        assertEquals("h1", squareName(63))
        assertEquals("e3", squareName(44))
    }
}
