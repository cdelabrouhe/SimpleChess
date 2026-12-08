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

package com.echecs.deuxjoueurs

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

/** Icônes vectorielles des pièces, dessinées dans un carré de 100 x 100. */
class PieceShape(
    val paths: List<Path>,
    val details: DrawScope.(Color) -> Unit = {},
)

object PieceShapes {

    private fun poly(vararg pts: Float): Path = Path().apply {
        moveTo(pts[0], pts[1])
        var i = 2
        while (i < pts.size) {
            lineTo(pts[i], pts[i + 1])
            i += 2
        }
        close()
    }

    private fun roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float): Path =
        Path().apply { addRoundRect(RoundRect(l, t, r, b, rad, rad)) }

    private fun oval(l: Float, t: Float, r: Float, b: Float): Path =
        Path().apply { addOval(Rect(l, t, r, b)) }

    private fun ball(x: Float, y: Float, r: Float): Path = oval(x - r, y - r, x + r, y + r)

    private fun base(): Path = roundRect(22f, 79f, 78f, 90f, 4f)

    val all: Map<Kind, PieceShape> by lazy {
        mapOf(
            Kind.PAWN to PieceShape(
                listOf(
                    oval(38f, 15f, 62f, 39f),
                    roundRect(35f, 39f, 65f, 47f, 4f),
                    Path().apply {
                        moveTo(41f, 46f)
                        quadraticBezierTo(38f, 66f, 28f, 79f)
                        lineTo(72f, 79f)
                        quadraticBezierTo(62f, 66f, 59f, 46f)
                        close()
                    },
                    base(),
                ),
            ),
            Kind.ROOK to PieceShape(
                listOf(
                    poly(
                        26f, 14f, 38f, 14f, 38f, 21f, 44f, 21f, 44f, 14f, 56f, 14f, 56f, 21f,
                        62f, 21f, 62f, 14f, 74f, 14f, 74f, 36f, 66f, 43f, 66f, 70f, 74f, 79f,
                        26f, 79f, 34f, 70f, 34f, 43f, 26f, 36f,
                    ),
                    base(),
                ),
            ),
            Kind.BISHOP to PieceShape(
                listOf(
                    ball(50f, 13f, 6f),
                    Path().apply {
                        moveTo(50f, 20f)
                        cubicTo(68f, 31f, 69f, 47f, 58f, 57f)
                        lineTo(42f, 57f)
                        cubicTo(31f, 47f, 32f, 31f, 50f, 20f)
                        close()
                    },
                    roundRect(35f, 56f, 65f, 64f, 3f),
                    Path().apply {
                        moveTo(42f, 63f)
                        quadraticBezierTo(40f, 74f, 30f, 79f)
                        lineTo(70f, 79f)
                        quadraticBezierTo(60f, 74f, 58f, 63f)
                        close()
                    },
                    base(),
                ),
            ) { color ->
                drawLine(
                    color,
                    Offset(45f, 33f),
                    Offset(55f, 45f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            },
            Kind.KNIGHT to PieceShape(
                listOf(
                    Path().apply {
                        moveTo(26f, 80f)
                        cubicTo(26f, 64f, 36f, 58f, 44f, 48f)
                        lineTo(34f, 54f)
                        quadraticBezierTo(24f, 58f, 21f, 53f)
                        quadraticBezierTo(20f, 46f, 28f, 38f)
                        lineTo(40f, 26f)
                        lineTo(42f, 13f)
                        lineTo(52f, 22f)
                        cubicTo(68f, 26f, 76f, 50f, 74f, 80f)
                        close()
                    },
                    base(),
                ),
            ) { color ->
                drawCircle(color, radius = 2.8f, center = Offset(41f, 33f))
            },
            Kind.QUEEN to PieceShape(
                listOf(
                    poly(
                        30f, 79f, 24f, 34f, 35f, 56f, 37f, 26f, 44f, 54f, 50f, 22f, 56f, 54f,
                        63f, 26f, 65f, 56f, 76f, 34f, 70f, 79f,
                    ),
                    ball(24f, 31f, 5f),
                    ball(37f, 22f, 5f),
                    ball(50f, 18f, 5f),
                    ball(63f, 22f, 5f),
                    ball(76f, 31f, 5f),
                    base(),
                ),
            ),
            Kind.KING to PieceShape(
                listOf(
                    roundRect(46f, 5f, 54f, 30f, 2f),
                    roundRect(39f, 12f, 61f, 20f, 2f),
                    Path().apply {
                        moveTo(50f, 31f)
                        cubicTo(72f, 26f, 84f, 46f, 72f, 58f)
                        lineTo(68f, 79f)
                        lineTo(32f, 79f)
                        lineTo(28f, 58f)
                        cubicTo(16f, 46f, 28f, 26f, 50f, 31f)
                        close()
                    },
                    base(),
                ),
            ),
        )
    }
}

private val WhiteFill = Color(0xFFFFF8EC)
private val BlackFill = Color(0xFF2B2420)

/** Dessine une pièce dans la case dont le coin haut-gauche est [topLeft] (côté [cell]). */
fun DrawScope.drawPiece(piece: Piece, topLeft: Offset, cell: Float) {
    val shape = PieceShapes.all.getValue(piece.kind)
    val fill = if (piece.side == Side.WHITE) WhiteFill else BlackFill
    val line = if (piece.side == Side.WHITE) BlackFill else WhiteFill
    val size = cell * 0.98f
    val s = size / 100f
    val inset = (cell - size) / 2f
    withTransform({
        translate(topLeft.x + inset, topLeft.y + inset)
        scale(s, s, Offset.Zero)
    }) {
        val outline = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        shape.paths.forEach { drawPath(it, line, style = outline) }
        shape.paths.forEach { drawPath(it, fill) }
        shape.details(this, line)
    }
}
