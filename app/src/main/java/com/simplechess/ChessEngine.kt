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

import kotlin.math.abs

enum class Side {
    WHITE, BLACK;

    val other: Side get() = if (this == WHITE) BLACK else WHITE
}

enum class Kind { KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN }

data class Piece(val kind: Kind, val side: Side)

/** Cases numérotées de 0 (a8, en haut à gauche) à 63 (h1, en bas à droite). */
data class Move(val from: Int, val to: Int, val promotion: Kind? = null)

enum class Status {
    ONGOING, CHECK, CHECKMATE, STALEMATE, INSUFFICIENT_MATERIAL,

    /** Nulles qui dépendent des coups passés : renvoyées par [GameHistory.status] seulement. */
    THREEFOLD_REPETITION, FIFTY_MOVES;

    val isDraw: Boolean
        get() = this == STALEMATE || this == INSUFFICIENT_MATERIAL || this == THREEFOLD_REPETITION || this == FIFTY_MOVES

    /** La partie est finie : mat ou nulle. */
    val isOver: Boolean get() = this == CHECKMATE || isDraw
}

/**
 * Position immuable : toute action renvoie une nouvelle position.
 * castling : bits 1 = roque blanc côté roi, 2 = blanc côté dame, 4 = noir côté roi, 8 = noir côté dame.
 * enPassant : case d'arrivée possible d'une prise en passant, ou -1.
 */
class Position(
    val board: Array<Piece?>,
    val turn: Side,
    val castling: Int,
    val enPassant: Int,
) {

    fun kingSquare(side: Side): Int {
        for (i in 0 until 64) {
            val p = board[i]
            if (p != null && p.kind == Kind.KING && p.side == side) return i
        }
        return -1
    }

    fun isAttacked(sq: Int, by: Side): Boolean {
        val r = sq / 8
        val c = sq % 8

        val pawnRow = if (by == Side.WHITE) r + 1 else r - 1
        if (pawnRow in 0..7) {
            for (dc in intArrayOf(-1, 1)) {
                val pc = c + dc
                if (pc in 0..7) {
                    val p = board[pawnRow * 8 + pc]
                    if (p != null && p.side == by && p.kind == Kind.PAWN) return true
                }
            }
        }
        for (d in KNIGHT_STEPS) {
            val nr = r + d[0]
            val nc = c + d[1]
            if (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null && p.side == by && p.kind == Kind.KNIGHT) return true
            }
        }
        for (d in KING_STEPS) {
            val nr = r + d[0]
            val nc = c + d[1]
            if (nr in 0..7 && nc in 0..7) {
                val p = board[nr * 8 + nc]
                if (p != null && p.side == by && p.kind == Kind.KING) return true
            }
        }
        for (d in ROOK_DIRS) {
            if (slideHits(r, c, d, by, Kind.ROOK)) return true
        }
        for (d in BISHOP_DIRS) {
            if (slideHits(r, c, d, by, Kind.BISHOP)) return true
        }
        return false
    }

    private fun slideHits(r: Int, c: Int, d: IntArray, by: Side, kind: Kind): Boolean {
        var nr = r + d[0]
        var nc = c + d[1]
        while (nr in 0..7 && nc in 0..7) {
            val p = board[nr * 8 + nc]
            if (p != null) {
                return p.side == by && (p.kind == kind || p.kind == Kind.QUEEN)
            }
            nr += d[0]
            nc += d[1]
        }
        return false
    }

    fun inCheck(side: Side): Boolean {
        val k = kingSquare(side)
        return k >= 0 && isAttacked(k, side.other)
    }

    /** Coups pseudo-légaux (sans vérifier que le roi reste à l'abri). */
    private fun pseudoMoves(from: Int): List<Move> {
        val p = board[from] ?: return emptyList()
        if (p.side != turn) return emptyList()
        val out = ArrayList<Move>()
        val r = from / 8
        val c = from % 8
        val opp = p.side.other

        when (p.kind) {
            Kind.PAWN -> {
                val dir = if (p.side == Side.WHITE) -1 else 1
                val startRow = if (p.side == Side.WHITE) 6 else 1
                val promoRow = if (p.side == Side.WHITE) 0 else 7
                val nr = r + dir
                if (nr in 0..7) {
                    if (board[nr * 8 + c] == null) {
                        addPawnMove(out, from, nr * 8 + c, nr == promoRow)
                        if (r == startRow && board[(r + 2 * dir) * 8 + c] == null) {
                            out.add(Move(from, (r + 2 * dir) * 8 + c))
                        }
                    }
                    for (dc in intArrayOf(-1, 1)) {
                        val nc = c + dc
                        if (nc !in 0..7) continue
                        val to = nr * 8 + nc
                        val target = board[to]
                        if ((target != null && target.side == opp) || (target == null && to == enPassant)) {
                            addPawnMove(out, from, to, nr == promoRow)
                        }
                    }
                }
            }
            Kind.KNIGHT -> stepMoves(out, from, r, c, KNIGHT_STEPS, p.side)
            Kind.KING -> {
                stepMoves(out, from, r, c, KING_STEPS, p.side)
                addCastling(out, from, p.side)
            }
            Kind.ROOK -> slideMoves(out, from, r, c, ROOK_DIRS, p.side)
            Kind.BISHOP -> slideMoves(out, from, r, c, BISHOP_DIRS, p.side)
            Kind.QUEEN -> {
                slideMoves(out, from, r, c, ROOK_DIRS, p.side)
                slideMoves(out, from, r, c, BISHOP_DIRS, p.side)
            }
        }
        return out
    }

    private fun addPawnMove(out: MutableList<Move>, from: Int, to: Int, promotes: Boolean) {
        if (promotes) {
            out.add(Move(from, to, Kind.QUEEN))
            out.add(Move(from, to, Kind.ROOK))
            out.add(Move(from, to, Kind.BISHOP))
            out.add(Move(from, to, Kind.KNIGHT))
        } else {
            out.add(Move(from, to))
        }
    }

    private fun stepMoves(out: MutableList<Move>, from: Int, r: Int, c: Int, steps: Array<IntArray>, side: Side) {
        for (d in steps) {
            val nr = r + d[0]
            val nc = c + d[1]
            if (nr !in 0..7 || nc !in 0..7) continue
            val target = board[nr * 8 + nc]
            if (target == null || target.side != side) out.add(Move(from, nr * 8 + nc))
        }
    }

    private fun slideMoves(out: MutableList<Move>, from: Int, r: Int, c: Int, dirs: Array<IntArray>, side: Side) {
        for (d in dirs) {
            var nr = r + d[0]
            var nc = c + d[1]
            while (nr in 0..7 && nc in 0..7) {
                val target = board[nr * 8 + nc]
                if (target == null) {
                    out.add(Move(from, nr * 8 + nc))
                } else {
                    if (target.side != side) out.add(Move(from, nr * 8 + nc))
                    break
                }
                nr += d[0]
                nc += d[1]
            }
        }
    }

    private fun addCastling(out: MutableList<Move>, from: Int, side: Side) {
        val home = if (side == Side.WHITE) 60 else 4
        if (from != home) return
        val opp = side.other
        if (isAttacked(home, opp)) return
        val kingBit = if (side == Side.WHITE) 1 else 4
        val queenBit = if (side == Side.WHITE) 2 else 8
        val rook = Piece(Kind.ROOK, side)

        if (castling and kingBit != 0 &&
            board[home + 1] == null && board[home + 2] == null &&
            board[home + 3] == rook &&
            !isAttacked(home + 1, opp) && !isAttacked(home + 2, opp)
        ) {
            out.add(Move(home, home + 2))
        }
        if (castling and queenBit != 0 &&
            board[home - 1] == null && board[home - 2] == null && board[home - 3] == null &&
            board[home - 4] == rook &&
            !isAttacked(home - 1, opp) && !isAttacked(home - 2, opp)
        ) {
            out.add(Move(home, home - 2))
        }
    }

    /** Coups légaux de la pièce posée sur [from] : un coup qui laisse le roi en échec est refusé. */
    fun legalMovesFrom(from: Int): List<Move> =
        pseudoMoves(from).filter { !applyMove(it).inCheck(turn) }

    fun hasAnyLegalMove(): Boolean {
        for (i in 0 until 64) {
            if (board[i]?.side == turn && legalMovesFrom(i).isNotEmpty()) return true
        }
        return false
    }

    fun applyMove(m: Move): Position {
        val nb = board.copyOf()
        val piece = nb[m.from]!!
        nb[m.from] = null
        var newEp = -1

        if (piece.kind == Kind.PAWN) {
            val isDiagonal = m.from % 8 != m.to % 8
            if (isDiagonal && board[m.to] == null && m.to == enPassant) {
                nb[(m.from / 8) * 8 + m.to % 8] = null
            }
            if (abs(m.to - m.from) == 16) newEp = (m.from + m.to) / 2
        }
        if (piece.kind == Kind.KING && abs(m.to - m.from) == 2) {
            if (m.to > m.from) {
                nb[m.to - 1] = nb[m.to + 1]
                nb[m.to + 1] = null
            } else {
                nb[m.to + 1] = nb[m.to - 2]
                nb[m.to - 2] = null
            }
        }
        nb[m.to] = if (m.promotion != null) Piece(m.promotion, piece.side) else piece

        val rights = castling and rightsMask(m.from) and rightsMask(m.to)
        return Position(nb, turn.other, rights, newEp)
    }

    private fun rightsMask(sq: Int): Int = when (sq) {
        60 -> 3.inv()
        63 -> 1.inv()
        56 -> 2.inv()
        4 -> 12.inv()
        7 -> 4.inv()
        0 -> 8.inv()
        else -> -1
    }

    private fun insufficientMaterial(): Boolean {
        var minors = 0
        for (p in board) {
            if (p == null || p.kind == Kind.KING) continue
            if (p.kind == Kind.BISHOP || p.kind == Kind.KNIGHT) minors++ else return false
        }
        return minors <= 1
    }

    /** État de la position seule ; pour une partie, voir [GameHistory.status]. */
    fun status(): Status {
        val check = inCheck(turn)
        if (!hasAnyLegalMove()) return if (check) Status.CHECKMATE else Status.STALEMATE
        if (insufficientMaterial()) return Status.INSUFFICIENT_MATERIAL
        return if (check) Status.CHECK else Status.ONGOING
    }

    companion object {
        private val KNIGHT_STEPS = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1),
        )
        private val KING_STEPS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 0), intArrayOf(-1, 1), intArrayOf(0, -1),
            intArrayOf(0, 1), intArrayOf(1, -1), intArrayOf(1, 0), intArrayOf(1, 1),
        )
        private val ROOK_DIRS = arrayOf(intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1))
        private val BISHOP_DIRS = arrayOf(intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1))

        fun initial(): Position {
            val b = arrayOfNulls<Piece>(64)
            val back = arrayOf(
                Kind.ROOK, Kind.KNIGHT, Kind.BISHOP, Kind.QUEEN,
                Kind.KING, Kind.BISHOP, Kind.KNIGHT, Kind.ROOK,
            )
            for (c in 0 until 8) {
                b[c] = Piece(back[c], Side.BLACK)
                b[8 + c] = Piece(Kind.PAWN, Side.BLACK)
                b[48 + c] = Piece(Kind.PAWN, Side.WHITE)
                b[56 + c] = Piece(back[c], Side.WHITE)
            }
            return Position(b, Side.WHITE, 15, -1)
        }
    }
}
