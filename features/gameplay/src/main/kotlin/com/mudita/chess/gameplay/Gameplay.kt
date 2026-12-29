package com.mudita.chess.gameplay

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle.Event.ON_START
import androidx.lifecycle.Lifecycle.Event.ON_STOP
import com.github.bhlangonijr.chesslib.Side.BLACK
import com.mudita.chess.gameplay.GameplayUiEvent.AppMinimized
import com.mudita.chess.gameplay.GameplayUiEvent.BackButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.ConfirmMoveButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.EndgameMainMenuButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.EndgameNewGameButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.EndgameUndoButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.GameMovesButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.PauseButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.ScreenStarted
import com.mudita.chess.gameplay.GameplayUiEvent.SquareClicked
import com.mudita.chess.gameplay.GameplayUiEvent.UndoMoveButtonClicked
import com.mudita.chess.gameplay.design.Board
import com.mudita.chess.gameplay.design.BottomMenu
import com.mudita.chess.gameplay.design.EndgameMenu
import com.mudita.chess.gameplay.design.EndgameResult
import com.mudita.chess.gameplay.design.GameplayDialog
import com.mudita.chess.gameplay.design.Participant
import com.mudita.chess.gameplay.game.ChessBoard
import com.mudita.chess.gameplay.model.ParticipantUi
import com.mudita.chess.navigation.AppNavigator
import com.mudita.chess.navigation.NavActionsEffect
import com.mudita.chess.ui.KompaktPreview
import com.mudita.chess.ui.OnLifecycleEvent
import com.mudita.chess.ui.design.AppTheme
import org.koin.androidx.compose.koinViewModel
import com.mudita.chess.frontitude.R as RFrontitude

@Composable
fun Gameplay(
    navigator: AppNavigator
) {
    GameplayInternal(
        navigator = navigator,
        viewModel = koinViewModel()
    )
}

@Composable
private fun GameplayInternal(
    navigator: AppNavigator,
    viewModel: GameplayViewModel
) {
    val uiState by viewModel.states.collectAsState()
    GameplayScreen(
        uiState = uiState,
        uiEvent = viewModel::handleUiEvent
    )
    // A clock that runs is being watched: the screen going dark would stop the game mid-thought
    val view = LocalView.current
    DisposableEffect(view, uiState.isClockRunning) {
        view.keepScreenOn = uiState.isClockRunning
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { viewModel.handleUiEvent(BackButtonClicked) }
    NavActionsEffect(
        actions = viewModel.navActions,
        navigator = navigator
    )
    OnLifecycleEvent { _, event ->
        if (event == ON_START) {
            viewModel.handleUiEvent(ScreenStarted)
        }
    }
    // assumptions: single activity application
    OnLifecycleEvent((LocalActivity.current as ComponentActivity)) { _, event ->
        if (event == ON_STOP) {
            viewModel.handleUiEvent(AppMinimized)
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun GameplayScreen(
    uiState: GameplayUiState,
    uiEvent: (GameplayUiEvent) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { contentPadding ->
        var boardBounds by remember {
            mutableStateOf(Rect(0f, 0f, 0f, 0f))
        }
        Box {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
            ) {
                Participant(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    participant = uiState.topParticipant
                )
                Board(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned {
                            boardBounds = it.boundsInRoot()
                        },
                    board = uiState.board,
                    onSquareClick = { uiEvent(SquareClicked(position = it)) }
                )
                val endgame = uiState.endgame
                if (endgame != null) {
                    EndgameResult(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        endgame = endgame,
                        participant = uiState.bottomParticipant
                    )
                } else {
                    Participant(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        participant = uiState.bottomParticipant
                    )
                }
                // A finished game replaces the controls rather than covering the board with a
                // card, so the move that ended it stays visible while you decide what to do.
                if (endgame != null) {
                    EndgameMenu(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        isUndoButtonVisible = uiState.isUndoMoveButtonVisible,
                        onUndoButtonClicked = { uiEvent(EndgameUndoButtonClicked) },
                        isGameMovesButtonVisible = uiState.isGameMovesButtonVisible,
                        onGameMovesButtonClicked = { uiEvent(GameMovesButtonClicked) },
                        onNewGameButtonClicked = { uiEvent(EndgameNewGameButtonClicked) },
                        onMainMenuButtonClicked = { uiEvent(EndgameMainMenuButtonClicked) }
                    )
                } else {
                    BottomMenu(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        onPauseButtonClick = { uiEvent(PauseButtonClicked) },
                        isConfirmMoveButtonVisible = uiState.isConfirmMoveButtonVisible,
                        onConfirmMoveButtonClicked = { uiEvent(ConfirmMoveButtonClicked) },
                        isGameMovesButtonVisible = uiState.isGameMovesButtonVisible,
                        onGameMovesButtonClicked = { uiEvent(GameMovesButtonClicked) },
                        isUndoMoveButtonVisible = uiState.isUndoMoveButtonVisible,
                        onUndoMoveButtonClicked = { uiEvent(UndoMoveButtonClicked) }
                    )
                }
            }
            if (!boardBounds.isEmpty) {
                uiState.dialog?.let {
                    GameplayDialog(
                        boardBounds = boardBounds,
                        dialog = it,
                        uiEvent = uiEvent
                    )
                }
            }
        }
    }
}

@KompaktPreview
@Composable
private fun GameplayScreenPreview() = AppTheme {
    val mapper = GameplayMapper()
    GameplayScreen(
        uiState = GameplayUiState(
            board = mapper.toBoardUi(ChessBoard(topParticipantSide = BLACK).state),
            topParticipant = ParticipantUi(
                nameResId = RFrontitude.string.common_label_computer,
                isWhite = false,
                isSelected = false
            ),
            bottomParticipant = ParticipantUi(
                nameResId = RFrontitude.string.common_label_you,
                isWhite = true,
                isSelected = true
            ),
            isConfirmMoveButtonVisible = true,
            isGameMovesButtonVisible = true,
            isUndoMoveButtonVisible = true,
            dialog = null
        ),
        uiEvent = {}
    )
}
