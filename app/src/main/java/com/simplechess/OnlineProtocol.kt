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

import org.json.JSONException
import org.json.JSONObject

/*
 * Messages échangés avec le relais du mode en ligne (voir server/README.md), et recalage de la partie
 * locale sur celle du relais. Aucun accès réseau ici : voir OnlineRoom.kt.
 */

enum class OnlinePhase { WAITING, PLAYING, OVER }

/** Raisons de fin du relais ; [status] est l'état de la partie qui y correspond sur l'échiquier. */
enum class OnlineEndReason(val status: Status? = null) {
    CHECKMATE(Status.CHECKMATE),
    STALEMATE(Status.STALEMATE),
    INSUFFICIENT_MATERIAL(Status.INSUFFICIENT_MATERIAL),
    THREEFOLD_REPETITION(Status.THREEFOLD_REPETITION),
    FIFTY_MOVES(Status.FIFTY_MOVES),
    RESIGN,
    TIMEOUT,
    DRAW_AGREEMENT,
    ;

    val wire: String get() = name.lowercase()

    companion object {
        /** Fin à annoncer pour [status], ou `null` si la partie continue. */
        fun of(status: Status): OnlineEndReason? = entries.firstOrNull { it.status == status }
    }
}

/** Fin de partie prononcée par le relais ; [winner] vaut `null` pour une nulle. */
data class OnlineResult(val winner: Side?, val reason: OnlineEndReason)

/** État complet de la partie, envoyé par le relais à chaque changement. */
data class OnlineState(
    val phase: OnlinePhase,
    /** Numéro de la partie dans la salle : augmente à chaque revanche. */
    val game: Int,
    val you: Side,
    val opponentOnline: Boolean,
    val baseSeconds: Int,
    /** Coups en notation UCI depuis la position initiale. */
    val moves: List<String>,
    val whiteMs: Long,
    val blackMs: Long,
    /** Camp dont le temps s'écoule, ou `null` si la pendule est arrêtée. */
    val running: Side?,
    /** Fin annoncée par le dernier joueur, à confirmer par l'autre. */
    val claim: OnlineEndReason?,
    val drawOffer: Side?,
    val rematch: Side?,
    val result: OnlineResult?,
)

sealed interface OnlineMessage {
    data class State(val state: OnlineState) : OnlineMessage

    /** Le relais a refusé le dernier message ; un état suit pour se recaler. */
    data class Refused(val code: String) : OnlineMessage
}

/** Lit un message du relais ; `null` s'il est invalide ou d'un type inconnu. */
fun parseOnlineMessage(text: String): OnlineMessage? = try {
    val json = JSONObject(text)
    when (json.getString("type")) {
        "state" -> OnlineMessage.State(parseState(json))
        "error" -> OnlineMessage.Refused(json.getString("code"))
        else -> null
    }
} catch (e: JSONException) {
    null
} catch (e: IllegalArgumentException) {
    null
}

private fun parseState(json: JSONObject): OnlineState {
    val clock = json.getJSONObject("clock")
    val moves = json.getJSONArray("moves")
    return OnlineState(
        phase = OnlinePhase.valueOf(json.getString("phase").uppercase()),
        game = json.getInt("game"),
        you = Side.valueOf(json.getString("you").uppercase()),
        opponentOnline = json.getBoolean("opponentOnline"),
        baseSeconds = json.getInt("baseSeconds"),
        moves = List(moves.length()) { moves.getString(it) },
        whiteMs = clock.getLong("whiteMs"),
        blackMs = clock.getLong("blackMs"),
        running = clock.side("running"),
        claim = json.text("claim")?.let { OnlineEndReason.valueOf(it.uppercase()) },
        drawOffer = json.side("drawOffer"),
        rematch = json.side("rematch"),
        result = json.optJSONObject("result")?.let {
            OnlineResult(it.side("winner"), OnlineEndReason.valueOf(it.getString("reason").uppercase()))
        },
    )
}

private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)

private fun JSONObject.side(key: String): Side? = text(key)?.let { Side.valueOf(it.uppercase()) }

/** Messages sans autre contenu que leur type. */
enum class OnlineAction { CONFIRM, RESIGN, DRAW, DECLINE_DRAW, REMATCH }

fun actionMessage(action: OnlineAction, game: Int): String =
    JSONObject().put("type", action.name.lowercase()).put("game", game).toString()

/** Message du dernier coup de [history], avec la fin de partie qu'il provoque s'il y en a une. */
fun lastMoveMessage(history: GameHistory, game: Int): String {
    val json = JSONObject()
        .put("type", "move")
        .put("game", game)
        .put("ply", history.moves.size - 1)
        .put("uci", history.moves.last().toUci())
    OnlineEndReason.of(history.status())?.let { json.put("end", it.wire) }
    return json.toString()
}

/** Réglages envoyés à la création d'une salle ; [side] à `null` : couleur tirée au sort. */
fun createGameBody(side: Side?, control: TimeControl): String = JSONObject()
    .put("side", side?.name?.lowercase() ?: "random")
    .put("baseSeconds", control.baseSeconds)
    .put("incrementSeconds", control.incrementSeconds)
    .toString()

/**
 * Résultat du recalage : [history] est la partie à afficher (le même objet si rien ne change),
 * [pending] indique que son dernier coup n'a pas encore été reçu par le relais, [opponentMove] est le
 * coup que l'adversaire vient de jouer.
 */
class OnlineSync(val history: GameHistory, val pending: Boolean = false, val opponentMove: Move? = null)

/**
 * Recale la partie locale [local] (partie numéro [localGame] de la salle) sur l'état du relais. Un
 * coup du joueur que le relais n'a pas encore reçu est gardé si [keepPending] ; sinon le relais fait
 * foi. Renvoie `null` si le relais transmet un coup illégal.
 */
fun syncOnline(local: GameHistory, localGame: Int, state: OnlineState, keepPending: Boolean): OnlineSync? {
    val base = if (localGame == state.game) local else GameHistory(Position.initial())
    val known = base.moves.map { it.toUci() }
    if (known == state.moves) return OnlineSync(base)

    val ownLastMove = known.isNotEmpty() && base.position.turn == state.you.other
    if (keepPending && ownLastMove && state.phase == OnlinePhase.PLAYING && known.dropLast(1) == state.moves) {
        return OnlineSync(base, pending = true)
    }
    if (state.moves.size == known.size + 1 && state.moves.dropLast(1) == known) {
        val move = base.position.findMove(state.moves.last()) ?: return null
        return OnlineSync(base.play(move), opponentMove = move.takeIf { base.position.turn != state.you })
    }
    return GameHistory.replay(Position.initial(), state.moves)?.let { OnlineSync(it) }
}

/** Longueur d'un code d'invitation. */
const val ONLINE_CODE_LENGTH = 6

/** Met en forme un code saisi : majuscules, sans espace ni tiret. */
fun cleanOnlineCode(text: String): String =
    text.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(ONLINE_CODE_LENGTH)
