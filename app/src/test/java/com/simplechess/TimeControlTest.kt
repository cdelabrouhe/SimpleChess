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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeControlTest {
    @Test
    fun noClockIsDisabled() {
        assertFalse(TimeControl.NONE.enabled)
        assertTrue(TimeControl.BLITZ_3_2.enabled)
        assertEquals(180_000L, TimeControl.BLITZ_3_2.baseMs)
        assertEquals(2_000L, TimeControl.BLITZ_3_2.incrementMs)
        assertEquals(0L, TimeControl.BLITZ_5.incrementMs)
    }

    @Test
    fun clockFormat() {
        assertEquals("0.0", formatClock(0))
        assertEquals("0.0", formatClock(-50))
        assertEquals("9.4", formatClock(9_400))
        assertEquals("0:10", formatClock(10_000))
        assertEquals("0:11", formatClock(10_001))
        assertEquals("1:05", formatClock(65_000))
        assertEquals("10:00", formatClock(600_000))
        assertEquals("10:00", formatClock(599_999))
    }

    @Test
    fun matingMaterial() {
        fun has(fen: String, side: Side) = hasMatingMaterial(positionFromFen(fen), side)
        assertFalse(has("7k/8/8/8/8/8/8/K7 w - -", Side.WHITE))
        assertFalse(has("7k/8/8/8/8/8/8/KB6 w - -", Side.WHITE))
        assertFalse(has("7k/8/8/8/8/8/8/KN6 w - -", Side.WHITE))
        assertTrue(has("7k/8/8/8/8/8/8/KNN5 w - -", Side.WHITE))
        assertTrue(has("7k/8/8/8/8/8/8/KBN5 w - -", Side.WHITE))
        assertTrue(has("7k/8/8/8/8/8/P7/K7 w - -", Side.WHITE))
        assertTrue(has("7k/8/8/8/8/8/8/KR6 w - -", Side.WHITE))
        assertTrue(has("7k/8/8/8/8/8/8/KQ6 w - -", Side.WHITE))
        // Les pièces de l'autre camp ne comptent pas.
        assertFalse(has("7k/8/8/8/8/8/8/KQ6 w - -", Side.BLACK))
    }
}
