package com.mudita.chess.gameplay.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mudita.chess.gameplay.model.GameEndActionsUi
import com.mudita.chess.ui.compontent.SwitchOption
import com.mudita.chess.ui.design.AppArmedSecondaryButton
import com.mudita.chess.ui.design.AppButtonAttributes
import com.mudita.chess.ui.design.AppPrimaryButton
import com.mudita.chess.ui.design.AppTheme
import com.mudita.chess.ui.design.AppTypography500
import com.mudita.chess.ui.design.AppTypography900
import com.mudita.chess.frontitude.R as RFrontitude

@Composable
internal fun GameMenuDialog(
    isMoveSuggestionsOn: Boolean,
    onResumeClick: () -> Unit,
    onNewGameClick: () -> Unit,
    onExitClick: () -> Unit,
    endActions: GameEndActionsUi?,
    onResignClick: () -> Unit,
    onDrawClick: () -> Unit,
    onMoveSuggestionsSwitchToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        HorizontalDivider(
            modifier = Modifier.fillMaxWidth(),
            thickness = 3.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(color = MaterialTheme.colorScheme.secondary)
        ) {
            Content(
                isMoveSuggestionsOn = isMoveSuggestionsOn,
                onResumeClick = onResumeClick,
                onNewGameClick = onNewGameClick,
                onExitClick = onExitClick,
                endActions = endActions,
                onResignClick = onResignClick,
                onDrawClick = onDrawClick,
                onMoveSuggestionsSwitchToggle = onMoveSuggestionsSwitchToggle
            )
        }
    }
}

@Composable
private fun Content(
    isMoveSuggestionsOn: Boolean,
    onResumeClick: () -> Unit,
    onNewGameClick: () -> Unit,
    onExitClick: () -> Unit,
    endActions: GameEndActionsUi?,
    onResignClick: () -> Unit,
    onDrawClick: () -> Unit,
    onMoveSuggestionsSwitchToggle: (Boolean) -> Unit
) {
    Spacer(modifier = Modifier.height(20.dp))
    Title()
    Spacer(modifier = Modifier.height(24.dp))
    Options(
        isMoveSuggestionsOn = isMoveSuggestionsOn,
        onResumeClick = onResumeClick,
        onNewGameClick = onNewGameClick,
        onExitClick = onExitClick,
        endActions = endActions,
        onResignClick = onResignClick,
        onDrawClick = onDrawClick,
        onMoveSuggestionsSwitchToggle = onMoveSuggestionsSwitchToggle
    )
}

@Composable
private fun Title() =
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(id = RFrontitude.string.maps_common_screentitle_menu),
        textAlign = TextAlign.Center,
        style = AppTypography900.titleMedium
    )

@Composable
private fun Options(
    isMoveSuggestionsOn: Boolean,
    onResumeClick: () -> Unit,
    onNewGameClick: () -> Unit,
    onExitClick: () -> Unit,
    endActions: GameEndActionsUi?,
    onResignClick: () -> Unit,
    onDrawClick: () -> Unit,
    onMoveSuggestionsSwitchToggle: (Boolean) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ResumeButton { onResumeClick() }
        // All of these end the game in progress, so each asks with a second tap.
        if (endActions != null) {
            Spacer(modifier = Modifier.height(16.dp))
            EndActions(endActions, onResignClick, onDrawClick)
        }
        Spacer(modifier = Modifier.height(16.dp))
        ArmedButton(
            text = stringResource(id = RFrontitude.string.chess_endingscreen_dialog_button_newgame),
            onClick = onNewGameClick
        )
        Spacer(modifier = Modifier.height(16.dp))
        ArmedButton(
            text = stringResource(id = RFrontitude.string.common_button_exit),
            onClick = onExitClick
        )
        Spacer(modifier = Modifier.height(8.dp))
        SwitchOption(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, bottom = 16.dp),
            text = stringResource(id = RFrontitude.string.chess_gamepausemenu_toggle_button_movesuggestions),
            textStyle = AppTypography900.labelMedium,
            isSwitchedOn = isMoveSuggestionsOn,
            onSwitchToggle = onMoveSuggestionsSwitchToggle
        )
    }
}

@Composable
private fun ResumeButton(onResumeClick: () -> Unit) {
    AppPrimaryButton(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        text = stringResource(id = RFrontitude.string.common_button_resume),
        size = buttonAttributes(),
        onClick = onResumeClick
    )
}

@Composable
private fun EndActions(
    endActions: GameEndActionsUi,
    onResignClick: () -> Unit,
    onDrawClick: () -> Unit
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    ArmedButton(
        modifier = Modifier.weight(1f),
        text = stringResource(id = endActions.resignResId),
        armedText = stringResource(id = RFrontitude.string.chess_common_button_tapagain_short),
        onClick = onResignClick
    )
    if (endActions.isDrawDeclined) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(id = endActions.drawResId),
            textAlign = TextAlign.Center,
            style = AppTypography500.labelSmall
        )
    } else {
        ArmedButton(
            modifier = Modifier.weight(1f),
            text = stringResource(id = endActions.drawResId),
            armedText = stringResource(id = RFrontitude.string.chess_common_button_tapagain_short),
            onClick = onDrawClick
        )
    }
}

@Composable
private fun ArmedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp),
    armedText: String = stringResource(RFrontitude.string.chess_common_button_tapagain, text)
) {
    AppArmedSecondaryButton(
        modifier = modifier,
        text = text,
        attributes = buttonAttributes(),
        armedText = armedText,
        onConfirm = onClick
    )
}

@Composable
private fun buttonAttributes() =
    AppButtonAttributes(
        height = 48.dp,
        textStyle = AppTypography900.labelLarge
    )

@Preview
@Composable
private fun GameMenuPreview() = AppTheme {
    Box {
        GameMenuDialog(
            modifier = Modifier.fillMaxWidth(),
            isMoveSuggestionsOn = true,
            onResumeClick = {},
            onNewGameClick = {},
            onExitClick = {},
            endActions = GameEndActionsUi(
                resignResId = RFrontitude.string.chess_gamemenu_button_resign,
                drawResId = RFrontitude.string.chess_gamemenu_button_offerdraw
            ),
            onResignClick = {},
            onDrawClick = {},
            onMoveSuggestionsSwitchToggle = {}
        )
    }
}
