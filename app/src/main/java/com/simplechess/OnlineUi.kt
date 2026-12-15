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
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
private fun OnlineDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(dismissOnClickOutside = false)) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(BarBg)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = TextCream, fontSize = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

/** Grand texte espacé, pour saisir ou afficher un code. */
private val CodeStyle = TextStyle(
    color = TextCream,
    fontSize = 28.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 6.sp,
    textAlign = TextAlign.Center,
)

/**
 * Choix d'une partie en ligne : reprendre celle de [resumable], en rejoindre une ou en créer une.
 * [onEnter] reçoit la place à occuper.
 */
@Composable
fun OnlineSetupDialog(
    relay: RelayClient,
    resumable: OnlineTicket?,
    onEnter: (OnlineTicket) -> Unit,
    onBack: () -> Unit,
) {
    var side by remember { mutableStateOf<Side?>(null) }
    var control by remember { mutableStateOf(TimeControl.RAPID_15_10) }
    val codeField = rememberTextFieldState()
    val code = codeField.text.toString()
    var creating by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val sides = listOf(null, Side.WHITE, Side.BLACK)
    val controls = TimeControl.entries

    // L'appel est abandonné si le joueur ferme la boîte.
    LaunchedEffect(creating) {
        if (!creating) return@LaunchedEffect
        val token = OnlineTicket.newToken()
        val created = relay.createGame(token, side, control)
        creating = false
        if (created == null) failed = true else onEnter(OnlineTicket(created, token))
    }

    OnlineDialog(stringResource(R.string.online_title), onBack) {
        if (resumable != null) {
            DialogButton(
                stringResource(R.string.online_resume, resumable.code),
                SelectGold, InkDark, { onEnter(resumable) }, Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
        SectionLabel(stringResource(R.string.online_join_section))
        BasicTextField(
            state = codeField,
            modifier = Modifier.fillMaxWidth(),
            // Appliqué pendant la frappe : corriger le texte après coup ferait perdre des lettres.
            inputTransformation = InputTransformation {
                val typed = toString()
                val clean = cleanOnlineCode(typed)
                if (clean != typed) replace(0, length, clean)
            },
            textStyle = CodeStyle,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(SelectGold),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
            ),
            decorator = { field ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(InkDark)
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    field()
                    Text(stringResource(R.string.online_code_hint), color = TextCream.copy(alpha = 0.6f), fontSize = 12.sp)
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        val complete = code.length == ONLINE_CODE_LENGTH
        DialogButton(
            stringResource(R.string.online_join),
            if (complete) SelectGold else QuitBg,
            if (complete) InkDark else TextCream.copy(alpha = 0.5f),
            { if (complete) onEnter(OnlineTicket(code, OnlineTicket.newToken())) },
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        SectionLabel(stringResource(R.string.online_create_section))
        ChoiceRow(
            listOf(stringResource(R.string.play_random), stringResource(R.string.play_white), stringResource(R.string.play_black)),
            sides.indexOf(side),
        ) { side = sides[it] }
        Spacer(Modifier.height(8.dp))
        ChoiceRow(controls.take(3).map { stringResource(it.labelRes) }, controls.indexOf(control)) { control = controls[it] }
        Spacer(Modifier.height(8.dp))
        ChoiceRow(controls.drop(3).map { stringResource(it.labelRes) }, controls.indexOf(control) - 3) { control = controls[it + 3] }
        Spacer(Modifier.height(16.dp))
        DialogButton(
            stringResource(if (creating) R.string.online_connecting else R.string.online_create),
            SelectGold,
            InkDark,
            {
                failed = false
                creating = true
            },
            Modifier.fillMaxWidth(),
        )
        if (failed) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(OnlineFailure.UNREACHABLE.messageRes),
                color = CheckRed, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        DialogButton(stringResource(R.string.back), InkDark, TextCream, onBack, Modifier.fillMaxWidth())
    }
}

/** Attente de la connexion puis de l'adversaire, avec le code à partager. */
@Composable
fun OnlineWaitingDialog(room: OnlineRoom, onCancel: () -> Unit) {
    val context = LocalContext.current
    val created = room.state != null
    OnlineDialog(
        stringResource(if (created) R.string.online_waiting_title else R.string.online_connecting),
        // Le bouton Retour ne doit pas faire perdre la salle par accident.
        onDismiss = {},
    ) {
        if (created) {
            Text(stringResource(R.string.online_waiting_text), color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(room.ticket.code, style = CodeStyle)
            Spacer(Modifier.height(16.dp))
            val message = stringResource(R.string.online_share_text, room.ticket.code)
            DialogButton(
                stringResource(R.string.online_share),
                SelectGold, InkDark, { shareText(context, message) }, Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
        }
        DialogButton(stringResource(R.string.cancel), InkDark, TextCream, onCancel, Modifier.fillMaxWidth())
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

/** Bandeau sous l'échiquier : état des connexions et proposition de nulle. */
@Composable
fun OnlinePanel(room: OnlineRoom) {
    val state = room.state ?: return
    val playing = state.phase == OnlinePhase.PLAYING
    val offered = playing && state.drawOffer == state.you.other
    val text = when {
        !room.connected -> stringResource(R.string.online_reconnecting)
        offered -> stringResource(R.string.online_draw_received)
        state.phase == OnlinePhase.WAITING -> stringResource(R.string.online_waiting_title)
        !state.opponentOnline -> stringResource(R.string.online_opponent_offline)
        playing && state.drawOffer == state.you -> stringResource(R.string.online_draw_sent)
        else -> stringResource(R.string.online_title)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BarBg)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = if (room.connected) TextCream else SelectGold, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (offered && room.connected) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton(
                    stringResource(R.string.online_accept),
                    SelectGold, InkDark, { room.send(OnlineAction.DRAW) }, Modifier.weight(1f),
                )
                DialogButton(
                    stringResource(R.string.online_decline),
                    QuitBg, TextCream, { room.send(OnlineAction.DECLINE_DRAW) }, Modifier.weight(1f),
                )
            }
        }
    }
}

/** Fin d'une partie en ligne. La revanche attend que le relais ait lui aussi prononcé la fin. */
@Composable
fun OnlineEndDialog(room: OnlineRoom, position: Position, status: Status, onLeave: () -> Unit) {
    val state = room.state ?: return
    val (title, message) = onlineEndText(state, position, status)
    val proposed = state.rematch == state.you
    val canPropose = room.connected && state.result != null && !proposed
    val note = when {
        !room.connected -> stringResource(R.string.online_reconnecting)
        !state.opponentOnline -> stringResource(R.string.online_opponent_offline)
        proposed -> stringResource(R.string.online_rematch_sent)
        state.rematch != null -> stringResource(R.string.online_rematch_received)
        else -> null
    }
    OnlineDialog(title, onDismiss = {}) {
        Text(message, color = TextCream, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(note, color = SelectGold, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DialogButton(
                stringResource(R.string.online_rematch),
                if (canPropose) SelectGold else QuitBg,
                if (canPropose) InkDark else TextCream.copy(alpha = 0.5f),
                { if (canPropose) room.send(OnlineAction.REMATCH) },
                Modifier.weight(1f),
            )
            DialogButton(stringResource(R.string.online_leave), QuitBg, TextCream, onLeave, Modifier.weight(1f))
        }
    }
}

/** Titre et texte de fin : l'échiquier d'abord, sinon la fin prononcée par le relais. */
@Composable
private fun onlineEndText(state: OnlineState, position: Position, status: Status): Pair<String, String> {
    val draw = stringResource(R.string.draw_title)
    fun winText(winner: Side) = if (winner == state.you) R.string.you_win else R.string.opponent_wins
    when (status) {
        Status.CHECKMATE ->
            return stringResource(R.string.checkmate_title) to stringResource(winText(position.turn.other))
        Status.STALEMATE -> return stringResource(R.string.stalemate_title) to stringResource(R.string.stalemate_message)
        Status.INSUFFICIENT_MATERIAL -> return draw to stringResource(R.string.insufficient_message)
        Status.THREEFOLD_REPETITION -> return draw to stringResource(R.string.threefold_message)
        Status.FIFTY_MOVES -> return draw to stringResource(R.string.fifty_moves_message)
        Status.ONGOING, Status.CHECK -> {}
    }
    val winner = state.result?.winner ?: return draw to stringResource(R.string.online_draw_agreed)
    return when {
        state.result.reason == OnlineEndReason.RESIGN -> stringResource(R.string.resign_title) to stringResource(
            if (winner == state.you) R.string.online_resign_opponent else R.string.online_resign_you,
        )
        // Le relais ne connaît pas les pièces : c'est ici qu'on voit si le vainqueur pouvait mater.
        !hasMatingMaterial(position, winner) -> draw to stringResource(R.string.timeout_draw_message)
        else -> stringResource(R.string.timeout_title) to stringResource(winText(winner))
    }
}
