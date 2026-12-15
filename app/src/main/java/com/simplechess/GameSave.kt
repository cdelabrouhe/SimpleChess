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
 * Partie à deux joueurs ou contre l'IA mise de côté pour être reprise au prochain lancement.
 * [fen] est la position courante, [startFen] la position de départ si elle n'est pas la position
 * initiale (partie contre l'IA lancée depuis une ouverture), [moves] les coups joués en notation UCI
 * (pour les nulles par répétition et des 50 coups), [whiteMs] / [blackMs] le temps restant.
 */
data class SavedGame(
    val mode: GameMode,
    val humanSide: Side,
    val level: AiLevel,
    val timeControl: TimeControl,
    val fen: String,
    val startFen: String?,
    val whiteMs: Long,
    val blackMs: Long,
    val adviceLeft: Int,
    val moves: List<String> = emptyList(),
) {
    /**
     * Rejoue la partie. Si les coups manquent (sauvegarde d'une ancienne version) ou ne mènent pas à
     * [fen], on repart de [fen] sans les coups passés.
     */
    fun restoreHistory(): GameHistory {
        val start = startFen?.let { positionFromFen(it) } ?: Position.initial()
        return GameHistory.replay(start, moves)?.takeIf { it.position.toFen() == fen }
            ?: GameHistory(positionFromFen(fen))
    }

    /** Texte stocké dans les préférences : une ligne « clé=valeur » par champ. */
    fun encode(): String = buildString {
        append("mode=").append(mode.name).append('\n')
        append("human=").append(humanSide.name).append('\n')
        append("level=").append(level.name).append('\n')
        append("clock=").append(timeControl.name).append('\n')
        append("fen=").append(fen).append('\n')
        if (startFen != null) append("start=").append(startFen).append('\n')
        append("white=").append(whiteMs).append('\n')
        append("black=").append(blackMs).append('\n')
        append("advice=").append(adviceLeft).append('\n')
        if (moves.isNotEmpty()) append("moves=").append(moves.joinToString(" ")).append('\n')
    }

    companion object {
        /** Relit un texte produit par [encode] ; `null` si le contenu est absent ou invalide. */
        fun decode(text: String?): SavedGame? {
            if (text.isNullOrBlank()) return null
            return try {
                val map = text.lines()
                    .filter { it.contains('=') }
                    .associate { it.substringBefore('=') to it.substringAfter('=') }
                val mode = GameMode.valueOf(map.getValue("mode"))
                if (mode != GameMode.TWO_PLAYERS && mode != GameMode.VS_AI) return null
                val fen = map.getValue("fen")
                positionFromFen(fen)
                val start = map["start"]
                if (start != null) positionFromFen(start)
                SavedGame(
                    mode = mode,
                    humanSide = Side.valueOf(map.getValue("human")),
                    level = AiLevel.valueOf(map.getValue("level")),
                    timeControl = TimeControl.valueOf(map.getValue("clock")),
                    fen = fen,
                    startFen = start,
                    whiteMs = map.getValue("white").toLong(),
                    blackMs = map.getValue("black").toLong(),
                    adviceLeft = map.getValue("advice").toInt(),
                    moves = map["moves"].orEmpty().split(' ').filter { it.isNotEmpty() },
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

/** Stockage de la partie en cours dans les préférences de l'application. */
class GameSaveStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SavedGame? = SavedGame.decode(prefs.getString(KEY, null))

    fun save(game: SavedGame) {
        prefs.edit().putString(KEY, game.encode()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val PREFS_NAME = "game_save"
        const val KEY = "game"
    }
}
