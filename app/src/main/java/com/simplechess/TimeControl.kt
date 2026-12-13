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

import androidx.annotation.StringRes

/**
 * Cadences de la pendule (parties à 2 joueurs ou contre l'IA) : temps de départ de chaque camp et
 * incrément ajouté après chaque coup joué.
 */
enum class TimeControl(@StringRes val labelRes: Int, val baseSeconds: Int, val incrementSeconds: Int) {
    NONE(R.string.clock_none, 0, 0),
    BLITZ_3_2(R.string.clock_3_2, 180, 2),
    BLITZ_5(R.string.clock_5_0, 300, 0),
    RAPID_10(R.string.clock_10_0, 600, 0),
    RAPID_15_10(R.string.clock_15_10, 900, 10),
    ;

    val enabled: Boolean get() = baseSeconds > 0
    val baseMs: Long get() = baseSeconds * 1000L
    val incrementMs: Long get() = incrementSeconds * 1000L
}

/** Temps restant affiché sur la pendule : « 12:05 », ou « 9.4 » sous les 10 dernières secondes. */
fun formatClock(ms: Long): String {
    val v = ms.coerceAtLeast(0L)
    if (v < 10_000L) return "${v / 1000}.${(v % 1000) / 100}"
    val totalSeconds = (v + 999L) / 1000L
    val seconds = totalSeconds % 60
    return "${totalSeconds / 60}:${if (seconds < 10) "0" else ""}$seconds"
}

/**
 * Le camp [side] peut-il encore mater avec ce qui lui reste ? Sinon, perdre au temps contre lui
 * donne partie nulle. Un pion, une tour, une dame ou deux pièces mineures suffisent ; un roi seul
 * ou avec un seul fou ou cavalier ne suffit pas.
 */
fun hasMatingMaterial(position: Position, side: Side): Boolean {
    var minors = 0
    for (p in position.board) {
        if (p == null || p.side != side) continue
        when (p.kind) {
            Kind.PAWN, Kind.ROOK, Kind.QUEEN -> return true
            Kind.BISHOP, Kind.KNIGHT -> minors++
            Kind.KING -> {}
        }
    }
    return minors >= 2
}
