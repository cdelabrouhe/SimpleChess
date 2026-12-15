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

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineProtocolTest {

    private val start = GameHistory(Position.initial())

    private fun history(vararg moves: String): GameHistory = GameHistory.replay(Position.initial(), moves.toList())!!

    private fun state(
        vararg moves: String,
        you: Side = Side.WHITE,
        game: Int = 1,
        phase: OnlinePhase = OnlinePhase.PLAYING,
    ) = OnlineState(
        phase = phase, game = game, you = you, opponentOnline = true, baseSeconds = 0, moves = moves.toList(),
        whiteMs = 0, blackMs = 0, running = null, claim = null, drawOffer = null, rematch = null, result = null,
    )

    @Test
    fun parsesPlayingState() {
        val message = parseOnlineMessage(
            """{"type":"state","phase":"playing","game":2,"you":"black","opponentOnline":false,
            "baseSeconds":900,"incrementSeconds":10,"moves":["e2e4","e7e5"],
            "clock":{"whiteMs":900000,"blackMs":899000,"running":"white"},
            "claim":null,"drawOffer":"white","rematch":null,"result":null}""",
        )
        val expected = OnlineState(
            phase = OnlinePhase.PLAYING, game = 2, you = Side.BLACK, opponentOnline = false, baseSeconds = 900,
            moves = listOf("e2e4", "e7e5"), whiteMs = 900_000, blackMs = 899_000, running = Side.WHITE,
            claim = null, drawOffer = Side.WHITE, rematch = null, result = null,
        )
        assertEquals(OnlineMessage.State(expected), message)
    }

    @Test
    fun parsesEveryResult() {
        for (reason in OnlineEndReason.entries) {
            val message = parseOnlineMessage(
                """{"type":"state","phase":"over","game":1,"you":"white","opponentOnline":true,"baseSeconds":0,
                "incrementSeconds":0,"moves":[],"clock":{"whiteMs":0,"blackMs":0,"running":null},"claim":null,
                "drawOffer":null,"rematch":"black","result":{"winner":null,"reason":"${reason.wire}"}}""",
            )
            assertEquals(OnlineResult(null, reason), (message as OnlineMessage.State).state.result)
        }
    }

    @Test
    fun ignoresInvalidMessages() {
        assertEquals(OnlineMessage.Refused("not_your_turn"), parseOnlineMessage("""{"type":"error","code":"not_your_turn"}"""))
        for (text in listOf("", "pas du json", "{}", """{"type":"inconnu"}""", """{"type":"state","phase":"autre"}""")) {
            assertNull("message accepté : $text", parseOnlineMessage(text))
        }
    }

    @Test
    fun writesMessages() {
        val move = JSONObject(lastMoveMessage(history("e2e4", "e7e5"), 3))
        assertEquals("move", move.getString("type"))
        assertEquals(3, move.getInt("game"))
        assertEquals("nombre de coups déjà joués", 1, move.getInt("ply"))
        assertEquals("e7e5", move.getString("uci"))
        assertFalse("aucune fin à annoncer", move.has("end"))

        val mate = JSONObject(lastMoveMessage(history("f2f3", "e7e5", "g2g4", "d8h4"), 1))
        assertEquals("checkmate", mate.getString("end"))

        assertEquals("decline_draw", JSONObject(actionMessage(OnlineAction.DECLINE_DRAW, 1)).getString("type"))
        val body = JSONObject(createGameBody(null, TimeControl.RAPID_15_10))
        assertEquals("random", body.getString("side"))
        assertEquals(900, body.getInt("baseSeconds"))
        assertEquals(10, body.getInt("incrementSeconds"))
    }

    @Test
    fun syncKeepsIdenticalGame() {
        val local = history("e2e4")
        assertSame(local, syncOnline(local, 1, state("e2e4"), keepPending = true)!!.history)
    }

    @Test
    fun syncPlaysOpponentMove() {
        val sync = syncOnline(history("e2e4"), 1, state("e2e4", "e7e5"), keepPending = true)!!
        assertEquals(listOf("e2e4", "e7e5"), sync.history.moves.map { it.toUci() })
        assertEquals("e7e5", sync.opponentMove?.toUci())
    }

    @Test
    fun syncKeepsOwnMoveNotYetReceived() {
        val local = history("e2e4")
        val sync = syncOnline(local, 1, state(), keepPending = true)!!
        assertSame(local, sync.history)
        assertTrue("coup à renvoyer", sync.pending)
    }

    @Test
    fun syncDropsRefusedOrLateMove() {
        val local = history("e2e4")
        val refused = syncOnline(local, 1, state(), keepPending = false)!!
        assertEquals("coup refusé", 0, refused.history.moves.size)
        val late = syncOnline(local, 1, state(phase = OnlinePhase.OVER), keepPending = true)!!
        assertEquals("partie finie avant le coup", 0, late.history.moves.size)
        assertFalse("rien à renvoyer", late.pending)
    }

    @Test
    fun syncRestoresWholeGame() {
        val sync = syncOnline(start, 0, state("e2e4", "e7e5", "g1f3"), keepPending = true)!!
        assertEquals(3, sync.history.moves.size)
        assertNull("pas d'animation pour une partie reprise", sync.opponentMove)
    }

    @Test
    fun syncStartsRematchFromInitialPosition() {
        val local = history("e2e4")
        val sync = syncOnline(local, 1, state(game = 2, you = Side.BLACK), keepPending = true)!!
        assertNotSame(local, sync.history)
        assertEquals(0, sync.history.moves.size)
    }

    @Test
    fun syncRejectsIllegalMoves() {
        assertNull(syncOnline(history("e2e4"), 1, state("e2e4", "e7e4"), keepPending = true))
        assertNull(syncOnline(start, 0, state("e2e5", "e7e5"), keepPending = true))
    }

    @Test
    fun cleansTypedCode() {
        assertEquals("K7M2QX", cleanOnlineCode(" k7m-2qx "))
        assertEquals("ABCDEF", cleanOnlineCode("abcdefgh"))
    }
}
