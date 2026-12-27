package com.proxy.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.proxy.app.R
import com.proxy.core.agent.KeyOption
import com.proxy.core.agent.Note
import com.proxy.core.agent.Reason
import kotlin.math.roundToInt

@Composable
fun words(note: Note): String = when (note) {
    Note.Connected -> stringResource(R.string.note_connected)
    is Note.Heard -> stringResource(R.string.note_heard, note.text)
    is Note.Pressed -> stringResource(R.string.note_pressed, note.key.char.toString(), percent(note.chance))
    is Note.BestGuess -> when (val option = note.option) {
        is KeyOption.Press -> stringResource(R.string.note_guess_key, option.key.char.toString(), percent(note.chance))
        KeyOption.Wait -> stringResource(R.string.note_guess_wait, percent(note.chance))
        KeyOption.NoneFit -> stringResource(R.string.note_guess_none, percent(note.chance))
    }
    is Note.NeedsUser -> words(note.reason)
    is Note.UserPressed -> stringResource(R.string.note_user_pressed, note.key.char.toString())
    Note.PersonAnswered -> stringResource(R.string.person_title)
    Note.UserTookOver -> stringResource(R.string.note_took_over)
    Note.UserHandedBack -> stringResource(R.string.note_handed_back)
    Note.Ended -> stringResource(R.string.state_ended)
}

@Composable
fun words(reason: Reason): String = when (reason) {
    Reason.PrivateDetails -> stringResource(R.string.reason_private)
    Reason.SameMenuAgain -> stringResource(R.string.reason_same_menu)
    Reason.NothingLeftToTry -> stringResource(R.string.reason_nothing_left)
    Reason.NotSure -> stringResource(R.string.reason_not_sure)
    Reason.CostsMoney -> stringResource(R.string.reason_costs_money)
    is Reason.Trouble -> reason.message
}

private fun percent(chance: Double): Int = (chance * 100).roundToInt()
