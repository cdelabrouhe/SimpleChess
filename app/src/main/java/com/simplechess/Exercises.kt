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
