@file:JvmName("OptionsMenuComposable")

package com.mudita.chess.optionsmenu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.mudita.chess.gameoptions.mapper.elo
import com.mudita.chess.gameoptions.model.DifficultyLevel
import com.mudita.chess.navigation.AppNavigator
import com.mudita.chess.navigation.NavActionsEffect
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.DifficultyLevelMinusIconClicked
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.DifficultyLevelPlusIconClicked
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.DifficultyLevelStepClicked
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.GameModeSelected
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.MoveSuggestionsSwitchToggled
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.NavigationUpClicked
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.PlayButtonClicked
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.PlayerColorSelected
import com.mudita.chess.optionsmenu.OptionsMenuUiEvent.SaveGameState
import com.mudita.chess.optionsmenu.design.ClockOptions
import com.mudita.chess.optionsmenu.design.DifficultyLevelBar
import com.mudita.chess.ui.KompaktPreview
import com.mudita.chess.ui.OnLifecycleEvent
import com.mudita.chess.ui.R
import com.mudita.chess.ui.model.TextUi
import com.mudita.chess.ui.compontent.SwitchOption
import com.mudita.chess.ui.design.AppButtonAttributes
import com.mudita.chess.ui.design.AppPrimaryButton
import com.mudita.chess.ui.design.AppSecondaryButton
import com.mudita.chess.ui.design.AppTheme
import com.mudita.chess.ui.design.AppTopAppBar
import com.mudita.chess.ui.design.AppTypography900
import com.mudita.chess.ui.design.DarkMode
import org.koin.androidx.compose.koinViewModel
import com.mudita.chess.frontitude.R as RFrontitude

@Composable
fun OptionsMenu(navigator: AppNavigator) {
    OptionsMenuInternal(
        viewModel = koinViewModel(),
        navigator = navigator
    )
}

@Composable
internal fun OptionsMenuInternal(
    viewModel: OptionsMenuViewModel,
    navigator: AppNavigator
) {
    val uiState by viewModel.states.collectAsState()
    OptionsMenuScreen(
        uiState = uiState,
        uiEvent = viewModel::handleUiEvent
    )
    NavActionsEffect(actions = viewModel.navActions, navigator = navigator)
    OnLifecycleEvent { _, event ->
        if (event == Lifecycle.Event.ON_PAUSE) {
            viewModel.handleUiEvent(SaveGameState)
        }
    }
}

/**
 * Between a heading and its buttons. With one player and the Dark mode row the page is as tall as
 * the Kompakt's screen, and at 16 dp the Play button lost the foot of its word.
 */
private val HeadingGap = 10.dp

@Composable
private fun OptionsMenuScreen(
    uiState: OptionsMenuUiState,
    uiEvent: (OptionsMenuUiEvent) -> Unit
) {
    val context = LocalContext.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { OptionsMenuTopAppBar(uiEvent) }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(top = 16.dp, bottom = 16.dp)
        ) {
            // The options scroll if larger text ever makes them too tall; Play keeps its whole height.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                GameMode(
                    isTwoPlayerMode = uiState.isTwoPlayerMode,
                    uiEvent = uiEvent
                )
                SwitchOption(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 12.dp, bottom = 16.dp),
                    text = stringResource(id = RFrontitude.string.chess_gamepausemenu_toggle_button_movesuggestions),
                    textStyle = AppTypography900.titleMedium,
                    isSwitchedOn = uiState.isMoveSuggestionsOn,
                    onSwitchToggle = { uiEvent(MoveSuggestionsSwitchToggled) }
                )
                if (DarkMode.ownSwitch(context)) SwitchOption(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 12.dp, bottom = 16.dp),
                    text = stringResource(id = R.string.settings_dark),
                    textStyle = AppTypography900.titleMedium,
                    isSwitchedOn = DarkMode.on,
                    onSwitchToggle = { DarkMode.set(context, it) }
                )
                if (uiState.isTwoPlayerMode) {
                    ClockOptions(uiState, uiEvent)
                } else {
                    PlayerColor(
                        isWhiteSelected = uiState.isWhiteSelected,
                        uiEvent = uiEvent
                    )
                    DifficultyLevel(
                        difficultyLevelStep = uiState.difficultyLevelStep,
                        difficultyLevelLabel = uiState.difficultyLevelLabel,
                        uiEvent = uiEvent
                    )
                }
            }
            AppPrimaryButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                text = stringResource(id = RFrontitude.string.chess_optionsmenu_button_play),
                size = AppButtonAttributes.Large,
                onClick = { uiEvent(PlayButtonClicked) }
            )
        }
    }
}

@Composable
private fun OptionsMenuTopAppBar(uiEvent: (OptionsMenuUiEvent) -> Unit) {
    AppTopAppBar(
        title = stringResource(id = RFrontitude.string.common_label_options),
        onNavigationIconClick = { uiEvent(NavigationUpClicked) }
    )
}

@Composable
private fun GameMode(
    isTwoPlayerMode: Boolean,
    uiEvent: (OptionsMenuUiEvent) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(
            text = stringResource(id = RFrontitude.string.chess_optionsmenu_label_gamemode),
            style = AppTypography900.titleMedium
        )
        Spacer(modifier = Modifier.height(HeadingGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AppSecondaryButton(
                modifier = Modifier.weight(1f),
                text = stringResource(id = RFrontitude.string.chess_optionsmenu_button_oneplayer),
                attributes = AppButtonAttributes(
                    borderStrokeWidth = if (!isTwoPlayerMode) 4.dp else 2.dp
                ),
                onClick = { uiEvent(GameModeSelected(isTwoPlayerMode = false)) }
            )
            Spacer(modifier = Modifier.width(8.dp))
            AppSecondaryButton(
                modifier = Modifier.weight(1f),
                text = stringResource(id = RFrontitude.string.chess_optionsmenu_button_twoplayer),
                attributes = AppButtonAttributes(
                    borderStrokeWidth = if (isTwoPlayerMode) 4.dp else 2.dp
                ),
                onClick = { uiEvent(GameModeSelected(isTwoPlayerMode = true)) }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PlayerColor(
    isWhiteSelected: Boolean,
    uiEvent: (OptionsMenuUiEvent) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(
            text = stringResource(
                id = RFrontitude.string.chess_optionsmenu_label_selectplayercolor
            ),
            style = AppTypography900.titleMedium
        )
        Spacer(modifier = Modifier.height(HeadingGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AppSecondaryButton(
                modifier = Modifier.weight(1f),
                text = stringResource(id = RFrontitude.string.common_label_white),
                // Dark mode turns every color, so it is given the other knight and shows the right one.
                iconResId = if (DarkMode.on) R.drawable.ic_knight_black_transparent else R.drawable.ic_knight_white_transparent,
                attributes = colorButtonAttributes(isSelected = isWhiteSelected),
                onClick = { uiEvent(PlayerColorSelected(isWhiteSelected = true)) }
            )
            Spacer(modifier = Modifier.width(8.dp))
            AppSecondaryButton(
                modifier = Modifier.weight(1f),
                text = stringResource(id = RFrontitude.string.common_label_black),
                iconResId = if (DarkMode.on) R.drawable.ic_knight_white_transparent else R.drawable.ic_knight_black_transparent,
                attributes = colorButtonAttributes(isSelected = !isWhiteSelected),
                onClick = { uiEvent(PlayerColorSelected(isWhiteSelected = false)) }
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/** White and Black alike, so the two sit level and the same size whichever is chosen. */
private fun colorButtonAttributes(isSelected: Boolean) = AppButtonAttributes(
    spaceBetweenIconAndText = 0.dp,
    borderStrokeWidth = if (isSelected) 4.dp else 2.dp,
    iconSize = 24.dp
)

@Composable
private fun DifficultyLevel(
    difficultyLevelStep: Int,
    difficultyLevelLabel: TextUi?,
    uiEvent: (OptionsMenuUiEvent) -> Unit
) {
    Text(
        modifier = Modifier.padding(horizontal = 12.dp),
        text = stringResource(
            id = RFrontitude.string.chess_optionsmenu_label_difficultylevel
        ),
        style = AppTypography900.titleMedium
    )
    Spacer(modifier = Modifier.height(HeadingGap))
    DifficultyLevelBar(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 11.dp),
        difficultyLevelStep = difficultyLevelStep,
        difficultyLevelLabel = difficultyLevelLabel,
        onMinusIconClick = { uiEvent(DifficultyLevelMinusIconClicked) },
        onPlusIconClick = { uiEvent(DifficultyLevelPlusIconClicked) },
        onStepClick = { uiEvent(DifficultyLevelStepClicked(step = it)) }
    )
}

@KompaktPreview
@Composable
private fun OptionsMenuScreenPreview() {
    AppTheme {
        OptionsMenuScreen(
            uiState = OptionsMenuUiState(
                isMoveSuggestionsOn = true,
                isWhiteSelected = true,
                difficultyLevelStep = 1,
                difficultyLevelLabel = TextUi.Res(
                    RFrontitude.string.chess_optionsmenu_label_beginner,
                    args = arrayOf(DifficultyLevel(1).elo())
                )
            ),
            uiEvent = {}
        )
    }
}

@KompaktPreview
@Composable
private fun OptionsMenuScreenTwoPlayerPreview() {
    AppTheme {
        OptionsMenuScreen(
            uiState = OptionsMenuUiState(isTwoPlayerMode = true, isClockOn = true, clockMinutes = 10, clockIncrementSeconds = 5),
            uiEvent = {}
        )
    }
}
