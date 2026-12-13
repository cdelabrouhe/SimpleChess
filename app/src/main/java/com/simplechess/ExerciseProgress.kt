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

import android.content.Context

/**
 * Mémorise, pour chaque thème d'exercices, l'exercice à proposer au prochain lancement : celui qui
 * suit le dernier exercice résolu. Une fois le dernier exercice du thème résolu, on repart du début.
 */
class ExerciseProgress(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Index (à partir de 0) du prochain exercice du thème, borné à [0, total[ ; 0 par défaut. */
    fun nextIndex(theme: ExerciseTheme, total: Int): Int = clampIndex(prefs.getInt(key(theme), 0), total)

    /** Enregistre que l'exercice [solvedIndex] est résolu : le prochain sera le suivant (ou le premier après le dernier). */
    fun markSolved(theme: ExerciseTheme, solvedIndex: Int, total: Int) {
        prefs.edit().putInt(key(theme), indexAfter(solvedIndex, total)).apply()
    }

    private fun key(theme: ExerciseTheme) = "next_" + theme.name

    companion object {
        private const val PREFS_NAME = "exercise_progress"

        /** Index de l'exercice qui suit [solvedIndex] dans un thème de [total] exercices (boucle au début). */
        fun indexAfter(solvedIndex: Int, total: Int): Int =
            if (total <= 0 || solvedIndex + 1 >= total) 0 else solvedIndex + 1

        /** Ramène [saved] dans [0, total[ (la liste d'exercices a pu changer entre deux versions). */
        fun clampIndex(saved: Int, total: Int): Int =
            if (total <= 0 || saved !in 0 until total) 0 else saved
    }
}
