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
import org.junit.Assert.assertTrue
import org.junit.Test

class ExercisesTest {

    /** Joue toute la solution ; échoue si un coup est illégal. Renvoie la position finale. */
    private fun playSolution(ex: Exercise): Position {
        var p = positionFromFen(ex.fen)
        for ((i, uci) in ex.moves.withIndex()) {
            val move = p.findMove(uci)
            assertNotNull("coup illégal n°${i + 1} ($uci) dans ${ex.fen}", move)
            p = p.applyMove(move!!)
        }
        return p
    }

    @Test
    fun fenRoundTrip() {
        val start = Position.initial()
        assertEquals(start.toFen(), positionFromFen(start.toFen()).toFen())
        val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        assertEquals("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", positionFromFen(fen).toFen())
    }

    @Test
    fun everyThemeHasExercises() {
        assertEquals(ExerciseTheme.entries.toList(), availableThemes())
    }

    @Test
    fun solutionsAreLegalAndEndWithThePlayersMove() {
        for (ex in EXERCISES) {
            playSolution(ex)
            // Les coups alternent joueur / adversaire et le dernier est celui du joueur.
            assertEquals("solution de longueur paire dans ${ex.fen}", 1, ex.moves.size % 2)
        }
    }

    @Test
    fun startPositionsAreNotFinished() {
        for (ex in EXERCISES) {
            val p = positionFromFen(ex.fen)
            assertTrue("partie déjà finie : ${ex.fen}", p.status() == Status.ONGOING || p.status() == Status.CHECK)
            assertEquals(ex.playerSide, p.turn)
        }
    }

    @Test
    fun startPositionsAreLegal() {
        // Le camp qui n'a pas le trait ne doit jamais être en échec, et chaque camp a un seul roi.
        for (ex in EXERCISES) {
            val p = positionFromFen(ex.fen)
            assertEquals("roi blanc dans ${ex.fen}", 1, p.board.count { it == Piece(Kind.KING, Side.WHITE) })
            assertEquals("roi noir dans ${ex.fen}", 1, p.board.count { it == Piece(Kind.KING, Side.BLACK) })
            assertTrue("position illégale (adversaire en échec) : ${ex.fen}", !p.inCheck(p.turn.other))
        }
    }

    @Test
    fun matesEndWithCheckmate() {
        val expectedLength = mapOf(ExerciseTheme.MATE_IN_1 to 1, ExerciseTheme.MATE_IN_2 to 3, ExerciseTheme.MATE_IN_3 to 5)
        for ((theme, length) in expectedLength) {
            for (ex in EXERCISES.filter { it.theme == theme }) {
                assertEquals("longueur de la solution de ${ex.fen}", length, ex.moves.size)
                assertEquals(Status.CHECKMATE, playSolution(ex).status())
            }
        }
        // Roi + dame / roi + tour contre roi : la solution est la suite complète jusqu'au mat.
        for (ex in EXERCISES.filter { it.theme == ExerciseTheme.KQ_VS_K || it.theme == ExerciseTheme.KR_VS_K }) {
            assertEquals("mat attendu dans ${ex.fen}", Status.CHECKMATE, playSolution(ex).status())
        }
    }

    @Test
    fun longMatesHaveNoShortcut() {
        // Dans un « mat en 2 » ou « mat en 3 », aucun coup ne mate tout de suite : sinon l'exercice
        // serait faux.
        for (ex in EXERCISES.filter { it.theme == ExerciseTheme.MATE_IN_2 || it.theme == ExerciseTheme.MATE_IN_3 }) {
            val p = positionFromFen(ex.fen)
            val immediate = (0 until 64).flatMap { p.legalMovesFrom(it) }.any { p.applyMove(it).status() == Status.CHECKMATE }
            assertTrue("mat en 1 dans ${ex.fen}", !immediate)
        }
    }

    @Test
    fun everyThemeHasAtLeastFourExercises() {
        for (theme in ExerciseTheme.entries) {
            assertTrue("pas assez d'exercices pour $theme", exercisesOf(theme).size >= 4)
        }
    }

    @Test
    fun noDuplicatePositions() {
        val boards = EXERCISES.map { it.fen.split(' ').take(2).joinToString(" ") }
        assertEquals(boards.size, boards.toSet().size)
    }
}
