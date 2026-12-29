package com.mudita.chess.gameplay.design

import com.mudita.chess.ui.design.DarkMode
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mudita.chess.gameplay.model.ParticipantUi
import com.mudita.chess.ui.R
import com.mudita.chess.ui.design.AppTheme
import com.mudita.chess.ui.design.AppTypography900
import com.mudita.chess.ui.design.appColorWhite
import com.mudita.chess.frontitude.R as RFrontitude

@Composable
internal fun Participant(
    participant: ParticipantUi,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.height(50.dp),
        contentAlignment = Alignment.Center
    ) {
        if (participant.isSelected) {
            Image(
                painter = painterResource(id = R.drawable.frame_dashed),
                contentScale = ContentScale.FillBounds,
                contentDescription = null
            )
        }
        Row(
            modifier = if (participant.clock == null) Modifier else Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            ParticipantIcon(participant)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                modifier = if (participant.clock == null) Modifier else Modifier.weight(1f),
                text = stringResource(id = participant.nameResId),
                style = AppTypography900.displaySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (participant.clock != null) {
                ParticipantClock(participant.clock)
            }
        }
    }
}

@Composable
internal fun ParticipantIcon(participant: ParticipantUi) = Image(
    modifier = Modifier.size(34.dp),
    painter = painterResource(id = getParticipantIconResId(participant)),
    contentDescription = null
)

/** The time left, in digits of one width, so the rest of it stands still as a second passes. */
@Composable
internal fun ParticipantClock(clock: String) = Text(
    modifier = Modifier.padding(start = 8.dp),
    text = clock,
    style = AppTypography900.displaySmall.copy(fontFeatureSettings = "tnum"),
    maxLines = 1
)

@Composable
@DrawableRes
private fun getParticipantIconResId(participant: ParticipantUi) =
    // Dark mode turns every color, so it is given the other knight and shows the right one.
    when {
        DarkMode.on -> if (participant.isWhite) R.drawable.ic_knight_black_outline_white else R.drawable.ic_knight_white_outline_black
        participant.isWhite -> R.drawable.ic_knight_white_outline_black
        else -> R.drawable.ic_knight_black_no_outline
    }

@Preview
@Composable
private fun ParticipantPreview() = AppTheme {
    Column {
        Participant(
            modifier = Modifier
                .background(appColorWhite)
                .padding(8.dp),
            participant = ParticipantUi(
                nameResId = RFrontitude.string.common_label_computer,
                isWhite = true,
                isSelected = true
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        Participant(
            modifier = Modifier
                .background(appColorWhite)
                .padding(8.dp),
            participant = ParticipantUi(
                nameResId = RFrontitude.string.common_label_you,
                isWhite = false,
                isSelected = false
            )
        )
    }
}
