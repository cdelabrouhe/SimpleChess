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
 * Une ouverture du mode Ouvertures : [moves] est la suite de coups en notation UCI
 * ("e2e4 e7e5 ..."), jouée depuis la position initiale. Stockfish ne fournit pas de livre
 * d'ouvertures : cette liste est maintenue ici (suites vérifiées coup par coup avec python-chess).
 */
class Opening(@StringRes val nameRes: Int, movesUci: String, val family: OpeningFamily) {
    val moves: List<String> = movesUci.split(' ')
}

/** Famille d'ouvertures : regroupement du sélecteur (et unité de la mémorisation de progression). */
enum class OpeningFamily(@StringRes val labelRes: Int) {
    OPEN_GAME(R.string.family_open_game),
    SICILIAN(R.string.family_sicilian),
    FRENCH(R.string.family_french),
    CARO_KANN(R.string.family_caro_kann),
    OTHER_E4(R.string.family_other_e4),
    QUEENS_GAMBIT(R.string.family_queens_gambit),
    INDIAN(R.string.family_indian),
    OTHER_D4(R.string.family_other_d4),
    FLANK(R.string.family_flank),
}

/** Où en est le test d'une ouverture : le joueur rejoue les coups de son camp, de mémoire. */
enum class OpeningTestState {
    /** Le joueur cherche le coup de l'ouverture (ou l'adversaire va jouer le sien). */
    PLAYING,

    /** Le dernier coup du joueur n'est pas celui de l'ouverture : la position n'a pas changé. */
    WRONG,

    /** Bon coup joué : l'adversaire va répondre avec le coup de l'ouverture. */
    REPLYING,

    /** Tous les coups de l'ouverture ont été joués. */
    DONE,
}

/** Nombre d'ouvertures affichées par page dans le sélecteur. */
const val OPENINGS_PER_PAGE = 10

/** Ouvertures d'une famille, dans l'ordre de la liste. */
fun openingsOf(family: OpeningFamily): List<Opening> = OPENINGS.filter { it.family == family }

val OPENINGS: List<Opening> = listOf(
    Opening(R.string.opening_italian, "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d4 e5d4 c3d4 c5b4", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_ruy_lopez, "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_scotch, "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 d4c6 b7c6 e4e5 d8e7 d1e2 f6d5 c2c4 c8a6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_four_knights, "e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 f1b5 f8b4 e1g1 e8g8 d2d3 d7d6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_petrov, "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 d6d5 f1d3 b8c6 e1g1 f8e7", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_kings_gambit, "e2e4 e7e5 f2f4 e5f4 g1f3 g7g5 h2h4 g5g4 f3e5 g8f6 f1c4 d7d5 e4d5 f8d6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_vienna, "e2e4 e7e5 b1c3 g8f6 f2f4 d7d5 f4e5 f6e4 g1f3 f8e7 d2d3 e4c3 b2c3 e8g8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_najdorf, "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 c8e6 f2f3 f8e7", OpeningFamily.SICILIAN),
    Opening(R.string.opening_dragon, "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6 c1e3 f8g7 f2f3 e8g8 d1d2 b8c6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_sveshnikov, "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3 e7e5 d4b5 d7d6 c1g5 a7a6 b5a3 b7b5", OpeningFamily.SICILIAN),
    Opening(R.string.opening_french_winawer, "e2e4 e7e6 d2d4 d7d5 b1c3 f8b4 e4e5 c7c5 a2a3 b4c3 b2c3 g8e7", OpeningFamily.FRENCH),
    Opening(R.string.opening_french_classical, "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 c1g5 f8e7 e4e5 f6d7 g5e7 d8e7", OpeningFamily.FRENCH),
    Opening(R.string.opening_french_advance, "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3 d8b6 a2a3 g8h6", OpeningFamily.FRENCH),
    Opening(R.string.opening_caro_classical, "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6 h2h4 h7h6 g1f3 b8d7", OpeningFamily.CARO_KANN),
    Opening(R.string.opening_scandinavian, "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3 c7c6 f1c4 c8f5", OpeningFamily.OTHER_E4),
    Opening(R.string.opening_pirc, "e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 f2f4 f8g7 g1f3 e8g8 f1d3 b8a6", OpeningFamily.OTHER_E4),
    Opening(R.string.opening_alekhine, "e2e4 g8f6 e4e5 f6d5 d2d4 d7d6 g1f3 c8g4 f1e2 e7e6 e1g1 f8e7", OpeningFamily.OTHER_E4),
    Opening(R.string.opening_qgd, "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3 h7h6 g5h4 b7b6", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_qga, "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5 e1g1 a7a6", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_slav, "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5 e2e3 e7e6 f1c4 f8b4", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_kid, "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5 e1g1 b8c6", OpeningFamily.INDIAN),
    Opening(R.string.opening_nimzo, "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5 g1f3 c7c5 e1g1 b8c6", OpeningFamily.INDIAN),
    Opening(R.string.opening_queens_indian, "d2d4 g8f6 c2c4 e7e6 g1f3 b7b6 g2g3 c8a6 b2b3 f8b4 c1d2 b4e7 f1g2 c7c6", OpeningFamily.INDIAN),
    Opening(R.string.opening_grunfeld, "d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 c4d5 f6d5 e2e4 d5c3 b2c3 f8g7 g1f3 c7c5", OpeningFamily.INDIAN),
    Opening(R.string.opening_london, "d2d4 d7d5 c1f4 g8f6 e2e3 e7e6 g1f3 c7c5 c2c3 b8c6 b1d2 f8d6 f4g3 e8g8", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_english, "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 d7d5 c4d5 f6d5 f1g2 d5b6", OpeningFamily.FLANK),
    Opening(R.string.opening_reti, "g1f3 d7d5 c2c4 e7e6 g2g3 g8f6 f1g2 f8e7 e1g1 e8g8 b2b3 c7c5", OpeningFamily.FLANK),
    Opening(R.string.opening_dutch, "d2d4 f7f5 g2g3 g8f6 f1g2 e7e6 g1f3 f8e7 e1g1 e8g8 c2c4 d7d6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_catalan, "d2d4 g8f6 c2c4 e7e6 g2g3 d7d5 f1g2 f8e7 g1f3 e8g8 e1g1 d5c4 d1c2 a7a6", OpeningFamily.INDIAN),
    Opening(R.string.opening_benoni, "d2d4 g8f6 c2c4 c7c5 d4d5 e7e6 b1c3 e6d5 c4d5 d7d6 e2e4 g7g6 g1f3 f8g7", OpeningFamily.INDIAN),
    Opening(R.string.opening_evans, "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 b2b4 c5b4 c2c3 b4a5 d2d4 e5d4 e1g1 g8e7", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_two_knights, "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5 d7d5 e4d5 c6a5 c4b5 c7c6 d5c6 b7c6 b5e2 h7h6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_fried_liver, "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5 d7d5 e4d5 f6d5 g5f7 e8f7 d1f3 f7e6 b1c3 c6b4", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_pianissimo, "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 d2d3 g8f6 c2c3 d7d6 e1g1 e8g8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_max_lange, "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d4 e5d4 e1g1 f8c5 e4e5 d7d5 e5f6 d5c4 f1e1 c8e6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_hungarian, "e2e4 e7e5 g1f3 b8c6 f1c4 f8e7 d2d4 e5d4 f3d4 g8f6 b1c3 e8g8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_philidor, "e2e4 e7e5 g1f3 d7d6 d2d4 g8f6 b1c3 b8d7 f1c4 f8e7 e1g1 e8g8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_ponziani, "e2e4 e7e5 g1f3 b8c6 c2c3 g8f6 d2d4 f6e4 d4d5 c6e7 f3e5 e7g6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_scotch_gambit, "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f1c4 g8f6 e4e5 d7d5 c4b5 f6e4 f3d4 c8d7", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_goring, "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 c2c3 d4c3 b1c3 f8b4 f1c4 g8f6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_danish, "e2e4 e7e5 d2d4 e5d4 c2c3 d4c3 f1c4 c3b2 c1b2 d7d5 c4d5 g8f6 d5f7 e8f7", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_center_game, "e2e4 e7e5 d2d4 e5d4 d1d4 b8c6 d4e3 g8f6 b1c3 f8b4 c1d2 e8g8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_latvian, "e2e4 e7e5 g1f3 f7f5 f3e5 d8f6 d2d4 d7d6 e5c4 f5e4 b1c3 f6g6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_elephant, "e2e4 e7e5 g1f3 d7d5 e4d5 e5e4 d1e2 d8e7 b1c3 g8f6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_bishops, "e2e4 e7e5 f1c4 g8f6 d2d3 c7c6 g1f3 d7d5 c4b3 f8d6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_berlin, "e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 e1g1 f6e4 d2d4 e4d6 b5c6 d7c6 d4e5 d6f5 d1d8 e8d8", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_marshall, "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 e8g8 c2c3 d7d5 e4d5 f6d5 f3e5 c6e5 e1e5 c7c6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_ruy_exchange, "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5c6 d7c6 e1g1 f7f6 d2d4 e5d4 f3d4 c6c5", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_ruy_chigorin, "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8 h2h3 c6a5 b3c2 c7c5 d2d4 d8c7", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_schliemann, "e2e4 e7e5 g1f3 b8c6 f1b5 f7f5 b1c3 f5e4 c3e4 d7d5 f3e5 d5e4 e5c6 d8g5", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_falkbeer, "e2e4 e7e5 f2f4 d7d5 e4d5 e5e4 d2d3 g8f6 d3e4 f6e4 g1f3 f8c5", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_muzio, "e2e4 e7e5 f2f4 e5f4 g1f3 g7g5 f1c4 g5g4 e1g1 g4f3 d1f3 d8f6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_richter_rauzer, "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 b8c6 c1g5 e7e6 d1d2 f8e7 e1c1 e8g8", OpeningFamily.SICILIAN),
    Opening(R.string.opening_scheveningen, "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 g8f6 b1c3 d7d6 f1e2 f8e7 e1g1 e8g8 f2f4 b8c6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_taimanov, "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 b8c6 b1c3 d8c7 c1e3 a7a6 d1d2 g8f6 e1c1 f8b4", OpeningFamily.SICILIAN),
    Opening(R.string.opening_kan, "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 a7a6 f1d3 g8f6 e1g1 d8c7 d1e2 d7d6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_accel_dragon, "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g7g6 c2c4 f8g7 c1e3 g8f6 b1c3 e8g8", OpeningFamily.SICILIAN),
    Opening(R.string.opening_alapin, "e2e4 c7c5 c2c3 g8f6 e4e5 f6d5 d2d4 c5d4 g1f3 b8c6 c3d4 d7d6 f1c4 d5b6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_closed_sicilian, "e2e4 c7c5 b1c3 b8c6 g2g3 g7g6 f1g2 f8g7 d2d3 d7d6 c1e3 e7e6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_smith_morra, "e2e4 c7c5 d2d4 c5d4 c2c3 d4c3 b1c3 b8c6 g1f3 d7d6 f1c4 e7e6 e1g1 g8f6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_grand_prix, "e2e4 c7c5 b1c3 b8c6 f2f4 g7g6 g1f3 f8g7 f1c4 e7e6 f4f5 g8e7", OpeningFamily.SICILIAN),
    Opening(R.string.opening_rossolimo, "e2e4 c7c5 g1f3 b8c6 f1b5 g7g6 b5c6 d7c6 d2d3 f8g7 h2h3 g8f6 b1c3 e8g8", OpeningFamily.SICILIAN),
    Opening(R.string.opening_moscow, "e2e4 c7c5 g1f3 d7d6 f1b5 c8d7 b5d7 d8d7 c2c4 b8c6 b1c3 g8f6 e1g1 g7g6", OpeningFamily.SICILIAN),
    Opening(R.string.opening_french_tarrasch, "e2e4 e7e6 d2d4 d7d5 b1d2 g8f6 e4e5 f6d7 f1d3 c7c5 c2c3 b8c6 g1e2 c5d4 c3d4 f7f6", OpeningFamily.FRENCH),
    Opening(R.string.opening_french_exchange, "e2e4 e7e6 d2d4 d7d5 e4d5 e6d5 g1f3 f8d6 f1d3 g8f6 e1g1 e8g8", OpeningFamily.FRENCH),
    Opening(R.string.opening_french_rubinstein, "e2e4 e7e6 d2d4 d7d5 b1c3 d5e4 c3e4 b8d7 g1f3 g8f6 e4f6 d7f6 f1d3 c7c5", OpeningFamily.FRENCH),
    Opening(R.string.opening_french_burn, "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 c1g5 d5e4 c3e4 f8e7 g5f6 g7f6", OpeningFamily.FRENCH),
    Opening(R.string.opening_panov, "e2e4 c7c6 d2d4 d7d5 e4d5 c6d5 c2c4 g8f6 b1c3 e7e6 g1f3 f8b4 c4d5 f6d5 c1d2 b8c6", OpeningFamily.CARO_KANN),
    Opening(R.string.opening_caro_two_knights, "e2e4 c7c6 b1c3 d7d5 g1f3 c8g4 h2h3 g4f3 d1f3 e7e6 d2d3 g8f6", OpeningFamily.CARO_KANN),
    Opening(R.string.opening_caro_exchange, "e2e4 c7c6 d2d4 d7d5 e4d5 c6d5 f1d3 b8c6 c2c3 g8f6 c1f4 c8g4", OpeningFamily.CARO_KANN),
    Opening(R.string.opening_modern, "e2e4 g7g6 d2d4 f8g7 b1c3 d7d6 c1e3 a7a6 d1d2 b7b5 f2f3 b8d7", OpeningFamily.OTHER_E4),
    Opening(R.string.opening_nimzowitsch, "e2e4 b8c6 d2d4 d7d5 e4e5 c8f5 g1f3 e7e6 f1e2 g8e7", OpeningFamily.OTHER_E4),
    Opening(R.string.opening_scandi_modern, "e2e4 d7d5 e4d5 g8f6 d2d4 f6d5 g1f3 c8g4 f1e2 e7e6 e1g1 b8c6", OpeningFamily.OTHER_E4),
    Opening(R.string.opening_trompowsky, "d2d4 g8f6 c1g5 f6e4 g5f4 c7c5 f2f3 d8a5 c2c3 e4f6 d4d5 a5b6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_torre, "d2d4 g8f6 g1f3 e7e6 c1g5 h7h6 g5h4 d7d5 e2e3 f8e7 b1d2 e8g8", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_colle, "d2d4 d7d5 g1f3 g8f6 e2e3 e7e6 f1d3 c7c5 b2b3 b8c6 e1g1 f8d6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_veresov, "d2d4 d7d5 b1c3 g8f6 c1g5 b8d7 f2f3 c7c6 d1d2 e7e6 e2e4 d5e4", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_blackmar, "d2d4 d7d5 e2e4 d5e4 b1c3 g8f6 f2f3 e4f3 g1f3 c8g4 f1c4 e7e6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_stonewall_attack, "d2d4 d7d5 e2e3 g8f6 f1d3 c7c5 c2c3 b8c6 f2f4 e7e6 g1f3 f8d6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_budapest, "d2d4 g8f6 c2c4 e7e5 d4e5 f6g4 c1f4 b8c6 g1f3 f8b4 b1d2 d8e7", OpeningFamily.INDIAN),
    Opening(R.string.opening_benko, "d2d4 g8f6 c2c4 c7c5 d4d5 b7b5 c4b5 a7a6 b5a6 c8a6 b1c3 d7d6 e2e4 a6f1", OpeningFamily.INDIAN),
    Opening(R.string.opening_czech_benoni, "d2d4 g8f6 c2c4 c7c5 d4d5 e7e5 b1c3 d7d6 e2e4 f8e7 g1f3 e8g8", OpeningFamily.INDIAN),
    Opening(R.string.opening_old_indian, "d2d4 g8f6 c2c4 d7d6 b1c3 b8d7 e2e4 e7e5 g1f3 f8e7 f1e2 e8g8", OpeningFamily.INDIAN),
    Opening(R.string.opening_bogo_indian, "d2d4 g8f6 c2c4 e7e6 g1f3 f8b4 c1d2 d8e7 g2g3 b8c6 b1c3 b4c3", OpeningFamily.INDIAN),
    Opening(R.string.opening_semi_slav, "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 e7e6 e2e3 b8d7 f1d3 d5c4 d3c4 b7b5", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_tarrasch, "d2d4 d7d5 c2c4 e7e6 b1c3 c7c5 c4d5 e6d5 g1f3 b8c6 g2g3 g8f6 f1g2 f8e7", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_albin, "d2d4 d7d5 c2c4 e7e5 d4e5 d5d4 g1f3 b8c6 g2g3 c8e6 b1d2 d8d7", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_chigorin_def, "d2d4 d7d5 c2c4 b8c6 b1c3 g8f6 c1g5 d5c4 e2e3 e7e6", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_qgd_exchange, "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c4d5 e6d5 c1g5 f8e7 e2e3 c7c6 f1d3 b8d7", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_slav_exchange, "d2d4 d7d5 c2c4 c7c6 c4d5 c6d5 b1c3 g8f6 g1f3 b8c6 c1f4 a7a6 e2e3 c8f5", OpeningFamily.QUEENS_GAMBIT),
    Opening(R.string.opening_dutch_stonewall, "d2d4 f7f5 c2c4 g8f6 g2g3 e7e6 f1g2 d7d5 g1f3 c7c6 e1g1 f8d6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_dutch_leningrad, "d2d4 f7f5 g2g3 g8f6 f1g2 g7g6 g1f3 f8g7 e1g1 e8g8 c2c4 d7d6", OpeningFamily.OTHER_D4),
    Opening(R.string.opening_grunfeld_russian, "d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 g1f3 f8g7 d1b3 d5c4 b3c4 e8g8 e2e4 c8g4", OpeningFamily.INDIAN),
    Opening(R.string.opening_neo_grunfeld, "d2d4 g8f6 c2c4 g7g6 g2g3 d7d5 f1g2 f8g7 g1f3 e8g8 e1g1 d5c4", OpeningFamily.INDIAN),
    Opening(R.string.opening_kid_samisch, "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 f2f3 e8g8 c1e3 e7e5 g1e2 c7c6", OpeningFamily.INDIAN),
    Opening(R.string.opening_kid_fianchetto, "d2d4 g8f6 c2c4 g7g6 g1f3 f8g7 g2g3 e8g8 f1g2 d7d6 e1g1 b8d7 b1c3 e7e5", OpeningFamily.INDIAN),
    Opening(R.string.opening_kid_four_pawns, "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 f2f4 e8g8 g1f3 c7c5", OpeningFamily.INDIAN),
    Opening(R.string.opening_nimzo_classical, "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 d1c2 e8g8 a2a3 b4c3 c2c3 b7b6 c1g5 c8b7", OpeningFamily.INDIAN),
    Opening(R.string.opening_bird, "f2f4 d7d5 g1f3 g8f6 e2e3 g7g6 b2b3 f8g7 c1b2 e8g8 f1e2 c7c5", OpeningFamily.FLANK),
    Opening(R.string.opening_larsen, "b2b3 e7e5 c1b2 b8c6 e2e3 d7d5 f1b5 f8d6 g1e2 g8e7", OpeningFamily.FLANK),
    Opening(R.string.opening_polish, "b2b4 e7e5 c1b2 f8b4 b2e5 g8f6 g1f3 e8g8", OpeningFamily.FLANK),
    Opening(R.string.opening_english_sym, "c2c4 c7c5 g1f3 g8f6 b1c3 b8c6 g2g3 g7g6 f1g2 f8g7 e1g1 e8g8", OpeningFamily.FLANK),
    Opening(R.string.opening_english_four_knights, "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 e2e3 f8b4 d1c2 b4c3 b2c3 e8g8", OpeningFamily.FLANK),
    Opening(R.string.opening_ruy_open, "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f6e4 d2d4 b7b5 a4b3 d7d5 d4e5 c8e6", OpeningFamily.OPEN_GAME),
    Opening(R.string.opening_kia, "g1f3 d7d5 g2g3 g8f6 f1g2 e7e6 e1g1 f8e7 d2d3 e8g8 b1d2 c7c5 e2e4 b8c6", OpeningFamily.FLANK),
    Opening(R.string.opening_najdorf_english, "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e6 f2f3 b7b5 d1d2 b8d7", OpeningFamily.SICILIAN),
    Opening(R.string.opening_sicilian_classical, "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 b8c6 f1e2 e7e5 d4b3 f8e7 e1g1 e8g8", OpeningFamily.SICILIAN),
    Opening(R.string.opening_winawer_poisoned, "e2e4 e7e6 d2d4 d7d5 b1c3 f8b4 e4e5 c7c5 a2a3 b4c3 b2c3 d8c7 d1g4 f7f5 g4g3 c5d4", OpeningFamily.FRENCH),
    Opening(R.string.opening_caro_bronstein, "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 g8f6 e4f6 g7f6 g1f3 c8f5 f1d3 f5d3 d1d3 e7e6", OpeningFamily.CARO_KANN),
    Opening(R.string.opening_slav_chebanenko, "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 a7a6 e2e3 b7b5 c4c5 c8f5", OpeningFamily.QUEENS_GAMBIT),
)
