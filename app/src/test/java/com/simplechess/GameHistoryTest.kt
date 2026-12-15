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

class GameHistoryTest {

    private fun play(history: GameHistory, moves: String): GameHistory =
        moves.split(" ").fold(history) { h, uci ->
            val move = h.position.findMove(uci)
            assertNotNull("coup illégal $uci dans ${h.position.toFen()}", move)
            h.play(move!!)
        }

    private fun from(fen: String) = GameHistory(positionFromFen(fen))

    @Test
    fun keepsMovesAndPosition() {
        val h = play(GameHistory(Position.initial()), "e2e4 e7e5 g1f3")
        assertEquals(listOf("e2e4", "e7e5", "g1f3"), h.moves.map { it.toUci() })
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 0 1", h.position.toFen())
        assertEquals(Position.initial().toFen(), h.start.toFen())
    }

    @Test
    fun drawOnThirdOccurrence() {
        val h = play(GameHistory(Position.initial()), "g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1")
        assertEquals("deux occurrences seulement", Status.ONGOING, h.status())
        assertEquals("troisième occurrence", Status.THREEFOLD_REPETITION, play(h, "f6g8").status())
    }

    @Test
    fun castlingRightsDistinguishPositions() {
        // Au 8e demi-coup, l'échiquier de départ est vu trois fois, mais la première avec le roque.
        val h = play(from("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1"), "e1e2 e8e7 e2e1 e7e8 e1e2 e8e7 e2e1 e7e8")
        assertEquals("droits de roque différents", Status.ONGOING, h.status())
        assertEquals(Status.THREEFOLD_REPETITION, play(h, "e1e2").status())
    }

    @Test
    fun enPassantCountsOnlyIfPlayable() {
        val shuffle = "e2e4 e8e7 e1e2 e7e8 e2e1 e8e7 e1e2 e7e8 e2e1"
        val playable = play(from("4k3/8/8/8/3p4/8/4P3/4K3 w - - 0 1"), shuffle)
        assertEquals("prise en passant possible la première fois", Status.ONGOING, playable.status())
        val notPlayable = play(from("4k3/8/8/8/p7/8/4P3/4K3 w - - 0 1"), shuffle)
        assertEquals("aucune prise en passant possible", Status.THREEFOLD_REPETITION, notPlayable.status())
    }

    @Test
    fun pawnMoveAndCaptureResetClock() {
        val h = play(GameHistory(Position.initial()), "g1f3 g8f6")
        assertEquals(2, h.halfmoveClock)
        assertEquals("prise", 0, play(h, "f3e5 f6e4 e5d7").halfmoveClock)
        assertEquals("coup de pion", 0, play(h, "e2e4").halfmoveClock)
    }

    /**
     * 99 demi-coups sans prise ni coup de pion : le roi blanc serpente de h2 à h5 puis revient sur ses
     * pas (chaque position est vue deux fois au plus), le roi noir va et vient entre g8 et h8.
     */
    private fun after99HalfMoves(): GameHistory {
        val path = (2..5).flatMap { rank ->
            val row = ('a'..'h').map { "$it$rank" }
            if (rank % 2 == 0) row.reversed() else row
        }
        val walk = path + path.reversed().drop(1)
        var h = from("6k1/5ppp/8/8/8/8/7K/R7 b - - 0 1")
        for (i in 0 until 50) {
            h = play(h, if (i % 2 == 0) "g8h8" else "h8g8")
            if (i < 49) h = play(h, walk[i] + walk[i + 1])
        }
        return h
    }

    @Test
    fun drawAfterFiftyMoves() {
        val h = after99HalfMoves()
        assertEquals(99, h.halfmoveClock)
        assertEquals(Status.ONGOING, h.status())
        assertEquals(Status.FIFTY_MOVES, play(h, "a1b1").status())
    }

    @Test
    fun checkmateBeatsFiftyMoves() {
        assertEquals(Status.CHECKMATE, play(after99HalfMoves(), "a1a8").status())
    }

    @Test
    fun replayRejectsIllegalMoves() {
        val h = GameHistory.replay(Position.initial(), listOf("e2e4", "e7e5"))
        assertEquals(2, h?.moves?.size)
        assertNull(GameHistory.replay(Position.initial(), listOf("e2e4", "e2e4")))
    }
}
