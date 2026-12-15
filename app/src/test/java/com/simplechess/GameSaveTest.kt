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
import org.junit.Assert.assertNull
import org.junit.Test

class GameSaveTest {
    private val sample = SavedGame(
        mode = GameMode.VS_AI,
        humanSide = Side.BLACK,
        level = AiLevel.HARD,
        timeControl = TimeControl.RAPID_15_10,
        fen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
        startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        whiteMs = 812_345L,
        blackMs = 15_000L,
        adviceLeft = 2,
    )

    @Test
    fun roundTrip() {
        assertEquals(sample, SavedGame.decode(sample.encode()))
    }

    @Test
    fun roundTripWithoutCustomStart() {
        val game = sample.copy(startFen = null, mode = GameMode.TWO_PLAYERS)
        assertEquals(game, SavedGame.decode(game.encode()))
    }

    @Test
    fun roundTripWithMoves() {
        val game = sample.copy(moves = listOf("e2e4"))
        assertEquals(game, SavedGame.decode(game.encode()))
    }

    @Test
    fun movesAreReplayed() {
        val history = sample.copy(moves = listOf("e2e4")).restoreHistory()
        assertEquals(sample.fen, history.position.toFen())
        assertEquals("coups rejoués", listOf("e2e4"), history.moves.map { it.toUci() })
    }

    @Test
    fun missingOrWrongMovesFallBackToFen() {
        // Sans coups (sauvegarde d'une ancienne version), coup illégal, coups qui mènent ailleurs.
        for (moves in listOf(emptyList(), listOf("e2e5"), listOf("d2d4"))) {
            val history = sample.copy(moves = moves).restoreHistory()
            assertEquals("position reprise avec $moves", sample.fen, history.position.toFen())
            assertEquals("aucun coup passé avec $moves", 0, history.moves.size)
        }
    }

    @Test
    fun invalidContentIsIgnored() {
        assertNull(SavedGame.decode(null))
        assertNull(SavedGame.decode(""))
        assertNull(SavedGame.decode("n'importe quoi"))
        assertNull(SavedGame.decode(sample.encode().replace("mode=VS_AI", "mode=EXERCISES")))
        assertNull(SavedGame.decode(sample.encode().replace("white=812345", "white=abc")))
        assertNull(SavedGame.decode(sample.encode().replace(" b KQkq e3 0 1", "")))
    }
}
