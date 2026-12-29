package com.mudita.chess.optionsmenu.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mudita.chess.optionsmenu.ClockUiEvent.ClockIncrementMinusClicked
import com.mudita.chess.optionsmenu.ClockUiEvent.ClockIncrementPlusClicked
import com.mudita.chess.optionsmenu.ClockUiEvent.ClockMinusClicked
import com.mudita.chess.optionsmenu.ClockUiEvent.ClockPlusClicked
import com.mudita.chess.optionsmenu.ClockUiEvent.ClockSwitchToggled
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent
import com.mudita.chess.optionsmenu.OptionsMenuUiState
import com.mudita.chess.ui.R
import com.mudita.chess.ui.compontent.SwitchOption
import com.mudita.chess.ui.design.AppIconButton
import com.mudita.chess.ui.design.AppTypography500
import com.mudita.chess.ui.design.AppTypography900
import com.mudita.chess.frontitude.R as RFrontitude

/** The clock of a two-player game: on or off, minutes each, and seconds given back after each move. */
@Composable
internal fun ClockOptions(uiState: OptionsMenuUiState, uiEvent: (OptionsMenuUiEvent) -> Unit) {
    SwitchOption(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 12.dp, bottom = 16.dp),
        text = stringResource(RFrontitude.string.chess_optionsmenu_clock),
        textStyle = AppTypography900.titleMedium,
        isSwitchedOn = uiState.isClockOn,
        onSwitchToggle = { uiEvent(ClockSwitchToggled) }
    )
    if (uiState.isClockOn) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            ClockRow(
                label = stringResource(RFrontitude.string.chess_optionsmenu_clock_each),
                value = stringResource(RFrontitude.string.chess_optionsmenu_clock_minutes, uiState.clockMinutes),
                minusDescription = stringResource(RFrontitude.string.chess_cd_clock_less),
                plusDescription = stringResource(RFrontitude.string.chess_cd_clock_more),
                onMinus = { uiEvent(ClockMinusClicked) },
                onPlus = { uiEvent(ClockPlusClicked) }
            )
            ClockRow(
                label = stringResource(RFrontitude.string.chess_optionsmenu_clock_increment),
                value = stringResource(RFrontitude.string.chess_optionsmenu_clock_seconds, uiState.clockIncrementSeconds),
                minusDescription = stringResource(RFrontitude.string.chess_cd_increment_less),
                plusDescription = stringResource(RFrontitude.string.chess_cd_increment_more),
                onMinus = { uiEvent(ClockIncrementMinusClicked) },
                onPlus = { uiEvent(ClockIncrementPlusClicked) }
            )
            Text(
                modifier = Modifier.padding(top = 8.dp),
                text = stringResource(RFrontitude.string.chess_optionsmenu_clock_note),
                style = AppTypography500.labelSmall
            )
        }
    }
}

@Composable
private fun ClockRow(
    label: String,
    value: String,
    minusDescription: String,
    plusDescription: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            text = label,
            style = AppTypography900.titleMedium
        )
        StepButton(R.drawable.ic_minus_circle_border, minusDescription, onMinus)
        // One width for every value, so the buttons stay under the thumb while the number changes
        Text(
            modifier = Modifier.widthIn(min = 72.dp),
            text = value,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = AppTypography500.labelSmall
        )
        StepButton(R.drawable.ic_plus_circle_border, plusDescription, onPlus)
    }
}

@Composable
private fun StepButton(iconResId: Int, contentDescription: String, onClick: () -> Unit) = AppIconButton(
    onClick = onClick,
    contentDescription = contentDescription,
    iconSize = 21.75.dp,
    iconResId = iconResId,
    touchAreaPadding = PaddingValues(0.dp)
)
