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
 * Thème d'un exercice : sert de titre et de regroupement dans le sélecteur. [goalRes] est la
 * consigne affichée pendant la recherche du coup.
 */
enum class ExerciseTheme(@StringRes val labelRes: Int, @StringRes val goalRes: Int = R.string.exercises_find_move) {
    MATE_IN_1(R.string.theme_mate_in_1, R.string.exercises_find_mate),
    MATE_IN_2(R.string.theme_mate_in_2, R.string.exercises_find_mate),
    MATE_IN_3(R.string.theme_mate_in_3, R.string.exercises_find_mate),
    FORK(R.string.theme_fork),
    PIN(R.string.theme_pin),
    SKEWER(R.string.theme_skewer),
    DOUBLE_ATTACK(R.string.theme_double_attack),
    DISCOVERED_ATTACK(R.string.theme_discovered_attack),
    HANGING_PIECE(R.string.theme_hanging_piece),
    SACRIFICE(R.string.theme_sacrifice),
    KQ_VS_K(R.string.theme_kq_vs_k, R.string.exercises_find_fast_mate),
    KR_VS_K(R.string.theme_kr_vs_k, R.string.exercises_find_fast_mate),
    OPPOSITION(R.string.theme_opposition),
    PROMOTION(R.string.theme_promotion),
    ACTIVE_KING(R.string.theme_active_king),
}

/** Où en est l'exercice en cours. */
enum class ExerciseState {
    /** Le joueur cherche le bon coup. */
    PLAYING,

    /** Le dernier coup du joueur n'était pas le bon : la position n'a pas changé. */
    WRONG,

    /** Bon coup joué : l'adversaire va répondre avec le coup prévu par la solution. */
    REPLYING,

    /** Solution complète trouvée. */
    SOLVED,
}

/**
 * Un exercice : le joueur qui a le trait dans [fen] doit trouver la suite de [solutionUci].
 * Les coups de la solution alternent joueur / adversaire en notation UCI ("e2e4 e7e5 ..."), et
 * le dernier coup est toujours celui du joueur. Un coup qui donne échec et mat est toujours
 * accepté à la place du coup prévu (mat en 1 avec plusieurs solutions, par exemple).
 *
 * Les positions viennent de miniatures célèbres, de finales d'école, de positions tirées de
 * parties de Stockfish contre lui-même ou de positions générées. Chaque solution a été vérifiée :
 * par recherche exhaustive pour les mats (un seul premier coup gagne un mat en 2), avec Stockfish
 * pour le reste (coup unique, nettement meilleur que les autres).
 */
class Exercise(val theme: ExerciseTheme, val fen: String, solutionUci: String) {
    val moves: List<String> = solutionUci.split(' ')

    /** Camp du joueur : celui qui a le trait dans la position de départ. */
    val playerSide: Side get() = if (fen.split(' ')[1] == "w") Side.WHITE else Side.BLACK
}

/** Position à partir d'un FEN (les compteurs de demi-coups et de coups sont ignorés). */
fun positionFromFen(fen: String): Position {
    val parts = fen.split(" ")
    val board = arrayOfNulls<Piece>(64)
    var sq = 0
    for (ch in parts[0]) {
        when {
            ch == '/' -> {}
            ch.isDigit() -> sq += ch.digitToInt()
            else -> {
                val side = if (ch.isUpperCase()) Side.WHITE else Side.BLACK
                val kind = when (ch.lowercaseChar()) {
                    'k' -> Kind.KING
                    'q' -> Kind.QUEEN
                    'r' -> Kind.ROOK
                    'b' -> Kind.BISHOP
                    'n' -> Kind.KNIGHT
                    else -> Kind.PAWN
                }
                board[sq++] = Piece(kind, side)
            }
        }
    }
    val turn = if (parts[1] == "w") Side.WHITE else Side.BLACK
    var rights = 0
    if ('K' in parts[2]) rights = rights or 1
    if ('Q' in parts[2]) rights = rights or 2
    if ('k' in parts[2]) rights = rights or 4
    if ('q' in parts[2]) rights = rights or 8
    val ep = if (parts[3] == "-") -1 else (8 - parts[3][1].digitToInt()) * 8 + (parts[3][0] - 'a')
    return Position(board, turn, rights, ep)
}

/** Les exercices d'un thème, dans l'ordre du jeu d'exercices. */
fun exercisesOf(theme: ExerciseTheme): List<Exercise> = EXERCISES.filter { it.theme == theme }

/** Thèmes qui ont au moins un exercice, dans l'ordre de l'énumération. */
fun availableThemes(): List<ExerciseTheme> = ExerciseTheme.entries.filter { t -> EXERCISES.any { it.theme == t } }

/** Jeu d'exercices, regroupés par thème (l'ordre est celui de l'affichage). */
val EXERCISES: List<Exercise> = listOf(
    // Mat en 1
    Exercise(ExerciseTheme.MATE_IN_1, "6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1", "a1a8"),
    Exercise(ExerciseTheme.MATE_IN_1, "3r2k1/5ppp/8/8/8/8/1B3PPP/3R2K1 w - - 0 1", "d1d8"),
    Exercise(ExerciseTheme.MATE_IN_1, "6k1/5ppp/8/8/8/8/1Q3PPP/6K1 w - - 0 1", "b2b8"),
    Exercise(ExerciseTheme.MATE_IN_1, "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1", "g1g7"),
    Exercise(ExerciseTheme.MATE_IN_1, "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "g5f7"),
    Exercise(ExerciseTheme.MATE_IN_1, "7k/R7/8/8/8/8/1R6/4K3 w - - 0 1", "b2b8"),
    Exercise(ExerciseTheme.MATE_IN_1, "4k3/R7/4K3/8/8/8/8/8 w - - 0 1", "a7a8"),
    Exercise(ExerciseTheme.MATE_IN_1, "rn1q1bnr/ppp1kB1p/3p2p1/4N3/4P3/2N5/PPPP1PPP/R1BbK2R w KQ - 1 7", "c3d5"),
    Exercise(ExerciseTheme.MATE_IN_1, "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7"),
    Exercise(ExerciseTheme.MATE_IN_1, "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 2", "d8h4"),
    Exercise(ExerciseTheme.MATE_IN_1, "r1b1kbnr/pppp1Npp/8/8/3nq3/8/PPPPBP1P/RNBQKR2 b Qkq - 1 7", "d4f3"),
    Exercise(ExerciseTheme.MATE_IN_1, "r1bqkb1r/pp1npppp/2p2n2/8/3PN3/8/PPP1QPPP/R1B1KBNR w KQkq - 3 6", "e4d6"),
    Exercise(ExerciseTheme.MATE_IN_1, "r1b1k1nr/pppp1ppp/2n5/4P3/8/2Q2N2/PqP1PPPP/RN2KB1R b KQkq - 0 8", "b2c1"),
    Exercise(ExerciseTheme.MATE_IN_1, "7K/8/6k1/8/8/8/8/1q6 b - - 0 1", "b1b8"),
    Exercise(ExerciseTheme.MATE_IN_1, "1r4r1/4k3/p1K3p1/6n1/7p/1b4b1/6N1/8 b - - 1 36", "g8c8"),
    Exercise(ExerciseTheme.MATE_IN_1, "4k3/n5r1/8/N4p2/P3P3/1P5b/q7/7K b - - 1 39", "a2g2"),
    Exercise(ExerciseTheme.MATE_IN_1, "8/7r/5Q1n/8/P1p1k3/7p/2KR4/1N4R1 w - - 2 44", "g1e1"),
    Exercise(ExerciseTheme.MATE_IN_1, "2N1k2n/8/1p6/3P2p1/5q2/8/r2N4/4KB2 b - - 1 37", "f4d2"),
    Exercise(ExerciseTheme.MATE_IN_1, "3k4/3r3P/5Pp1/3p4/1Q1P4/7p/2K5/B5R1 w - - 0 37", "b4b8"),
    Exercise(ExerciseTheme.MATE_IN_1, "4Q3/2p5/1p1k3B/4p2K/2p1P1p1/8/2r2P2/8 w - - 0 34", "h6f8"),
    Exercise(ExerciseTheme.MATE_IN_1, "7Q/6R1/3pp3/4Pk2/2pr4/8/r1P3K1/4R3 w - - 7 41", "h8f8"),
    Exercise(ExerciseTheme.MATE_IN_1, "1k6/1p1B4/1B6/1b2b2Q/8/P1P1p3/8/R3K1N1 w - - 0 32", "h5e8"),
    Exercise(ExerciseTheme.MATE_IN_1, "6n1/3b4/2kb4/r7/P1NP4/3P1q2/P7/R5K1 b - - 0 39", "a5g5"),
    Exercise(ExerciseTheme.MATE_IN_1, "3Q4/Pk6/8/P3P1pr/2p4p/2P1P3/R7/1N2R2K w - - 3 35", "a7a8q"),
    Exercise(ExerciseTheme.MATE_IN_1, "1r3b2/2p5/5P1k/1p4Np/3P3p/Np1B1K2/8/B7 w - - 2 35", "g5f7"),
    Exercise(ExerciseTheme.MATE_IN_1, "6k1/2Q5/Pp1pN3/3p4/P7/4ppp1/P7/1R1K1B2 w - - 0 37", "c7g7"),
    Exercise(ExerciseTheme.MATE_IN_1, "1n2Q3/7k/7p/p2p1R1P/p5P1/P2P4/8/2B2KN1 w - - 1 44", "f5f7"),
    Exercise(ExerciseTheme.MATE_IN_1, "2r5/6R1/np6/1N2Q3/2p3P1/B1P4k/P2P1P2/1R2K3 w - - 2 31", "e5g3"),
    Exercise(ExerciseTheme.MATE_IN_1, "2b4k/8/n3p3/pN6/1P5q/P1PP4/3K1P2/R1B4r b - - 0 25", "h4f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "1nb1k3/r7/Q2r1n2/8/4pP2/4K2p/1PP4P/1N1q4 b - - 1 33", "d1f3"),
    Exercise(ExerciseTheme.MATE_IN_1, "5b2/3k2r1/p2p1R2/4p3/1Pp5/P2q4/3P1P2/R1B1K3 b - - 3 34", "g7g1"),
    Exercise(ExerciseTheme.MATE_IN_1, "5bkr/8/7n/P2p1p2/2B2P2/3RBKp1/q5P1/6r1 b - - 1 37", "a2g2"),
    Exercise(ExerciseTheme.MATE_IN_1, "2b4k/8/n3p3/pN6/8/2PP4/PP1K1P2/R1B3qr b - - 0 23", "g1f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "8/2r5/p1P3k1/3P2b1/P5b1/1NP1pq1P/7K/3R3R b - - 1 33", "f3f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "6rr/p2k3P/5p2/3p4/7K/B5R1/n2PP3/1N3BNn b - - 2 28", "h8h7"),
    Exercise(ExerciseTheme.MATE_IN_1, "3qk1nR/8/2pp4/4pp1b/4P3/2P5/1B1P4/NN2KB2 b - - 0 21", "d8h4"),
    Exercise(ExerciseTheme.MATE_IN_1, "rn2k3/p7/1p2p3/3N4/5q2/b2P1P2/P3B2r/3K1RN1 b - - 0 32", "f4c1"),
    Exercise(ExerciseTheme.MATE_IN_1, "2bk3r/1pb5/8/1q3n1P/1P4nR/2P3P1/r5R1/3K2N1 b - - 2 35", "b5f1"),
    Exercise(ExerciseTheme.MATE_IN_1, "rk6/p6Q/B6p/P6P/2p2N2/P4K2/6P1/R1Bn1R2 w - - 0 31", "h7b7"),
    Exercise(ExerciseTheme.MATE_IN_1, "4k1nr/3n4/2R1Kp2/1r5p/3P1P2/1P4p1/4P1P1/5BN1 w k - 0 26", "c6c8"),
    Exercise(ExerciseTheme.MATE_IN_1, "rn1k4/1b4Q1/5P2/2p3p1/2PP2p1/qp3N2/R4B2/5K1R w - - 3 30", "h1h8"),
    Exercise(ExerciseTheme.MATE_IN_1, "1n6/1b2n3/2ppNk2/1p3p2/1N3PPR/3P4/6q1/r1B1K3 b - - 3 34", "a1c1"),
    Exercise(ExerciseTheme.MATE_IN_1, "1Rb1kr2/r6R/B2p4/P2p4/3P2P1/1p6/1P2N1P1/1K4b1 w - - 1 29", "b8c8"),
    Exercise(ExerciseTheme.MATE_IN_1, "2b1r1k1/1p1p4/2p1p1q1/P3n1B1/1P6/2P5/3r4/RNK3N1 b - - 6 36", "g6c2"),
    Exercise(ExerciseTheme.MATE_IN_1, "5r2/p2p4/3qkP2/2b3p1/PBb3Pn/P6P/8/RN5K b - - 0 37", "c4d5"),
    Exercise(ExerciseTheme.MATE_IN_1, "2b1k3/2P4p/n6n/4pP2/P5rP/b7/P4P2/RK4NR b - - 1 22", "c8f5"),
    Exercise(ExerciseTheme.MATE_IN_1, "r4k2/2q2r2/2p4p/5NbR/6B1/1p3KP1/PQ3B2/4R1N1 w - - 3 34", "b2h8"),
    Exercise(ExerciseTheme.MATE_IN_1, "5bn1/1r1n4/3p1P1k/8/3PP3/rp3QNN/2P3KP/3R3R w - - 6 30", "f3h5"),
    Exercise(ExerciseTheme.MATE_IN_1, "Q3q1k1/3p1n1R/B3p3/n1pP2N1/1p2PK2/6P1/1P3P2/3R4 w - - 1 29", "a8e8"),
    Exercise(ExerciseTheme.MATE_IN_1, "r2k3r/1b5R/4Qp2/2p2P2/7p/p2P4/P1P1PK1P/b4B2 w - - 0 37", "e6d7"),
    Exercise(ExerciseTheme.MATE_IN_1, "8/2p1kq2/3R4/p1pPp1p1/2p3b1/6P1/Pr3P2/RN2K1N1 b - - 2 27", "f7f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "2bk4/r1p5/1pnp3B/5P2/Pp6/1B1P1N2/2PK1Nq1/r7 b - - 3 33", "g2f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "r7/3p1kq1/2n3pn/R1pP4/P1p1PP2/6P1/2P4r/2K3N1 b - - 0 25", "g7a1"),
    Exercise(ExerciseTheme.MATE_IN_1, "4kb2/5p1r/2n5/1B2n1B1/1p2P2p/P1P4P/4K2P/RN1R4 w - - 2 24", "d1d8"),
    Exercise(ExerciseTheme.MATE_IN_1, "r2r4/p5k1/nPp3P1/8/1P1b4/2P5/2RB1P1q/1N1QKB2 b - - 0 28", "h2f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "4kbr1/2pb3R/2Nppp2/8/2PnNnP1/4p3/8/r1Q2K2 b - - 0 29", "a1c1"),
    Exercise(ExerciseTheme.MATE_IN_1, "r5n1/pp3k1r/8/2b1PP2/2P3b1/1PBn4/P3N3/RN3K2 b - - 2 28", "g4h3"),
    Exercise(ExerciseTheme.MATE_IN_1, "r3kr2/1p3pR1/2n5/p1P5/5n1p/B4q2/P1PN3P/R3K3 b q - 4 21", "f3e2"),
    Exercise(ExerciseTheme.MATE_IN_1, "rn1Bkr2/1p2bp1p/7n/8/4Q3/pp2PPp1/2P5/3RKb2 w - - 4 25", "e4e7"),
    Exercise(ExerciseTheme.MATE_IN_1, "rk3B2/p1R1Q1r1/1p6/1P3p1p/6nP/N4P1R/2P1K3/5BN1 w - - 2 27", "e7d8"),
    Exercise(ExerciseTheme.MATE_IN_1, "r3kb2/n3p1p1/5p2/p1P2b2/pRPq2N1/6P1/3BK3/4QB2 b q - 2 20", "f5g4"),
    Exercise(ExerciseTheme.MATE_IN_1, "rnbq4/3p4/p7/7r/1ppPpN1k/P7/P1P1K3/R4BR1 w - - 0 23", "f4g6"),
    Exercise(ExerciseTheme.MATE_IN_1, "rR6/4k3/p2N4/Q1p1p2p/2P1bp1p/1P1P3B/5P2/RN1K4 w - - 3 31", "a5d8"),
    Exercise(ExerciseTheme.MATE_IN_1, "1r1k4/5pb1/n4n1r/p4B1p/p3N3/2P4N/4PP2/1qR1K2R b K - 0 28", "b1c1"),
    Exercise(ExerciseTheme.MATE_IN_1, "5bnr/2N1pkp1/3p1pn1/p7/2P4P/P6N/3KP3/R1B2Q2 w - - 3 26", "h3g5"),
    Exercise(ExerciseTheme.MATE_IN_1, "B1b1kqQ1/r2p4/8/p1B2pp1/2P3Pp/1P1P4/4K2b/6NR w - - 0 29", "g8f8"),
    Exercise(ExerciseTheme.MATE_IN_1, "5bn1/1p2k2r/3p3p/r2P1pP1/2PK1P2/1RN3P1/4b3/5nNR b - - 1 27", "f8g7"),
    Exercise(ExerciseTheme.MATE_IN_1, "rk1q2n1/pp5R/2p3p1/3QP2r/3P2P1/1pN1P3/PB2K3/R7 w - - 3 28", "d5d8"),
    Exercise(ExerciseTheme.MATE_IN_1, "rnb5/5pp1/p3pk2/2pp1n1Q/pB3PB1/2PP4/3K4/3R2NR w - - 1 28", "h5g5"),
    Exercise(ExerciseTheme.MATE_IN_1, "r1b2k2/p1Q2p2/6Br/1pp4p/P7/NPN1n3/5P1b/R1B1K2R w K - 0 21", "c7f7"),
    Exercise(ExerciseTheme.MATE_IN_1, "1nb3nr/r2B4/2p5/1pP1k1p1/7p/1P2B2N/1RK3pP/1N1Q3R w - - 1 24", "d1d4"),
    Exercise(ExerciseTheme.MATE_IN_1, "1n3k1b/3b1B2/1pp3p1/1p1P4/3P3B/1P2P1P1/4rP1r/R4KNR b - - 2 21", "h2f2"),
    Exercise(ExerciseTheme.MATE_IN_1, "2bq2n1/n4p2/3b4/1pP2B2/5Pp1/P3P1pk/3P3r/R1BQ1KR1 w - - 0 25", "d1g4"),
    Exercise(ExerciseTheme.MATE_IN_1, "r1b1k2r/1R1p2bp/3p4/1n3P2/1p1P2p1/3Bn2P/3q2P1/1K4NR b kq - 0 28", "b5c3"),
    // Mat en 2
    Exercise(ExerciseTheme.MATE_IN_2, "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w k - 0 16", "b3b8 d7b8 d1d8"),
    Exercise(ExerciseTheme.MATE_IN_2, "r1b2k1r/p1b1nppp/2p5/2B1p2P/Pp4Pq/1NPR4/5P2/R2QK1N1 w Q - 2 17", "d3d8 c7d8 d1d8"),
    Exercise(ExerciseTheme.MATE_IN_2, "3K4/rpp3k1/3Q4/8/1p6/8/1R6/8 w - - 0 1", "b2g2 g7h7 d6h2"),
    Exercise(ExerciseTheme.MATE_IN_2, "8/p7/2p2p2/2P4p/P2p2RK/7Q/4k3/8 w - - 0 1", "g4g2 e2f1 h3h1"),
    Exercise(ExerciseTheme.MATE_IN_2, "8/1pR5/3p4/B7/6Rp/7k/8/5K2 w - - 0 1", "g4g2 b7b6 c7c3"),
    Exercise(ExerciseTheme.MATE_IN_2, "5k1K/p1Q4p/pB6/8/6r1/8/5P2/8 w - - 0 1", "b6c5 f8e8 c7e7"),
    Exercise(ExerciseTheme.MATE_IN_2, "1R1Q4/2b1p3/k1p4p/1p4p1/8/8/8/7K w - - 0 1", "d8c7 b5b4 c7b6"),
    Exercise(ExerciseTheme.MATE_IN_2, "k7/8/5Q2/1p6/2p4B/8/K7/8 w - - 0 1", "f6a6 a8b8 h4g3"),
    Exercise(ExerciseTheme.MATE_IN_2, "1k6/6p1/1K2p3/4P2n/8/8/7Q/8 w - - 0 1", "h2h5 b8c8 h5e8"),
    Exercise(ExerciseTheme.MATE_IN_2, "4R3/6p1/8/3B2P1/1p3r1p/3P1K1k/8/5R2 w - - 0 1", "f3f4 h3h2 f1h1"),
    Exercise(ExerciseTheme.MATE_IN_2, "R2R4/6p1/8/1p6/8/K7/P7/2k5 w - - 0 1", "a8c8 c1b1 d8d1"),
    Exercise(ExerciseTheme.MATE_IN_2, "3R4/1K6/6p1/kp1R4/3p2p1/4P3/3nB3/8 w - - 0 1", "d5b5 a5a4 d8a8"),
    Exercise(ExerciseTheme.MATE_IN_2, "5B2/1r3p2/2PP2k1/8/8/6q1/4K3/8 b - - 0 38", "b7b2 e2f1 g3f2"),
    Exercise(ExerciseTheme.MATE_IN_2, "5b1r/8/1p4kP/8/R3K3/Pq5B/4p3/8 b - - 1 37", "e2e1q e4f4 b3g3"),
    Exercise(ExerciseTheme.MATE_IN_2, "7r/2N4p/8/1R2Pn1P/2k2B2/8/3K4/1N5R w - - 8 42", "h1c1 c4d4 b5b4"),
    Exercise(ExerciseTheme.MATE_IN_2, "B1b2b1r/2k4p/7P/8/q7/4P1KP/2r5/6R1 b - - 0 37", "f8d6 g3f3 h8f8"),
    Exercise(ExerciseTheme.MATE_IN_2, "r4q2/5rk1/p7/3p1pK1/P2P4/6P1/7n/1b6 b - - 2 34", "f8d6 g3g4 d6h6"),
    Exercise(ExerciseTheme.MATE_IN_2, "B3k3/8/2PP3R/p4pP1/P4B2/1K6/1N2N3/8 w - - 5 43", "h6f6 e8d8 f6f8"),
    Exercise(ExerciseTheme.MATE_IN_2, "4r2k/8/P3Qb2/2p1p3/7p/N2B4/2KR1R2/8 w - - 1 43", "e6f6 h8g8 f2g2"),
    Exercise(ExerciseTheme.MATE_IN_2, "r5k1/1P6/1n6/7p/p1PBPR2/b7/7R/6K1 w - - 5 40", "h2h5 b6c4 h5h8"),
    Exercise(ExerciseTheme.MATE_IN_2, "b4k2/6p1/7r/p1P4P/P3P3/2BK1p1N/7q/8 b - - 1 31", "h2e2 d3d4 e2e4"),
    Exercise(ExerciseTheme.MATE_IN_2, "r5n1/nq6/p2k1B2/8/1b2r3/p2K4/P1P5/4R3 b - - 1 30", "b7d5 f6d4 d5d4"),
    Exercise(ExerciseTheme.MATE_IN_2, "4k3/1b6/5B1n/1p6/r1p1P3/4KB2/5P2/R2R2N1 w - - 0 33", "f3h5 h6f7 d1d8"),
    Exercise(ExerciseTheme.MATE_IN_2, "6R1/2kP4/n7/1P1p4/7r/bPP1BP2/4P3/4K3 w - - 2 39", "d7d8q c7b7 d8b6"),
    Exercise(ExerciseTheme.MATE_IN_2, "7B/1pp5/3k4/2bP3p/2p5/1r2Pp2/R5q1/2K5 b - - 5 35", "c5e3 c1d1 b3b1"),
    Exercise(ExerciseTheme.MATE_IN_2, "Q5nr/2k5/5p2/3p4/1R6/3P1PNB/1P6/1N2K3 w - - 1 34", "a8b8 c7c6 b8b6"),
    Exercise(ExerciseTheme.MATE_IN_2, "4k2r/5r2/2p5/pP2n3/3qP2P/7P/4K2R/6N1 b - - 0 30", "d4d3 e2e1 f7f1"),
    Exercise(ExerciseTheme.MATE_IN_2, "1r5k/2p4B/5p2/3pq3/3p2bp/5P2/2P4n/2K4R b - - 2 33", "e5e3 c1d1 g4f3"),
    Exercise(ExerciseTheme.MATE_IN_2, "r7/2pk3p/2b5/4P3/1p1b1P2/1P1P3P/8/q1B2K2 b - - 2 28", "a1c1 f1e2 a8a2"),
    Exercise(ExerciseTheme.MATE_IN_2, "1n6/2kb4/7n/3p3P/8/1QP2P2/P3B2b/1RB1K3 w - - 1 32", "b3b8 c7c6 b8b6"),
    Exercise(ExerciseTheme.MATE_IN_2, "1Bb5/3pk3/8/p3P1p1/5Q2/5NK1/2P1P3/R4B1R w - - 1 35", "f4f6 e7e8 h1h8"),
    Exercise(ExerciseTheme.MATE_IN_2, "1q3k2/3pR3/r5nr/8/1n5B/1P1P3P/2P5/2Q2K2 w - - 7 28", "c1h6 f8g8 h6g7"),
    Exercise(ExerciseTheme.MATE_IN_2, "r7/3bnk1r/3P3P/1p3p2/1n3P2/8/1K1N3R/6q1 b - - 3 33", "g1a1 b2b3 a1a3"),
    Exercise(ExerciseTheme.MATE_IN_2, "r1Rn1Bnr/1k6/8/pP4P1/4P1Q1/8/5K2/5B1R w - - 1 33", "g4d7 b7b6 d7c7"),
    Exercise(ExerciseTheme.MATE_IN_2, "2r1k2r/P3p3/3P4/5n2/4Pbq1/3B4/8/RNB1K3 b - - 0 32", "c8c1 e1f2 h8h2"),
    Exercise(ExerciseTheme.MATE_IN_2, "rnn3r1/p7/2Q1P3/2P2k1p/1P6/8/3b4/BR1B1K2 w - - 3 37", "c6d5 f5f4 d5e5"),
    Exercise(ExerciseTheme.MATE_IN_2, "8/p2k4/P2bN2r/1p3Q2/3RP3/1K5R/1P6/2Bn2N1 w - - 2 34", "f5f7 d7c6 f7b7"),
    Exercise(ExerciseTheme.MATE_IN_2, "2k1n1r1/8/N2Bp2n/2P2p2/7p/3B4/4PP1N/1R2K3 w - - 3 41", "b1b8 c8d7 d3b5"),
    Exercise(ExerciseTheme.MATE_IN_2, "5r2/5pR1/5P2/2P4k/rB1pP3/p4K2/PP6/R5N1 w - - 0 28", "g1e2 a3b2 a1h1"),
    Exercise(ExerciseTheme.MATE_IN_2, "k7/4p2r/3N1n1p/2P1p3/4P2B/5Pbq/1P6/1R4K1 b - - 1 31", "h3h2 g1f1 h2f2"),
    Exercise(ExerciseTheme.MATE_IN_2, "r5r1/pp3k2/3R3p/B4b2/2p4Q/7p/P1P1K2P/5R2 w - - 0 41", "f1f5 f7e8 h4e4"),
    Exercise(ExerciseTheme.MATE_IN_2, "r5n1/1q1b4/8/p3pk2/N2p2pr/P3bN2/2K5/2B2B2 b - - 1 30", "d7a4 c2d3 b7a6"),
    Exercise(ExerciseTheme.MATE_IN_2, "r1k2b1r/5q2/8/6p1/1n1Pb1PP/P4N2/1P4K1/RN5R b - - 0 31", "f7f3 g2h2 f3g2"),
    Exercise(ExerciseTheme.MATE_IN_2, "2r1k1nr/5p1p/2p3N1/p1b1p3/5B2/2n4q/2PK3R/3R4 b k - 3 27", "c8d8 d2c1 c5a3"),
    Exercise(ExerciseTheme.MATE_IN_2, "r3kr2/2p2p2/b6P/p6q/P1P1P3/8/1P2p2P/3RK2R b q - 3 33", "e2d1q e1f2 h5f3"),
    Exercise(ExerciseTheme.MATE_IN_2, "rk6/3b4/5B2/pp2N3/4P1PP/b1p5/1RK2P2/q4B1R b - - 0 27", "a1b2 c2d3 b2d2"),
    Exercise(ExerciseTheme.MATE_IN_2, "4kB2/2p4p/1p6/p3Pp2/Pn1P3P/6p1/6q1/R2K1NR1 b - - 0 30", "g2c2 d1e1 b4d3"),
    Exercise(ExerciseTheme.MATE_IN_2, "2bkN3/3p3R/4p1P1/p4p2/PnpPQB2/2P1P3/6B1/2K5 w - - 4 35", "f4g5 d8e8 h7h8"),
    Exercise(ExerciseTheme.MATE_IN_2, "1nqk4/3p4/4pb1n/1B5P/pP3P2/r2P1PP1/R7/4K2R b - - 0 26", "c8c1 e1e2 a3a2"),
    Exercise(ExerciseTheme.MATE_IN_2, "3k3r/4p1b1/rppp4/5bPp/6p1/2N1K1PR/2B5/2R2q2 b - - 5 34", "f1f3 e3d2 g7c3"),
    Exercise(ExerciseTheme.MATE_IN_2, "4k2r/r1n4p/3p4/1b4B1/3Pn1P1/1pP2P2/4P3/R3KB1R b k - 1 28", "a7a1 g5c1 a1c1"),
    Exercise(ExerciseTheme.MATE_IN_2, "8/p2k1p2/P1pbN2r/1p5Q/3RP3/1K5R/1P3n2/2B2BN1 w - - 0 30", "h5f7 d7c8 f7b7"),
    Exercise(ExerciseTheme.MATE_IN_2, "rn1q2nb/2p1p3/1p2k3/p3pp2/P3P3/1P6/N5r1/4K1NR b K - 1 24", "d8d2 e1f1 d2f2"),
    Exercise(ExerciseTheme.MATE_IN_2, "1nbq4/1p2n1Q1/1rp5/6pr/4kpPP/8/P4P2/1R2K1NR b K - 2 24", "b6b1 e1e2 d8d1"),
    Exercise(ExerciseTheme.MATE_IN_2, "4k1r1/5p1P/2bRp3/2p3p1/7P/B1p1P3/P1KN1P2/1r4NR w - - 3 26", "h7g8q e8e7 g8d8"),
    Exercise(ExerciseTheme.MATE_IN_2, "rq2r3/8/p7/1pNQP2k/1PP1Pp2/P2B1P2/8/1RB1K1R1 w - - 2 35", "d5f7 h5h4 f7h7"),
    Exercise(ExerciseTheme.MATE_IN_2, "2r2qn1/2n1p1b1/p2p2b1/3Pk3/1PP5/1P6/2Q1P3/1R2KR1N w - - 2 31", "c2c3 e5e4 h1g3"),
    Exercise(ExerciseTheme.MATE_IN_2, "r1bBkb2/n7/pn2p1p1/5p2/P2Pq3/R6N/1pPK1P2/8 b - - 3 25", "b2b1q a3d3 b1e1"),
    Exercise(ExerciseTheme.MATE_IN_2, "5Bnr/6p1/4k1qp/pQ1p4/6P1/2N4K/P1PP3P/3R1r1R b - - 1 23", "f1f3 h3h4 g6g5"),
    Exercise(ExerciseTheme.MATE_IN_2, "rnQ5/4pkbB/7p/p1p1p3/4p1p1/1P2P3/2PKN2P/2B4R w - - 0 24", "h1f1 g7f6 c8g8"),
    Exercise(ExerciseTheme.MATE_IN_2, "rNb3nr/bp5k/1B3P1p/1B6/p6P/2P5/p4PP1/RN1K4 w - - 0 22", "b5d3 c8f5 d3f5"),
    Exercise(ExerciseTheme.MATE_IN_2, "rNQ5/1b3kpr/p1p4n/nN6/5P2/2P1P2B/1P1R4/R1BK4 w - - 3 23", "c8e6 f7f8 b8d7"),
    Exercise(ExerciseTheme.MATE_IN_2, "rn1q1k2/pb1p2p1/2pb4/1p1Bp3/2P1P1p1/3K4/P6R/R1B5 w - - 0 21", "h2h8 f8e7 c1g5"),
    Exercise(ExerciseTheme.MATE_IN_2, "rn2kbr1/8/1N1Ppppp/P4q2/P7/2p1PP1P/4K3/R4R2 b q - 0 26", "f5c2 e2e1 c2d2"),
    Exercise(ExerciseTheme.MATE_IN_2, "r2r4/1p1n2pp/p4p2/1PpB1b2/P2N2k1/8/6Pb/R1B1K2R w KQ - 2 25", "d5f3 g4g3 d4f5"),
    Exercise(ExerciseTheme.MATE_IN_2, "2b1kb2/1p1p2p1/1B5n/q3P2r/1PP4P/3P4/r5P1/3K1BNR b - - 0 21", "a5a4 d1c1 a4c2"),
    Exercise(ExerciseTheme.MATE_IN_2, "6R1/1rp2k2/6p1/pPq1p3/3NP3/bK1PB1P1/2PN1P2/4QB2 b - - 2 27", "c5b4 b3a2 b4b2"),
    Exercise(ExerciseTheme.MATE_IN_2, "1n2kr2/5ppp/4b3/3pB3/3PnP2/4P1P1/r1P3q1/1NQ1K1N1 b - - 0 20", "g2f2 e1d1 f2f1"),
    Exercise(ExerciseTheme.MATE_IN_2, "rnb1k3/2pp1pB1/8/R3p1Np/8/N2P4/1PPKPn1P/5B1R w q - 0 17", "a5e5 e8d8 g5f7"),
    Exercise(ExerciseTheme.MATE_IN_2, "1r2kb1r/p3pp1p/Bp5n/3K4/2P2B2/P5p1/RPq2PP1/6N1 b k - 2 22", "c2d3 d5e5 h6g4"),
    Exercise(ExerciseTheme.MATE_IN_2, "4kb1r/p1Q4p/1p1p1n2/3P4/1P2P3/B4K2/P2q1PPP/R4B1R w - - 6 22", "f1b5 f6d7 c7d7"),
    Exercise(ExerciseTheme.MATE_IN_2, "1n2kbn1/4p3/1p6/p5p1/R1P3qr/1P2pb1p/3P3P/1NB2K1R b - - 2 20", "g4g2 f1e1 g2h1"),
    // Mat en 3
    Exercise(ExerciseTheme.MATE_IN_3, "8/6p1/2K5/2Q2p2/p4pp1/1k1r4/8/7R w - - 0 1", "h1b1 b3a2 c5c2 a2a3 c2b2"),
    Exercise(ExerciseTheme.MATE_IN_3, "8/2k5/1R6/5p2/3p3p/8/8/3Q1K2 w - - 0 1", "d1d4 c7c8 d4d6 h4h3 b6b8"),
    Exercise(ExerciseTheme.MATE_IN_3, "K7/p1p1NR2/1p6/pp2B3/8/8/8/6k1 w - - 0 1", "e7d5 b5b4 d5e3 b4b3 f7f1"),
    Exercise(ExerciseTheme.MATE_IN_3, "8/8/2p5/7p/5K2/4Q3/Bk6/8 w - - 0 1", "e3b3 b2c1 f4e3 c6c5 b3b1"),
    Exercise(ExerciseTheme.MATE_IN_3, "8/3p4/4pp1Q/1K6/1p6/4R3/2b3k1/8 w - - 0 1", "h6h3 g2g1 h3g3 g1f1 e3e1"),
    Exercise(ExerciseTheme.MATE_IN_3, "1K6/6pp/6p1/k2p4/p7/4Q3/8/8 w - - 0 1", "e3c5 a5a6 b8c7 h7h6 c5b6"),
    Exercise(ExerciseTheme.MATE_IN_3, "2Q1n3/1p6/1p6/p7/5N2/4K3/8/k7 w - - 0 1", "c8c3 a1a2 f4d3 a2b1 c3b2"),
    Exercise(ExerciseTheme.MATE_IN_3, "3R4/7k/1p6/p7/8/8/7K/1RB5 w - - 0 1", "b1b6 h7g7 d8d7 g7g8 b6b8"),
    Exercise(ExerciseTheme.MATE_IN_3, "7B/2p5/8/6p1/p3pp2/6Q1/7K/5k2 w - - 0 1", "g3g2 f1e1 h8c3 e1d1 g2d2"),
    Exercise(ExerciseTheme.MATE_IN_3, "8/KNk5/5prp/p7/p3Q3/8/8/8 w - - 0 1", "e4e7 c7c6 e7d6 c6b5 d6c5"),
    Exercise(ExerciseTheme.MATE_IN_3, "8/8/4Pk2/5p2/3P1Pn1/8/r2rN3/6K1 b - - 5 37", "d2e2 g1f1 e2f2 f1e1 a2a1"),
    Exercise(ExerciseTheme.MATE_IN_3, "4k2r/4np2/3R4/8/6B1/6b1/2q1p1K1/7Q w k - 0 33", "h1h8 e7g8 h8g8 e8e7 g8d8"),
    Exercise(ExerciseTheme.MATE_IN_3, "1R6/8/5k2/P2P1p2/5p2/N1P4Q/P1K5/8 w - - 3 36", "h3h6 f6f7 b8b7 f7g8 h6g7"),
    Exercise(ExerciseTheme.MATE_IN_3, "4k3/8/b5PN/p1p3B1/2P5/8/P4K2/1R6 w - - 5 39", "b1d1 e8f8 d1d8 f8g7 d8g8"),
    Exercise(ExerciseTheme.MATE_IN_3, "8/B1kP4/8/5P2/2p2p2/N1PR4/2K4N/4r3 w - - 0 37", "d7d8q c7b7 d3d7 b7c6 d7c7"),
    Exercise(ExerciseTheme.MATE_IN_3, "3k4/rb2bP2/8/p7/3P4/7r/P2pR3/5K2 b - - 0 38", "d2d1q e2e1 d1f3 f1g1 f3g2"),
    Exercise(ExerciseTheme.MATE_IN_3, "r7/N1k1np1b/8/P1n5/P3p1q1/3P4/2K5/b7 b - - 0 39", "g4e2 c2c1 e2e1 c1c2 e4d3"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n6/q5k1/8/p7/PBP1Bp2/4PP2/3PK3/R3Q3 w - - 2 39", "e1g1 g7h8 b4c3 a7g7 g1g7"),
    Exercise(ExerciseTheme.MATE_IN_3, "4R3/1P1kb3/1p6/2p2K1p/p1P4P/P2P4/8/5BR1 w - - 2 39", "b7b8q d7c6 e8c8 c6d7 b8c7"),
    Exercise(ExerciseTheme.MATE_IN_3, "3qkb2/1p2n1p1/1N2P3/1P4R1/1R3P2/8/3B3r/6K1 b - - 0 39", "d8d2 b4b2 d2b2 b6c8 b2f2"),
    Exercise(ExerciseTheme.MATE_IN_3, "r1b1k3/5p2/p6p/3p4/1p2q3/P2B4/5P1p/R2K4 b q - 1 31", "e4d3 d1c1 d3e2 a3b4 h2h1q"),
    Exercise(ExerciseTheme.MATE_IN_3, "2r5/6R1/np6/1N5Q/2p3P1/B1P5/P2P1Pk1/1R2K3 w - - 4 32", "h5d5 g2g1 e1e2 g1h2 d5h1"),
    Exercise(ExerciseTheme.MATE_IN_3, "3Q4/n1p5/5N2/2k3Pp/2P4P/4P1R1/NP6/R1B2K2 w - - 1 29", "d8d5 c5b6 f6d7 b6a6 a2b4"),
    Exercise(ExerciseTheme.MATE_IN_3, "3q1k1r/6Rp/5p2/2P5/2P1B3/2n1n1P1/3p4/2B3KR b - - 0 35", "d2d1q g1h2 d1e2 h2h3 e2h5"),
    Exercise(ExerciseTheme.MATE_IN_3, "B6r/2p1kb2/8/r3pp1p/4P1q1/7N/5K1P/2B4R b - - 0 27", "a5a2 c1d2 a2d2 f2e1 g4e2"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n3k2/r7/1pp1pp2/2Pn1NP1/P7/1K6/6P1/4q2R b - - 2 32", "e1c3 b3a2 c3c2 a2a1 a7a4"),
    Exercise(ExerciseTheme.MATE_IN_3, "rn2k3/b7/2p4r/p5PP/1P1p4/PK6/4q3/RN6 b - - 1 36", "a5a4 b3a4 e2c2 a4a5 a7c5"),
    Exercise(ExerciseTheme.MATE_IN_3, "r2k3r/N4R2/R7/1p1P2p1/1Pp3Pp/2K4N/7P/2B5 w - - 5 33", "a7c6 d8e8 f7e7 e8f8 a6a8"),
    Exercise(ExerciseTheme.MATE_IN_3, "r1kq2r1/1p3p2/4pP1B/p7/1pPP4/1P6/P7/R6K b - - 2 28", "d8f6 h6g7 g8g7 a2a3 f6h4"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n3kbQ/6p1/r2p1p2/p1p5/P3P2R/1B6/3K4/1R4b1 w - - 1 32", "h8g8 f8e7 g8g7 e7d8 h4h8"),
    Exercise(ExerciseTheme.MATE_IN_3, "4Rb1r/2kn4/rp1p3P/8/6nP/2N3KB/1q6/6NR b - - 5 32", "b2f2 g3g4 h8g8 g4h5 f2f7"),
    Exercise(ExerciseTheme.MATE_IN_3, "b2kBbn1/3q2P1/p3p3/P2nB3/4P3/5P2/3N1K2/6r1 b - - 1 34", "d7a7 e5d4 a7d4 f2e2 d5c3"),
    Exercise(ExerciseTheme.MATE_IN_3, "3k2B1/2N5/p1P2b2/5n1r/5Q2/P7/R1P3bP/2BNK3 w - - 2 35", "c7e6 d8e8 f4b8 e8e7 b8d8"),
    Exercise(ExerciseTheme.MATE_IN_3, "1r2k2r/7p/p3bPp1/4N3/1P3P1P/3K4/2P5/b5qn b - - 2 30", "g1d1 d3e3 a1d4 e3e4 h1f2"),
    Exercise(ExerciseTheme.MATE_IN_3, "1nb1k2r/bp1p4/3P2p1/5r2/P1P2p2/1P1B1P2/6K1/8 b - - 1 29", "f5g5 g2f1 g5g1 f1e2 h8h2"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n2k1n1/r1q1p3/4r3/pP3Pp1/7b/3P4/Q1P5/3K2N1 b - - 1 29", "e6e1 d1d2 c7f4 d2c3 f4b4"),
    Exercise(ExerciseTheme.MATE_IN_3, "bnq5/3p1p2/4k3/p3r2p/PP3ppP/4b3/3N1R2/4K3 b - - 1 29", "c8c1 e1e2 c1d2 e2f1 d2f2"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n3br1/3k4/1P1P1p1p/3q3P/2P3R1/5P2/1r1B1K2/5RN1 b - - 1 26", "d5d2 g1e2 d2e2 f2g3 e2h2"),
    Exercise(ExerciseTheme.MATE_IN_3, "7r/1Q2n1k1/4p1pp/1p1p4/5P1P/1Pr5/3K4/R1B3NR w - - 1 23", "b7e7 g7g8 a1a8 c3c8 a8c8"),
    Exercise(ExerciseTheme.MATE_IN_3, "r1b5/5p1r/1Q5p/3pP1k1/B7/4PP2/PB3K1p/RN5R w - - 0 25", "b6f6 g5h5 h1h2 c8h3 h2h3"),
    Exercise(ExerciseTheme.MATE_IN_3, "1nb2bn1/5k2/4p3/r3P3/p1P4r/B5qP/3PK3/1N1Q3R b - - 2 24", "a5e5 e2f1 h4f4 d1f3 f4f3"),
    Exercise(ExerciseTheme.MATE_IN_3, "r1b1k3/1P4rp/2n5/p2p1p1P/5P1K/4n3/3NP1B1/6NR b q - 2 25", "e3g2 h4h3 g2f4 h3h2 g7g2"),
    Exercise(ExerciseTheme.MATE_IN_3, "2r5/5n1p/4k2n/2P2N1P/Q1PR4/1pN1PPP1/8/2B1KB2 w - - 3 29", "a4d7 e6e5 d4d5 e5f6 d7e7"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n2kb2/1r2p1p1/1p1p4/2q2P2/1pb4P/8/P2p4/RN1R3K b - - 0 26", "c4d5 h1h2 c5f2 h2h3 f2g2"),
    Exercise(ExerciseTheme.MATE_IN_3, "6Qr/8/3kp1p1/3pp2p/p3p1B1/P7/3P1PRP/1RB1K3 w - - 0 25", "g8e6 d6c5 e6b6 c5c4 g4e2"),
    Exercise(ExerciseTheme.MATE_IN_3, "r5nr/5k2/1B3pp1/1Pp5/p2q2bp/2P5/6KP/RN3B1R b - - 2 27", "h4h3 g2g3 d4e3 g3g4 f6f5"),
    Exercise(ExerciseTheme.MATE_IN_3, "r5nr/q5kp/7b/1BP2b2/pN6/P4p2/1P1B3P/2KR3n b - - 1 31", "a7c5 b5c4 c5c4 b4c2 c4c2"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n6/1P3kp1/r1Pb1p2/3P4/4p1pP/BN1B4/7q/1b3KNR b - - 4 31", "b1d3 f1e1 d6g3 e1d1 h2c2"),
    Exercise(ExerciseTheme.MATE_IN_3, "4rb1r/5n2/bp4Rn/p3k2P/Q1Pp2p1/P7/1P6/RNB1K3 w Q - 0 23", "a4e8 f8e7 e8e7 e5f5 e7e6"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n3kr1/rq6/bb1pP2n/P4p2/7P/BPp5/6PR/R3K1N1 b - - 0 29", "b7e4 e1d1 e4d3 d1e1 d3f1"),
    Exercise(ExerciseTheme.MATE_IN_3, "1nbq1k2/2p5/5b1r/8/rpnPpPp1/6PP/4K3/R4BNR b - - 2 26", "d8d4 a1a2 a4a2 e2e1 d4d2"),
    Exercise(ExerciseTheme.MATE_IN_3, "r3k3/1pp5/p3bpr1/7P/8/1qBPnp2/P1n1B3/2KQ2NR b q - 3 27", "b3c3 h5g6 c2a3 d1c2 c3c2"),
    Exercise(ExerciseTheme.MATE_IN_3, "1r3bnr/p4k2/nP1P4/1N1b1p2/3P1qp1/P1P1BN2/8/R3K3 b - - 3 23", "f4e3 e1f1 h8h1 f1g2 e3f3"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n1qk1n1/3p2p1/b7/p2P1p1p/p2K4/b1P2P2/4B2r/5QNR b - - 3 25", "d8b6 d4e5 b6e3 e5f5 g8e7"),
    Exercise(ExerciseTheme.MATE_IN_3, "2b3k1/5p2/2r1pP2/pPpQ3r/2P4p/BP1K3P/5R2/1N4NR w - - 7 28", "f2g2 h5g5 d5g5 g8f8 g5g8"),
    Exercise(ExerciseTheme.MATE_IN_3, "1n2kbn1/r1q3p1/1p2pp2/1NpP2P1/8/2P2N2/P5r1/R1B1K2R b - - 0 19", "c7g3 e1d1 g3f3 d1e1 f3e2"),
    Exercise(ExerciseTheme.MATE_IN_3, "r4bnr/1R6/4k1p1/1p1p3p/3pPB2/6KP/Np4P1/1N2QBR1 w - - 1 25", "e4d5 e6d5 e1e5 d5c6 e5b5"),
    Exercise(ExerciseTheme.MATE_IN_3, "5k1r/3q2b1/1p4b1/B2Qp2p/6p1/1B2P2N/PPP2N1P/R3K2R w KQ - 1 25", "d5d7 b6a5 d7d8 g6e8 d8d6"),
    Exercise(ExerciseTheme.MATE_IN_3, "r1b4r/1pqN2p1/n1p1p1kp/2b3P1/8/5N2/QP1P4/R1B1KR2 w Q - 1 20", "a2e6 g6h5 f1h1 c7h2 h1h2"),
    Exercise(ExerciseTheme.MATE_IN_3, "rnb5/1p1pn1k1/2p5/1P4pP/8/6RN/1PPP3P/qNB1QK2 w - - 1 19", "e1e7 g7g8 g3g5 g8h8 e7g7"),
    // Fourchette
    Exercise(ExerciseTheme.FORK, "r1b1k2N/pp3n2/1qp2p1p/3p1p2/3P3P/P1P2NP1/1PQ1P1B1/2Kn3R b q - 0 21", "d1e3 c2d3 e3c4 h8f7 b6b2"),
    Exercise(ExerciseTheme.FORK, "3r1k2/pp2b2p/7p/nBpPNb2/7P/2P5/PP3Pr1/2KR1N1R w - - 0 18", "f1e3"),
    Exercise(ExerciseTheme.FORK, "r2k1b2/1pp2p2/3p1q2/p4NB1/1nP1P1p1/P4QP1/1P3P1r/R3KB2 b Q - 0 22", "b4c2 e1d1 f6g5"),
    Exercise(ExerciseTheme.FORK, "7k/pp3r1p/6p1/7r/PPp2q1P/3p1N2/8/2R1QR1K b - - 0 33", "d3d2 e1d2 h5h4"),
    Exercise(ExerciseTheme.FORK, "r1b4r/4p1bp/p2kp2n/1B1N4/PN4p1/3P3n/1PP3PP/R1BQ2RK b - - 0 20", "h3f2"),
    Exercise(ExerciseTheme.FORK, "r6k/7p/3p1R2/1P6/p5pP/2N1b1P1/4P3/4K3 b - - 0 30", "e3d4 c3a4 d4f6"),
    Exercise(ExerciseTheme.FORK, "1k1r1b1r/1pp1p3/3q4/p5Qp/3nB3/P5P1/1PP1NP1P/R1B1K2R b - - 1 18", "d4f3 e1f1 f3g5"),
    Exercise(ExerciseTheme.FORK, "5r1k/1p2p2P/1q2B3/p5b1/PnPp1P2/6R1/4Q1PK/5R2 w - - 3 38", "e2e5"),
    Exercise(ExerciseTheme.FORK, "4rrk1/3q3n/p2p3p/2p2p1B/P1P1PR2/3PN2b/1R5P/3Q2K1 b - - 0 26", "d7g7 b2g2 h3g2"),
    // Clouage
    Exercise(ExerciseTheme.PIN, "1r2k1nr/pb1p1pp1/Bbp1p1qp/1p6/3N1P2/Q1P1P3/PP1P2PP/R1B1K1R1 w Qk - 4 16", "a3d6"),
    Exercise(ExerciseTheme.PIN, "3k4/6b1/rp1r4/p1p2BP1/P2pQP2/Bqp2NP1/6K1/7R w - - 1 36", "e4b7 b3a2 g2h3 d6e6 h3g4"),
    Exercise(ExerciseTheme.PIN, "r3k3/pp1n1p2/1q1p4/1N2bnP1/1PPp2p1/8/PB1QP1B1/2KR4 b q - 5 18", "a8c8"),
    Exercise(ExerciseTheme.PIN, "4rk2/5p1p/2q2n2/6Q1/P1N1p2R/3P4/2P2PP1/4K3 w - - 0 28", "g5h6 f8e7 h4e4"),
    Exercise(ExerciseTheme.PIN, "7k/p4pr1/3p3p/8/P1n1N3/4P1Q1/3rb1PP/5RK1 w - - 0 29", "g3h3 e2f1 g1f1 d2g2 h3c8"),
    Exercise(ExerciseTheme.PIN, "B3k2r/p2n3p/bpp5/3Pq3/1b4pp/1P1Q4/P3PP2/RNB2K1R w k - 0 19", "d3e3 b4c5 e3e5"),
    Exercise(ExerciseTheme.PIN, "1k2rr2/pp1n1p2/2q2Q2/1p1p3p/3P3P/P4PPB/4NP2/2R2RK1 w - - 1 23", "f6f4 b8c8 c1c6"),
    Exercise(ExerciseTheme.PIN, "rnb1k2r/1p1ppp1p/p1pP1npb/8/N7/P4N2/1qP1PPPP/R2QKB1R b KQkq - 1 8", "b2b5"),
    Exercise(ExerciseTheme.PIN, "4r1k1/pr2n1p1/2p3pp/1p6/1P1PP1pP/3P4/P2BK3/R4R2 b - - 0 29", "e7f5"),
    // Enfilade
    Exercise(ExerciseTheme.SKEWER, "6k1/3n1pp1/Br1p3p/p3p3/2P3P1/n3P2N/1P6/1RBK4 w - - 0 23", "b1a1 b6a6 a1a3"),
    Exercise(ExerciseTheme.SKEWER, "r1bq1r2/ppp1k3/2np2B1/4b3/3PNQ1P/8/PPP2PP1/2KR3R w - - 1 17", "f4g5"),
    Exercise(ExerciseTheme.SKEWER, "1n2rk2/2q2pp1/p4b2/2PPpP2/4B3/8/1B5Q/1R4RK w - - 1 34", "h2h8 f8e7 d5d6 c7d6 c5d6"),
    Exercise(ExerciseTheme.SKEWER, "7r/p2k4/3bp3/3q2N1/P4P2/1pP4p/4PK1P/1Q4R1 b - - 0 28", "d6c5"),
    Exercise(ExerciseTheme.SKEWER, "r4k1r/8/2bRp3/Q3PNp1/6Pp/7B/P1P2P1P/q1B3K1 w - - 0 32", "d6d8 c6e8 d8a8 a1d4 a5a3"),
    Exercise(ExerciseTheme.SKEWER, "2kr2r1/p4p2/1p2q2p/n1b1P1P1/4QP2/1PN3K1/P5P1/R4B1R w - - 2 26", "e4a8 c8d7 a1d1 d7e7 a8a7"),
    Exercise(ExerciseTheme.SKEWER, "1nb1qbnr/r2pp2p/2p2kp1/p1P5/2pPQ3/N7/PP3PPP/R1B1KB1R w KQ - 0 12", "e4e5 f6f7 f1c4"),
    Exercise(ExerciseTheme.SKEWER, "7r/1Qpk1p1p/2np2p1/2P1q3/8/1P1B3P/5PP1/5K1R b - - 0 24", "e5a1"),
    Exercise(ExerciseTheme.SKEWER, "rnbk4/p3p1b1/2pNP3/1p1p1P1Q/3q4/8/PPPN2B1/R3K3 w Q - 3 18", "h5e8 d8c7 e8c8 c7d6 c8d8"),
    // Attaque double
    Exercise(ExerciseTheme.DOUBLE_ATTACK, "2kr1bnr/2p2pp1/p1n5/1p2pqP1/2N1p2P/P3Q3/1BPPN3/1K1R1R2 b - - 1 21", "f5e6 c4e5 c6e5"),
    Exercise(ExerciseTheme.DOUBLE_ATTACK, "r4k1r/1ppq2bp/p7/3BP1BQ/1P1pP1bP/P7/R1P5/4K1NR w K - 1 19", "e5e6"),
    Exercise(ExerciseTheme.DOUBLE_ATTACK, "4r1k1/5rpp/1p6/P3P3/2N5/1P2pb2/2P3RP/7K b - - 3 37", "e3e2 h2h3 e2e1q h1h2 f3g2"),
    Exercise(ExerciseTheme.DOUBLE_ATTACK, "rn2qr1k/2p1n1p1/1p3p2/p2p2N1/Pb1P2QP/2N5/1PPB1PP1/R3K2R w KQ - 1 14", "g5e6"),
    Exercise(ExerciseTheme.DOUBLE_ATTACK, "2r2rk1/3b4/p2pqBp1/1Pp1p2p/1P2P2P/3P1pP1/P2Q1P2/2R2RK1 b - - 2 29", "e6h3"),
    Exercise(ExerciseTheme.DOUBLE_ATTACK, "r3k2r/1pp3n1/p3bBpp/4P3/q5P1/3PQ2P/2NKB3/1R3R2 w - - 5 32", "e3c5"),
    // Attaque à la découverte
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "3r1rk1/1pqn1p1p/p1pR2pb/2P1pP2/5n2/PPN1BQ1P/5PB1/5RK1 b - - 4 23", "d7c5 d6d8 f8d8 e3c5 d8d3"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "r3kbn1/1p1nqpp1/2p4r/3P3p/1p3p1P/B1N2P1B/PQPP4/2KR3R b q - 1 14", "b4c3 h3d7 e7d7"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "r1bkr3/3p1p2/1pnP3p/p4np1/8/BP3QP1/P1p2PBP/5RK1 w - - 0 24", "f3f5"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "r3kb2/p4p1p/2p1P3/q7/5R1P/2P3r1/P3Q1P1/R5K1 w q - 0 21", "e6f7 e8d7 f4d4 d7c7 e2e8"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "r2qrbk1/1p3ppp/2pp1n2/p1n1P3/P1NN1Qb1/8/1PP2PPP/R1B1RBK1 w - - 3 15", "e5f6 e8e1 f4g4 e1e4 g4d1"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "1qk2r2/3np1rp/3p4/1Npb4/Q6N/1R5P/1PP3P1/R5K1 w - - 0 37", "b5a7 b8a7 a4a7"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "1r2k1r1/5pbp/4p3/1b1q4/1Q1P1Bn1/2P2NP1/5PB1/R3K2R w KQ - 4 24", "f3h4"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "5rk1/p3bp1p/3p2p1/4pq2/4n3/P1B1PPP1/2Q4P/1R2N1K1 b - - 0 28", "e4c3 c2f5 g6f5"),
    Exercise(ExerciseTheme.DISCOVERED_ATTACK, "r2q1b1r/1p4k1/p3QNn1/1bpP3p/6Pp/2B5/PP3P2/R3KB2 w Q - 0 26", "f6g8"),
    // Pièce non défendue
    Exercise(ExerciseTheme.HANGING_PIECE, "r3kb2/1pp1q3/7r/p2p1b1P/P4Pp1/1PpB2P1/4N2P/2BQK2R w Kq - 0 23", "d3f5"),
    Exercise(ExerciseTheme.HANGING_PIECE, "r1b1k1nr/p6p/2n4b/qB2pp2/3p1N1p/2R5/PPP2PP1/R1BQK3 b Qkq - 2 15", "a5b5"),
    Exercise(ExerciseTheme.HANGING_PIECE, "1rb2rk1/5q1p/2p3n1/p1N2p1N/4pQ2/PP3P2/K1P5/3R3R w - - 3 33", "f4b8"),
    Exercise(ExerciseTheme.HANGING_PIECE, "3R1rk1/1pq2p1p/p1p3pb/2n1pP2/5n2/PPN1BQ1P/5PB1/5RK1 b - - 0 24", "f8d8 e3c5 d8d3"),
    Exercise(ExerciseTheme.HANGING_PIECE, "r6k/7p/3p4/1P6/p2b1RpP/2N3P1/4P3/4K3 b - - 2 31", "d4c3"),
    Exercise(ExerciseTheme.HANGING_PIECE, "r1bqk2r/ppp2pp1/2n1pn1p/1Q2P3/4N3/P6P/1PP2PPB/R3KB1R b KQkq - 0 13", "f6e4"),
    Exercise(ExerciseTheme.HANGING_PIECE, "8/4bk2/5pn1/3R4/1p1P4/6r1/P1RK3P/8 w - - 0 38", "h2g3"),
    Exercise(ExerciseTheme.HANGING_PIECE, "r1b2r1k/1pp3pp/2n5/p3pp2/P1B1P3/2q3P1/2P1Q1KP/RN5R w - - 2 19", "b1c3"),
    Exercise(ExerciseTheme.HANGING_PIECE, "r1b4r/2p2kp1/p1nb4/1p1pp2p/1P1PP3/1QP2q2/P2N1P1P/R1B1KB1R b KQ - 3 13", "f3h1"),
    // Sacrifice
    Exercise(ExerciseTheme.SACRIFICE, "r4k1r/1pp3bp/p2q4/3Bn1BQ/1P1pPPbP/P7/R1P5/4K1NR w K - 1 18", "f4e5"),
    Exercise(ExerciseTheme.SACRIFICE, "4r3/1pq2pk1/3b2p1/r7/P1BpP3/PP5p/3BQ2P/1R1K1R2 w - - 10 39", "f1f7 c7f7 c4f7"),
    Exercise(ExerciseTheme.SACRIFICE, "2b1kbnr/2R1p3/2p2p2/6q1/2PP1pp1/8/1P2PP1P/1NBQ2RK b k - 0 15", "h8h2"),
    Exercise(ExerciseTheme.SACRIFICE, "r1b2qkr/pp2b2p/2n2nBQ/3pppN1/3P4/4P3/PBPN1PPP/R3K2R w KQ - 6 15", "g6f7 f8f7 g5f7"),
    Exercise(ExerciseTheme.SACRIFICE, "r1b2rk1/ppp3pp/8/2q3B1/1n1Qp1PP/PP6/4N1P1/RN2K2R w KQ - 0 18", "a3b4 c5d4 e2d4"),
    Exercise(ExerciseTheme.SACRIFICE, "r1b2rk1/1pp3pp/2n5/pB2pp2/P3P3/6P1/1qPBQ1KP/RN5R w - - 0 17", "d2c3"),
    Exercise(ExerciseTheme.SACRIFICE, "3knb2/1pq2pp1/7r/3p3p/5p1P/p1Q2P1B/P1PP4/2K1R3 w - - 0 22", "e1e8 d8e8 c3c7"),
    Exercise(ExerciseTheme.SACRIFICE, "r4r1k/1pq3pp/8/p2QpbN1/P1P5/8/1P1BPb2/2KR3R w - - 2 23", "h1h7 f5h7 d1h1"),
    Exercise(ExerciseTheme.SACRIFICE, "b1k2r2/4p3/1Bqp2p1/1B4Np/5nPP/2b2PK1/1pQ5/3R4 b - - 0 31", "c3e1 d1e1 c6c2 b6f2 h5g4"),
    // Roi et dame contre roi
    Exercise(ExerciseTheme.KQ_VS_K, "8/8/8/7q/8/8/4k3/6K1 b - - 0 1", "e2f3 g1f1 h5h1"),
    Exercise(ExerciseTheme.KQ_VS_K, "8/8/8/5k2/8/7K/q7/8 b - - 0 1", "f5f4 h3h4 a2h2"),
    Exercise(ExerciseTheme.KQ_VS_K, "8/1q6/8/8/8/1k6/8/K7 b - - 0 1", "b7h1"),
    Exercise(ExerciseTheme.KQ_VS_K, "6K1/8/7k/8/3q4/8/8/8 b - - 0 1", "d4g7"),
    Exercise(ExerciseTheme.KQ_VS_K, "8/8/8/1k6/8/8/q7/2K5 b - - 0 1", "b5c4 c1d1 c4d3 d1e1 a2e2"),
    Exercise(ExerciseTheme.KQ_VS_K, "8/8/8/8/8/8/Q7/4K1k1 w - - 0 1", "a2d5 g1h2 e1f2 h2h3 d5h5"),
    Exercise(ExerciseTheme.KQ_VS_K, "7k/8/4K3/8/8/8/8/2Q5 w - - 0 1", "e6f7 h8h7 c1h1"),
    Exercise(ExerciseTheme.KQ_VS_K, "3q4/8/8/8/6k1/8/8/6K1 b - - 0 1", "g4g3 g1f1 d8d1"),
    Exercise(ExerciseTheme.KQ_VS_K, "5q2/8/8/8/k7/8/8/K7 b - - 0 1", "a4b3 a1b1 f8f1"),
    // Roi et tour contre roi
    Exercise(ExerciseTheme.KR_VS_K, "2K5/1r6/2k5/8/8/8/8/8 b - - 0 1", "b7b5 c8d8 b5e5 d8c8 e5e8"),
    Exercise(ExerciseTheme.KR_VS_K, "8/8/5R2/8/3K4/8/8/2k5 w - - 0 1", "d4c3 c1b1 f6a6 b1c1 a6a1"),
    Exercise(ExerciseTheme.KR_VS_K, "5R2/8/8/8/8/8/4K3/7k w - - 0 1", "e2f2 h1h2 f8h8"),
    Exercise(ExerciseTheme.KR_VS_K, "K2k4/8/8/8/8/4r3/8/8 b - - 0 1", "d8c7 a8a7 e3a3"),
    Exercise(ExerciseTheme.KR_VS_K, "8/8/8/7r/8/8/4k3/6K1 b - - 0 1", "e2f3 g1f1 h5h1"),
    Exercise(ExerciseTheme.KR_VS_K, "7k/8/4K3/8/8/8/8/2R5 w - - 0 1", "e6f7 h8h7 c1h1"),
    Exercise(ExerciseTheme.KR_VS_K, "1k6/8/2K5/8/8/4R3/8/8 w - - 0 1", "e3a3 b8c8 a3a8"),
    Exercise(ExerciseTheme.KR_VS_K, "8/8/8/5k2/8/7K/r7/8 b - - 0 1", "f5f4 h3h4 a2h2"),
    Exercise(ExerciseTheme.KR_VS_K, "8/8/8/8/8/8/5K1k/6R1 w - - 0 1", "g1g3 h2h1 g3h3"),
    Exercise(ExerciseTheme.KR_VS_K, "7k/8/6K1/8/4R3/8/8/8 w - - 0 1", "e4e8"),
    // Opposition des rois
    Exercise(ExerciseTheme.OPPOSITION, "8/8/4p3/8/6k1/8/5K2/8 b - - 0 1", "g4f4 f2e2 f4e4"),
    Exercise(ExerciseTheme.OPPOSITION, "6k1/8/7K/8/2P5/8/8/8 w - - 0 1", "h6g6 g8f8 g6f6 f8e8 f6e6"),
    Exercise(ExerciseTheme.OPPOSITION, "8/8/8/4K2p/8/8/5k2/8 w - - 0 1", "e5f4 f2g2 f4g5 h5h4 g5h4"),
    Exercise(ExerciseTheme.OPPOSITION, "8/8/8/7k/8/6K1/5P2/8 b - - 0 1", "h5g5 g3f3 g5f5 f3g3 f5g5"),
    Exercise(ExerciseTheme.OPPOSITION, "8/5p2/7k/8/8/6K1/8/8 b - - 0 1", "h6g5 g3f3 g5f5"),
    Exercise(ExerciseTheme.OPPOSITION, "8/4K3/8/8/P4k2/8/8/8 b - - 0 1", "f4e5 a4a5 e5d5 a5a6 d5c6"),
    Exercise(ExerciseTheme.OPPOSITION, "8/2k5/8/1K6/8/5P2/8/8 w - - 0 1", "b5c5 c7d7 c5d5 d7e7 d5e5"),
    Exercise(ExerciseTheme.OPPOSITION, "1k6/3K4/8/8/8/1P6/8/8 b - - 0 1", "b8b7 b3b4 b7b6"),
    Exercise(ExerciseTheme.OPPOSITION, "7k/8/8/7K/4P3/8/8/8 b - - 0 1", "h8h7 h5g5 h7g7 e4e5 g7f7"),
    Exercise(ExerciseTheme.OPPOSITION, "8/8/3kp3/8/2K5/8/8/8 w - - 0 1", "c4d4"),
    // Promotion d'un pion
    Exercise(ExerciseTheme.PROMOTION, "4K3/8/4B3/8/8/8/5p2/2k5 b - - 0 1", "f2f1q"),
    Exercise(ExerciseTheme.PROMOTION, "8/6K1/8/P7/k7/8/8/8 w - - 0 1", "a5a6 a4a5 a6a7"),
    Exercise(ExerciseTheme.PROMOTION, "8/1P4K1/8/8/3n4/2k5/8/8 w - - 0 1", "b7b8q"),
    Exercise(ExerciseTheme.PROMOTION, "7k/8/8/8/6BK/8/7p/8 b - - 0 1", "h2h1q"),
    Exercise(ExerciseTheme.PROMOTION, "8/1K5P/8/8/6r1/8/8/3k4 w - - 0 1", "h7h8q"),
    Exercise(ExerciseTheme.PROMOTION, "8/8/8/8/6p1/2K5/8/1k6 b - - 0 1", "g4g3 c3d4 g3g2"),
    Exercise(ExerciseTheme.PROMOTION, "8/1P6/8/6K1/1n6/8/4k3/8 w - - 0 1", "b7b8q"),
    Exercise(ExerciseTheme.PROMOTION, "b7/4P3/1k6/8/8/8/8/4K3 w - - 0 1", "e7e8q a8d5 e1d2"),
    Exercise(ExerciseTheme.PROMOTION, "8/8/8/8/5K2/8/6pk/8 b - - 0 1", "g2g1q"),
    Exercise(ExerciseTheme.PROMOTION, "7K/3P4/8/5b2/8/8/1k6/8 w - - 0 1", "d7d8q b2c2 h8g7"),
    Exercise(ExerciseTheme.PROMOTION, "8/8/8/8/1P6/k7/8/1K6 w - - 0 1", "b4b5 a3b4 b5b6"),
    Exercise(ExerciseTheme.PROMOTION, "8/8/2k5/8/3B4/8/1p6/6K1 b - - 0 1", "b2b1q"),
    // Roi actif dans les finales
    Exercise(ExerciseTheme.ACTIVE_KING, "3k4/2p5/P7/8/p4K2/8/2P5/8 b - - 0 1", "d8c8 a6a7 c8b7"),
    Exercise(ExerciseTheme.ACTIVE_KING, "r5k1/8/8/8/1P6/8/2K5/1R6 b - - 0 1", "g8f7 c2b3 f7e6"),
    Exercise(ExerciseTheme.ACTIVE_KING, "8/8/8/8/2k1P3/K2p4/8/8 w - - 0 1", "a3b2"),
    Exercise(ExerciseTheme.ACTIVE_KING, "8/8/7k/8/2P5/1K1p4/8/8 w - - 0 1", "b3c3 h6g5 c3d3"),
    Exercise(ExerciseTheme.ACTIVE_KING, "k7/7B/3p3n/8/2K4P/8/8/8 w - - 0 1", "c4d5 h6g4 d5d6"),
    Exercise(ExerciseTheme.ACTIVE_KING, "8/8/8/1K6/4R3/1p6/8/1k6 w - - 0 1", "b5c4"),
    Exercise(ExerciseTheme.ACTIVE_KING, "K7/8/8/1R6/1P6/8/4k3/4r3 b - - 0 1", "e2d3"),
    Exercise(ExerciseTheme.ACTIVE_KING, "6K1/1k6/8/8/3p4/8/4R3/8 w - - 0 1", "g8f7"),
    Exercise(ExerciseTheme.ACTIVE_KING, "R7/8/8/8/6p1/8/8/4K2k w - - 0 1", "e1f2 g4g3 f2g3"),
    Exercise(ExerciseTheme.ACTIVE_KING, "7r/3p3k/K7/4P3/8/8/2PR4/8 b - - 0 1", "h7g6 d2d7 h8c8"),
    Exercise(ExerciseTheme.ACTIVE_KING, "8/5K2/5P2/7p/1Bn3k1/8/8/8 w - - 0 1", "f7e6 c4e3 f6f7"),
    Exercise(ExerciseTheme.ACTIVE_KING, "8/8/6k1/5p2/8/5P2/1K1P4/8 b - - 0 1", "g6g5 d2d4 g5f4"),
)
