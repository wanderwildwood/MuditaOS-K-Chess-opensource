package com.mudita.chess.gameplay.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mudita.chess.gameplay.model.EndgameUi
import com.mudita.chess.gameplay.model.ParticipantUi
import com.mudita.chess.ui.R
import com.mudita.chess.ui.design.AppButtonAttributes
import com.mudita.chess.ui.design.AppIconButton
import com.mudita.chess.ui.design.AppPrimaryButton
import com.mudita.chess.ui.design.AppSecondaryButton
import com.mudita.chess.ui.design.AppTheme
import com.mudita.chess.ui.design.AppTypography900
import com.mudita.chess.ui.design.HouseTypeFloor
import com.mudita.chess.ui.design.appColorWhite
import com.mudita.chess.frontitude.R as RFrontitude

/**
 * What a finished game shows, in the strip where the game controls normally live.
 *
 * It takes the place of [BottomMenu] rather than covering the board, so the move that ended the
 * game stays where it can be looked at. Undo is the first control because it is the one that gets
 * used: taking the round back is how you find out what you should have played instead. The move
 * list follows it, as it does in play.
 */
@Composable
internal fun EndgameMenu(
    isUndoButtonVisible: Boolean,
    onUndoButtonClicked: () -> Unit,
    isGameMovesButtonVisible: Boolean,
    onGameMovesButtonClicked: () -> Unit,
    onNewGameButtonClicked: () -> Unit,
    onMainMenuButtonClicked: () -> Unit,
    modifier: Modifier
) {
    // Matched to the confirm-move button in BottomMenu, so the strip keeps the same weight when
    // a game ends as it had while the game was being played.
    val buttonAttributes = AppButtonAttributes(
        height = 48.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        cornerRadius = 8.dp,
        textStyle = AppTypography900.labelSmall,
        isLabelShrunkToFit = true
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        // A game restored from a stored position has no moves behind it, so there is nothing to
        // take back and no reason to offer the control.
        if (isUndoButtonVisible) {
            EndgameIconButton(
                iconResId = R.drawable.ic_undo,
                contentDescription = stringResource(RFrontitude.string.chess_cd_undo),
                onClick = onUndoButtonClicked
            )
        }
        // The move list stays reachable after any ending: how a game ended is something to read
        // back, and a drawn game is the one where it is least obvious.
        if (isGameMovesButtonVisible) {
            EndgameIconButton(
                modifier = Modifier.padding(start = 6.dp),
                iconResId = R.drawable.ic_history,
                contentDescription = stringResource(RFrontitude.string.chess_listofmoves_screentitle_listofmoves),
                onClick = onGameMovesButtonClicked
            )
        }
        // Undo sits hard left where the in-play undo button is, and the actions that end this
        // game sit right where Confirm move does. Nothing moves position when a game finishes.
        // The two share what Undo leaves. The icon buttons are narrower here than in play, and the
        // labels shrink, so that "Main menu" and "New game" each keep to one line.
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppSecondaryButton(
                modifier = Modifier.weight(1f, fill = false),
                text = stringResource(id = RFrontitude.string.chess_endingscreen_dialog_button_mainmenu),
                attributes = buttonAttributes,
                onClick = onMainMenuButtonClicked
            )
            AppPrimaryButton(
                modifier = Modifier.weight(1f, fill = false),
                text = stringResource(id = RFrontitude.string.chess_endingscreen_dialog_button_newgame),
                size = buttonAttributes,
                onClick = onNewGameButtonClicked
            )
        }
    }
}

@Composable
private fun EndgameIconButton(
    iconResId: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppIconButton(
        modifier = modifier.border(
            border = BorderStroke(
                width = 2.dp,
                color = ButtonDefaults.buttonColors().containerColor
            ),
            shape = RoundedCornerShape(8.dp)
        ),
        touchAreaPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
        iconResId = iconResId,
        contentDescription = contentDescription,
        onClick = onClick
    )
}

/**
 * The result, shown where the turn indicator sits during play.
 *
 * That strip answers "what is the state of this game" while it is being played, and a finished
 * game is still an answer to that question - whereas "WHITE" next to a board nobody can move on
 * is not. Same height and weight as the indicator it stands in for, minus the dashed frame, which
 * means "to move" and would be a lie here.
 *
 * In a game with a clock it keeps the [participant]'s time where it was, so both times can still
 * be read after the game.
 */
@Composable
internal fun EndgameResult(
    endgame: EndgameUi,
    participant: ParticipantUi,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .then(if (participant.clock == null) Modifier else Modifier.padding(horizontal = 12.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (participant.clock != null) {
            ParticipantIcon(participant)
            Spacer(modifier = Modifier.width(8.dp))
        }
        // One line, shrinking to fit: the strip is a fixed height, so a long translation such as
        // "ZWART HEEFT GEWONNEN!" would otherwise wrap and lose its second line.
        val style = AppTypography900.displaySmall
        BasicText(
            modifier = if (participant.clock == null) Modifier else Modifier.weight(1f),
            text = stringResource(id = endgame.resultResId),
            style = style.merge(color = LocalContentColor.current),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = HouseTypeFloor, maxFontSize = style.fontSize)
        )
        participant.clock?.let { ParticipantClock(it) }
    }
}

@Preview
@Composable
private fun EndgameMenuPreview() {
    AppTheme {
        EndgameMenu(
            modifier = Modifier
                .fillMaxWidth()
                .background(appColorWhite),
            isUndoButtonVisible = true,
            onUndoButtonClicked = {},
            isGameMovesButtonVisible = true,
            onGameMovesButtonClicked = {},
            onNewGameButtonClicked = {},
            onMainMenuButtonClicked = {}
        )
    }
}
