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
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject

/** Raison pour laquelle une partie en ligne ne peut pas commencer ou continuer. */
enum class OnlineFailure(@StringRes val messageRes: Int) {
    UNREACHABLE(R.string.online_error_unreachable),
    UNKNOWN_CODE(R.string.online_error_unknown_code),
    GAME_FULL(R.string.online_error_full),
    EXPIRED(R.string.online_error_expired),

    /** La même place a été reprise par une autre connexion. */
    REPLACED(R.string.online_error_replaced),
    ILLEGAL_MOVE(R.string.online_error_illegal_move),
    ;

    /** La place est perdue : inutile de proposer de reprendre la partie. */
    val isFinal: Boolean get() = this != UNREACHABLE && this != REPLACED
}

/** Place dans une salle : le code partagé et le jeton secret qui identifie ce joueur. */
data class OnlineTicket(val code: String, val token: String) {
    companion object {
        fun newToken(): String {
            val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}

/** Mémorise la place en cours, pour y revenir après la fermeture de l'application. */
class OnlineTicketStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("online_game", Context.MODE_PRIVATE)

    fun load(): OnlineTicket? {
        val code = prefs.getString("code", null) ?: return null
        val token = prefs.getString("token", null) ?: return null
        return OnlineTicket(code, token)
    }

    fun save(ticket: OnlineTicket) {
        prefs.edit().putString("code", ticket.code).putString("token", ticket.token).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}

/** Accès au relais dont l'adresse est [baseUrl] (sans barre finale). */
class RelayClient(private val baseUrl: String) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        // Détecte une connexion morte (changement de réseau, tunnel…) sans réveiller la salle.
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    /** Crée une salle et renvoie son code, ou `null` si le relais ne répond pas correctement. */
    suspend fun createGame(token: String, side: Side?, control: TimeControl): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/v1/games")
            .header("Authorization", "Bearer $token")
            .post(createGameBody(side, control).toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(request).execute().use { response ->
                if (response.code == 201) JSONObject(response.body.string()).getString("code") else null
            }
        } catch (e: IOException) {
            null
        } catch (e: JSONException) {
            null
        }
    }

    fun openSocket(ticket: OnlineTicket, listener: WebSocketListener): WebSocket {
        val request = Request.Builder()
            .url("$baseUrl/v1/games/${ticket.code}")
            .header("Authorization", "Bearer ${ticket.token}")
            .build()
        return http.newWebSocket(request, listener)
    }
}

private sealed interface SocketEvent {
    data object Opened : SocketEvent
    class Text(val text: String) : SocketEvent

    /** Connexion terminée ou refusée : [code] est un code HTTP, un code WebSocket ou `null`. */
    class Ended(val code: Int?) : SocketEvent
}

/** Transmet les événements d'OkHttp, émis sur ses propres threads, à la coroutine de [OnlineRoom]. */
private class SocketEvents(private val channel: Channel<SocketEvent>) : WebSocketListener() {
    override fun onOpen(webSocket: WebSocket, response: Response) {
        channel.trySend(SocketEvent.Opened)
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        channel.trySend(SocketEvent.Text(text))
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        channel.trySend(SocketEvent.Ended(code))
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        channel.trySend(SocketEvent.Ended(response?.code))
    }
}

/**
 * Connexion à une salle. [state] et [connected] sont observables par Compose ; tout s'utilise depuis
 * le thread principal.
 */
class OnlineRoom(private val relay: RelayClient, val ticket: OnlineTicket) {
    var state by mutableStateOf<OnlineState?>(null)
        private set
    var connected by mutableStateOf(false)
        private set

    private var socket: WebSocket? = null

    /** Dernier coup envoyé sur la connexion actuelle : numéro de la partie et nombre de coups. */
    private var sentMove: Pair<Int, Int>? = null

    /**
     * Reste connecté à la salle, en se reconnectant après une coupure, jusqu'à ce que la coroutine
     * soit annulée ou que la partie ne puisse plus continuer. [onState] reçoit chaque état et dit si
     * le relais vient de refuser un message ; il renvoie faux si l'état contient un coup illégal.
     */
    suspend fun run(onState: (state: OnlineState, refused: Boolean) -> Boolean): OnlineFailure {
        var failures = 0
        while (true) {
            val events = Channel<SocketEvent>(Channel.UNLIMITED)
            val ws = relay.openSocket(ticket, SocketEvents(events))
            var refused = false
            try {
                while (true) {
                    when (val event = events.receive()) {
                        SocketEvent.Opened -> {
                            socket = ws
                            sentMove = null
                            connected = true
                            failures = 0
                        }
                        is SocketEvent.Text -> when (val message = parseOnlineMessage(event.text)) {
                            is OnlineMessage.State -> {
                                state = message.state
                                if (!onState(message.state, refused)) return OnlineFailure.ILLEGAL_MOVE
                                refused = false
                            }
                            is OnlineMessage.Refused -> refused = true
                            null -> {}
                        }
                        is SocketEvent.Ended -> {
                            finalFailure(event.code)?.let { return it }
                            break
                        }
                    }
                }
            } finally {
                socket = null
                connected = false
                if (!ws.close(CLOSE_NORMAL, null)) ws.cancel()
            }
            delay(RETRY_DELAYS_MS[failures.coerceAtMost(RETRY_DELAYS_MS.lastIndex)])
            failures++
        }
    }

    private fun finalFailure(code: Int?): OnlineFailure? = when (code) {
        404 -> if (state == null) OnlineFailure.UNKNOWN_CODE else OnlineFailure.EXPIRED
        409 -> OnlineFailure.GAME_FULL
        4001 -> OnlineFailure.REPLACED
        4002 -> OnlineFailure.EXPIRED
        else -> null
    }

    /**
     * Envoie le dernier coup de [history], une seule fois par connexion. Hors connexion, il ne se
     * passe rien : le coup est renvoyé après le recalage qui suit la reconnexion.
     */
    fun sendLastMove(history: GameHistory) {
        val game = state?.game ?: return
        val move = game to history.moves.size
        if (sentMove != move && socket?.send(lastMoveMessage(history, game)) == true) sentMove = move
    }

    fun send(action: OnlineAction) {
        val game = state?.game ?: return
        socket?.send(actionMessage(action, game))
    }

    private companion object {
        const val CLOSE_NORMAL = 1000
        val RETRY_DELAYS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 15_000)
    }
}
