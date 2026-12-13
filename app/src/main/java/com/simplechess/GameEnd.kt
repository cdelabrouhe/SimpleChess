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

/** Fin de partie qui ne vient pas de la position : abandon d'un joueur ou chute du drapeau. */
enum class EndReason {
    /** Le camp [ManualEnd.loser] abandonne. */
    RESIGN,

    /** Le camp [ManualEnd.loser] n'a plus de temps. */
    TIMEOUT,

    /** Plus de temps pour [ManualEnd.loser], mais son adversaire ne peut pas mater : nulle. */
    TIMEOUT_DRAW,
}

class ManualEnd(val reason: EndReason, val loser: Side)
