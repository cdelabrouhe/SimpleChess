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
 * Mémorise, pour chaque famille d'ouvertures, la dernière ouverture étudiée jusqu'au bout (dernier
 * coup joué) : au prochain lancement, le sélecteur de la famille s'ouvre sur l'ouverture suivante.
 * Après la dernière ouverture de la famille, on repart de la première.
 */
class OpeningProgress(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Index (à partir de 0, dans la famille) de l'ouverture à suggérer, borné à [0, total[ ; 0 par défaut. */
    fun nextIndex(family: OpeningFamily, total: Int): Int =
        ExerciseProgress.clampIndex(prefs.getInt(key(family), 0), total)

    /** Enregistre que l'ouverture [finishedIndex] de la famille est terminée : la suivante sera suggérée. */
    fun markFinished(family: OpeningFamily, finishedIndex: Int, total: Int) {
        prefs.edit().putInt(key(family), ExerciseProgress.indexAfter(finishedIndex, total)).apply()
    }

    private fun key(family: OpeningFamily) = "next_" + family.name

    private companion object {
        const val PREFS_NAME = "opening_progress"
    }
}
