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
import org.junit.Test

class ExerciseProgressTest {
    @Test
    fun nextExerciseFollowsTheSolvedOne() {
        assertEquals(1, ExerciseProgress.indexAfter(0, 10))
        assertEquals(5, ExerciseProgress.indexAfter(4, 10))
    }

    @Test
    fun afterTheLastExerciseWeStartOver() {
        assertEquals(0, ExerciseProgress.indexAfter(9, 10))
        assertEquals(0, ExerciseProgress.indexAfter(0, 0))
    }

    @Test
    fun savedIndexIsClampedWhenTheListShrinks() {
        assertEquals(3, ExerciseProgress.clampIndex(3, 10))
        assertEquals(0, ExerciseProgress.clampIndex(12, 10))
        assertEquals(0, ExerciseProgress.clampIndex(-1, 10))
        assertEquals(0, ExerciseProgress.clampIndex(0, 0))
    }
}
