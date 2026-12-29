package com.mudita.chess.gameplay

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.navOptions
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Side.WHITE
import com.mudita.chess.coroutines.Dispatchers
import com.mudita.chess.gameoptions.model.DifficultyLevel
import com.mudita.chess.gameoptions.model.GameOptions
import com.mudita.chess.gameoptions.usecase.GetGameOptionsUseCase
import com.mudita.chess.gameoptions.usecase.SaveGameOptionsUseCase
import com.mudita.chess.gameplay.game.ChessBoard.Companion.COMPLETE_ROUND_MOVES_COUNT
import com.mudita.chess.gameplay.game.ChessBoardState
import com.mudita.chess.gameplay.game.ElapsedTime
import com.mudita.chess.gameplay.game.Game
import com.mudita.chess.gameplay.game.GameClock
import com.mudita.chess.gameplay.game.GameFactory
import com.mudita.chess.gameplay.game.GameStatus
import com.mudita.chess.gameplay.model.GameplayDialogType
import com.mudita.chess.gameplay.model.EndgameUi
import com.mudita.chess.gameplay.model.GameplayDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.EngineUnavailableDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.GameMenuDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.LoadingDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.NewGameOverUnreadableDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.SavedGameUnreadableDialogUi
import com.mudita.chess.gameplay.model.ParticipantUi
import com.mudita.chess.gameplay.model.SquareUi
import com.mudita.chess.games.clock.SavedClock
import com.mudita.chess.games.usecase.GetCurrentGameMovesUseCase
import com.mudita.chess.games.usecase.GetGameClockUseCase
import com.mudita.chess.games.usecase.RemoveCurrentGameUseCase
import com.mudita.chess.games.usecase.SaveCurrentGameMovesUseCase
import com.mudita.chess.games.usecase.SaveGameClockUseCase
import com.mudita.chess.gamestatistics.model.StatisticsType.DRAW
import com.mudita.chess.gamestatistics.model.StatisticsType.LOST
import com.mudita.chess.gamestatistics.model.StatisticsType.WON
import com.mudita.chess.gamestatistics.usecase.AddToGameStatisticsUseCase
import com.mudita.chess.mvvm.StateHandler
import com.mudita.chess.navigation.NavAction.NavigateTo
import com.mudita.chess.navigation.NavActionsEmitter
import com.mudita.chess.navigation.routes.GameMovesRoute
import com.mudita.chess.navigation.routes.MainRoute
import com.mudita.chess.navigation.routes.OptionsMenuRoute
import com.mudita.chess.navigation.routes.RootRoute
import com.mudita.chess.ui.model.PieceUi
import com.mudita.chess.ui.model.PositionUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.asLog
import logcat.logcat
import org.jetbrains.annotations.VisibleForTesting

internal typealias BoardUi = List<List<SquareUi>>

internal data class GameplayUiState(
    val board: BoardUi,
    val topParticipant: ParticipantUi,
    val bottomParticipant: ParticipantUi,
    val isConfirmMoveButtonVisible: Boolean,
    val isGameMovesButtonVisible: Boolean = false,
    val isUndoMoveButtonVisible: Boolean = false,
    val dialog: GameplayDialogUi? = null,
    val endgame: EndgameUi? = null,
    val isClockRunning: Boolean = false
)

internal sealed interface GameplayUiEvent {
    data object AppMinimized : GameplayUiEvent
    data object ScreenStarted : GameplayUiEvent
    data object BackButtonClicked : GameplayUiEvent
    data class DialogDismissRequested(val dialogType: GameplayDialogType) : GameplayUiEvent
    data object PauseButtonClicked : GameplayUiEvent
    data object ResumeButtonClicked : GameplayUiEvent
    data object NewGameButtonClicked : GameplayUiEvent
    data object ExitButtonClicked : GameplayUiEvent
    data object ResignButtonClicked : GameplayUiEvent
    data object DrawButtonClicked : GameplayUiEvent
    data object EndgameNewGameButtonClicked : GameplayUiEvent
    data object EndgameMainMenuButtonClicked : GameplayUiEvent
    data object EndgameUndoButtonClicked : GameplayUiEvent
    data class MoveSuggestionsSwitchToggled(val on: Boolean) : GameplayUiEvent
    data class SquareClicked(val position: PositionUi) : GameplayUiEvent
    data class ConfirmPawnPromotionClicked(val piece: PieceUi) : GameplayUiEvent
    data object ConfirmMoveButtonClicked : GameplayUiEvent
    data object GameMovesButtonClicked : GameplayUiEvent
    data object UndoMoveButtonClicked : GameplayUiEvent
    data object SavedGameDiscardClicked : GameplayUiEvent
    data object SavedGameStartNewClicked : GameplayUiEvent
}

@Suppress("TooManyFunctions", "LongParameterList")
internal class GameplayViewModel(
    args: GameplayRouteProvider,
    savedStateHandle: SavedStateHandle,
    private val mapper: GameplayMapper,
    private val uiEvents: GameplayUiEvents,
    private val getGameOptionsUseCase: GetGameOptionsUseCase,
    private val saveGameOptionsUseCase: SaveGameOptionsUseCase,
    private val getCurrentGameMovesUseCase: GetCurrentGameMovesUseCase,
    private val saveCurrentGameMovesUseCase: SaveCurrentGameMovesUseCase,
    private val removeCurrentGameUseCase: RemoveCurrentGameUseCase,
    private val addToGameStatisticsUseCase: AddToGameStatisticsUseCase,
    private val getGameClockUseCase: GetGameClockUseCase,
    private val saveGameClockUseCase: SaveGameClockUseCase,
    private val elapsedTime: ElapsedTime,
    private val dispatchers: Dispatchers,
    gameFactory: GameFactory
) : ViewModel(),
    NavActionsEmitter by NavActionsEmitter() {

    private val game: Game
    private val topSide: Side
    private val bottomSide: Side
    private val isTwoPlayerMode: Boolean = args.value.isTwoPlayerMode

    private var gameOptions = GameOptions(
        isPlayerWhite = args.value.isPlayerWhite,
        isMoveSuggestionsOn = false,
        difficultyLevel = DifficultyLevel(1),
        isTwoPlayerMode = isTwoPlayerMode
    )

    private var isFinishedGameLeft = false

    /** The result of a game ended by word is recorded as it ends, so it cannot be taken up again. */
    private var isResultRecorded = false

    /** After how many moves the computer last declined a draw: asked again only once it has moved on. */
    private var drawDeclinedAfterMoves = -1

    /** The saved game is there but could not be read: it is kept until the person discards it. */
    @Volatile
    private var isSavedGameUnreadable = false

    /** Start, on the message that a new game replaces the saved game that could not be read. */
    private val newGameOverUnreadableConfirmed = CompletableDeferred<Unit>()

    private val uiState: StateHandler<GameplayUiState>

    val states: StateFlow<GameplayUiState>
        get() = uiState.states
    val state: GameplayUiState
        get() = uiState.state

    init {
        val isNewGame = args.value.isNewGame
        val isPlayerWhite = args.value.isPlayerWhite
        val wasGameStarted = savedStateHandle.wasGameStarted()
        val isRestoringGame = !isNewGame || wasGameStarted
        if (isTwoPlayerMode) {
            bottomSide = WHITE
            topSide = Side.BLACK
            game = gameFactory.createTwoPlayerLocal(
                isPiecesPositionReady = !isRestoringGame,
                uiEvents = uiEvents
            )
        } else {
            bottomSide = if (isPlayerWhite) WHITE else Side.BLACK
            topSide = bottomSide.flip()
            game = gameFactory.createPlayerVsComputer(
                playerSide = bottomSide,
                isPiecesPositionReady = !isRestoringGame,
                uiEvents = uiEvents
            )
        }
        uiState = StateHandler(initialUiState(game.board.state, isRestoringGame))

        setupUiLifecycleCollection()
        collectEvents(
            merge(uiEvents.engineUnavailableDismissals, uiEvents.savedGameKeepClicks, uiEvents.backClicks)
        ) {
            if (isSavedGameUnreadable || game.isEngineUnavailable) backToMenuUnderneath()
        }
        collectEvents(uiEvents.savedGameDiscardClicks) {
            if (isSavedGameUnreadable) {
                removeCurrentGameUseCase()
                backToMenuUnderneath()
            }
        }
        collectEvents(uiEvents.savedGameStartNewClicks) {
            if (isSavedGameUnreadable) newGameOverUnreadableConfirmed.complete(Unit)
        }
        viewModelScope.launch {
            joinAll(loadOptionsAndSetupGame(), loadSavedGame())
            hideLoadingIfShown()

            if (isSavedGameUnreadable && !isRestoringGame) {
                // A new game was asked for, but there is only one saved game and the new one would
                // be saved over it. Ask first: Start deletes it and goes on, Keep (or Back) goes
                // back to the menu and leaves it in place.
                showNewGameOverUnreadable()
                awaitOrCleanup { newGameOverUnreadableConfirmed.await() }
                removeCurrentGameUseCase()
                    .onFailure { logcat { "Failed to remove the unreadable game. ${it.asLog()}" } }
                isSavedGameUnreadable = false
                hideNewGameOverUnreadable()
            }

            if (isSavedGameUnreadable) {
                // Nothing to play: say so, and wait for Keep (or Back) or Discard. Nothing is
                // started, so nothing is saved over the game that could not be read.
                showSavedGameUnreadable()
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        game.cleanup()
                    }
                }
            }

            if (game.isEngineUnavailable) {
                // No computer player on this phone. Nothing to start: say so, and wait to be sent
                // back to the menu (the dialog's button, or Back).
                showEngineUnavailable()
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        game.cleanup()
                    }
                }
            }

            val clock = if (isTwoPlayerMode) prepareClock(isRestoringGame) else null
            val started = game.start()
            if (isRestoringGame && started) {
                game.stop()
            }

            setupUiUpdates()
            clock?.let(::setupClockUpdates)
            setupUiClicksCollection()
            collectEvents(game.engineUnavailable.filter { it }) { showEngineUnavailable() }
            setupGameAutoSave(skipInitialState = isRestoringGame)

            savedStateHandle.markGameStarted()
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) {
                    game.cleanup()
                }
            }
        }
    }

    fun handleUiEvent(uiEvent: GameplayUiEvent) = viewModelScope.launch {
        uiEvents.handleUiEvent(uiEvent)
    }

    private fun setupUiUpdates() =
        combine(game.statuses(), game.board.states()) { gameStatus, boardState ->
            updateUi(gameStatus, boardState)
        }.launchIn(viewModelScope)

    private fun updateUi(
        gameStatus: GameStatus,
        boardState: ChessBoardState
    ) = uiState.updateState {
        // A computer player that cannot run outranks whatever the board would have asked.
        val dialog = if (game.isEngineUnavailable) {
            EngineUnavailableDialogUi
        } else {
            mapper.toGameplayDialogUi(
                status = gameStatus,
                sideToMove = boardState.sideToMove,
                isMoveSuggestionsOn = gameOptions.isMoveSuggestionsOn,
                isPromotionManualConfirmationRequired = boardState.isPromotionManualConfirmationRequired,
                checkInfo = boardState.checkInfo,
                endActions = mapper.toEndActions(
                    sideToMove = boardState.sideToMove,
                    movesPlayed = boardState.moves.size,
                    isTwoPlayerMode = isTwoPlayerMode,
                    isDrawDeclined = drawDeclinedAfterMoves == boardState.moves.size
                )
            )
        }
        val endgame = mapper.toEndgameUi(
            status = gameStatus,
            drawReason = game.drawReason,
            ending = game.ending,
            playerSide = bottomSide.takeUnless { isTwoPlayerMode }
        )
        val isCompleteRoundMovesCountReached = boardState.moves.size >= COMPLETE_ROUND_MOVES_COUNT
        val isUndoMovesCountReached = boardState.moves.size >= game.board.movesPerUndo
        // Only relevant in vs-computer mode: true when the computer plays White and has already made
        // the opening move, so Undo should be offered even before a full round has been completed.
        val topSideMovedFirst = topParticipant.isWhite && boardState.moves.isNotEmpty()
        copy(
            board = mapper.toBoardUi(boardState),
            // The frame means "to move", and nobody is to move in a finished game
            bottomParticipant = bottomParticipant.copy(
                isSelected = endgame == null && boardState.sideToMove == bottomSide
            ),
            topParticipant = topParticipant.copy(
                isSelected = endgame == null && boardState.sideToMove == topSide
            ),
            isConfirmMoveButtonVisible = boardState.isMoveManualConfirmationRequired,
            isGameMovesButtonVisible = isCompleteRoundMovesCountReached,
            isUndoMoveButtonVisible = game.ending == null && (isUndoMovesCountReached || topSideMovedFirst),
            dialog = dialog,
            endgame = endgame
        )
    }

    /**
     * The clock of this game, or null if it is played without one. A new game takes it from the
     * options; a game taken up again brings its own, and may have been lost on time already.
     */
    private suspend fun prepareClock(isRestoringGame: Boolean): GameClock? {
        val saved = if (isRestoringGame) {
            getGameClockUseCase()
                .onFailure { logcat { "Failed to load the clock. ${it.asLog()}" } }
                .getOrNull()
        } else {
            gameOptions.takeIf { it.isClockOn }
                ?.let { SavedClock.new(minutes = it.clockMinutes, incrementSeconds = it.clockIncrementSeconds) }
                .also { saveClock(it) }
        } ?: return null

        val clock = GameClock(saved, elapsedTime::millis)
        val movesPlayed = game.board.moves.size
        clock.onMovesPlayed(movesPlayed)
        clock.outOfTime?.let { game.endOnTime(it, movesPlayed) }
        showClock(clock, isRunning = false)
        return clock
    }

    /**
     * Keeps the clock in step with the game: it runs only while the game does, passes to the other
     * player with each move, and ends the game when a player has no time left. It is kept on every
     * move and every stop, so a game taken up again has the times it was left with.
     */
    private fun setupClockUpdates(clock: GameClock) = viewModelScope.launch {
        combine(
            game.statuses(),
            game.board.states().map { it.moves.size }.distinctUntilChanged(),
            ::Pair
        ).collectLatest { (status, movesPlayed) ->
            clock.onMovesPlayed(movesPlayed)
            val isRunning = status == GameStatus.STARTED && movesPlayed > 0
            if (isRunning) clock.run() else clock.pause()
            showClock(clock, isRunning)
            saveClock(clock.toSaved())
            while (isRunning && clock.outOfTime == null) {
                delay(GameClock.millisToNextSecond(clock.remaining(clock.sideToMove)))
                showClock(clock, isRunning = true)
            }
            val outOfTime = clock.outOfTime
            // On its own, not in here: ending the game changes its status, which would cancel this
            if (isRunning && outOfTime != null) viewModelScope.launch { game.endOnTime(outOfTime, movesPlayed) }
        }
    }

    private fun showClock(clock: GameClock, isRunning: Boolean) = uiState.updateState {
        copy(
            topParticipant = topParticipant.copy(clock = GameClock.format(clock.remaining(topSide))),
            bottomParticipant = bottomParticipant.copy(clock = GameClock.format(clock.remaining(bottomSide))),
            isClockRunning = isRunning
        )
    }

    private suspend fun saveClock(clock: SavedClock?) = saveGameClockUseCase(clock)
        .onFailure { logcat { "Failed to save the clock. ${it.asLog()}" } }

    private fun setupUiClicksCollection() {
        collectGameMovesClicks()
        collectNewGameClicks()
        collectExitGameClicks()
        collectEndgameClicks()
        collectResignAndDrawClicks()
        collectMoveSuggestionsSwitchToggles()
        collectEvents(uiEvents.undoMoveClicks) { game.undoMove() }
        collectEvents(
            merge(uiEvents.resumeClicks, uiEvents.cancelGameMenuClicks)
        ) { game.start() }
        collectEvents(
            merge(uiEvents.pauseClicks, uiEvents.backClicks)
        ) { game.stop() }
    }

    private fun setupUiLifecycleCollection() {
        collectEvents(uiEvents.screenStarts) {
            game.startIfPaused()
        }
        collectEvents(uiEvents.appMinimizes) {
            game.stop()
        }
    }

    private fun collectGameMovesClicks() = collectEvents(uiEvents.gameMovesClicks) {
        game.pause()
        val moves = mapper.toMoveArgs(game.board.movesBackup)
        emitNavAction(NavigateTo(GameMovesRoute(moves)))
    }

    private fun collectNewGameClicks() = collectEvents(uiEvents.newGameClicks) {
        game.resign()
        removeCurrentGameUseCase()
        navigateToOptionsMenu()
    }

    private fun collectExitGameClicks() = collectEvents(uiEvents.exitGameClicks) {
        game.resign()
        removeCurrentGameUseCase()
        navigateToMain()
    }

    /**
     * The three endgame buttons share one collector so that taps are handled one at a time, in
     * order. Separate collectors could run Undo and New game over each other: the result recorded
     * and the game removed, then the undone game saved back and resumed on the next launch.
     * Leaving records the result once; a second tap on the way out finds nothing left to leave.
     */
    private fun collectEndgameClicks() = collectEvents(
        merge(uiEvents.endgameNewGameMenuClicks, uiEvents.endgameMainMenuClicks, uiEvents.endgameUndoClicks)
    ) { click ->
        when (click) {
            // Undo from a finished game. Nothing is written to statistics and the current game is
            // left in place: the game is not over any more, so recording it as a loss would be a lie.
            GameplayUiEvent.EndgameUndoButtonClicked -> game.undoRoundAndResume()
            GameplayUiEvent.EndgameNewGameButtonClicked -> if (leaveFinishedGame()) navigateToOptionsMenu()
            GameplayUiEvent.EndgameMainMenuButtonClicked -> if (leaveFinishedGame()) navigateToMain()
            else -> Unit
        }
    }

    /** One collector for both, so a draw and a resignation tapped together cannot both be recorded. */
    private fun collectResignAndDrawClicks() = collectEvents(
        merge(uiEvents.resignClicks, uiEvents.drawClicks)
    ) { click ->
        if (game.board.moves.isEmpty()) return@collectEvents
        val isEnded = when {
            click == GameplayUiEvent.ResignButtonClicked ->
                game.giveUp(if (isTwoPlayerMode) game.board.sideToMove else bottomSide)
            isTwoPlayerMode || isDrawAccepted() -> game.agreeDraw()
            else -> {
                declineDraw()
                false
            }
        }
        if (isEnded) {
            isResultRecorded = true
            addGameToStatistics()
            removeCurrentGameUseCase()
        }
    }

    /**
     * The engine only names its best move and has no opinion on a draw, so the computer goes by a
     * plain rule: it agrees once the game is well on its way and it has no more pieces than the
     * player.
     */
    private fun isDrawAccepted(): Boolean =
        game.board.moves.size >= DRAW_ACCEPTED_FROM_MOVES && game.board.material(topSide) <= game.board.material(bottomSide)

    private fun declineDraw() {
        drawDeclinedAfterMoves = game.board.moves.size
        updateUi(game.status, game.board.state)
    }

    private suspend fun leaveFinishedGame(): Boolean {
        val isFinished = game.status in setOf(GameStatus.WHITE_WON, GameStatus.BLACK_WON, GameStatus.DRAW)
        if (!isFinished || isFinishedGameLeft) return false
        isFinishedGameLeft = true
        if (!isResultRecorded) {
            addGameToStatistics()
            removeCurrentGameUseCase()
        }
        return true
    }

    private fun collectMoveSuggestionsSwitchToggles() = collectEvents(uiEvents.moveSuggestionsSwitchToggles) {
        gameOptions = gameOptions.copy(isMoveSuggestionsOn = it.on)
        updateGameMenuIfShown()
        saveGameOptionsUseCase(gameOptions)
            .onFailure { logcat { "Failed to save game options. ${it.asLog()}" } }
    }

    private fun updateGameMenuIfShown() = uiState.updateState {
        if (dialog is GameMenuDialogUi) {
            copy(dialog = dialog.copy(isMoveSuggestionsOn = gameOptions.isMoveSuggestionsOn))
        } else {
            this
        }
    }

    private fun showEngineUnavailable() = uiState.updateState {
        copy(dialog = EngineUnavailableDialogUi)
    }

    private fun showSavedGameUnreadable() = uiState.updateState {
        copy(dialog = SavedGameUnreadableDialogUi)
    }

    private fun showNewGameOverUnreadable() = uiState.updateState {
        copy(dialog = NewGameOverUnreadableDialogUi)
    }

    private fun hideNewGameOverUnreadable() = uiState.updateState {
        if (dialog is NewGameOverUnreadableDialogUi) copy(dialog = null) else this
    }

    /** Waits in [block]; if the screen goes away meanwhile, the game is cleaned up as on the way out. */
    private suspend fun <T> awaitOrCleanup(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        withContext(NonCancellable) {
            game.cleanup()
        }
        throw e
    }

    /**
     * Back to the menu with the game kept as it stands, when the engine failed or the saved game
     * could not be read: neither is the player's doing, so the game is neither resigned nor
     * deleted (unless they chose Discard), and a later start or a later version can take it up.
     *
     * It goes back to the menu that is already under this screen, not a fresh one: a fresh menu
     * opens a saved game straight away, which would bring the message back for ever and leave
     * no way to a new game, two players or the statistics.
     */
    private suspend fun backToMenuUnderneath() = emitNavAction(
        NavigateTo(
            route = MainRoute,
            options = navOptions {
                popUpTo<MainRoute>()
                launchSingleTop = true
            }
        )
    )

    private fun hideLoadingIfShown() = uiState.updateState {
        if (dialog is LoadingDialogUi) copy(dialog = null) else this
    }

    private suspend fun addGameToStatistics() {
        // Statistics are framed around a single human player vs. the computer ("You played as...",
        // Won/Lost) and don't map onto two local human players sharing a device, so skip recording.
        if (isTwoPlayerMode) return

        val type = when (game.status) {
            GameStatus.WHITE_WON -> if (bottomSide == WHITE) WON else LOST
            GameStatus.BLACK_WON -> if (bottomSide == WHITE) LOST else WON

            GameStatus.DRAW -> DRAW
            else -> throw IllegalStateException("Game is not finished and has ${game.status} status")
        }
        val isPlayerWhite = bottomSide == WHITE

        logcat { "Adding $type to statistics for a $bottomSide player" }
        addToGameStatisticsUseCase(type = type, isWhitePlayer = isPlayerWhite)
            .onFailure { logcat { "Failed to save $type for a $isPlayerWhite player" } }
    }

    private fun <T> collectEvents(events: Flow<T>, processor: suspend (T) -> Unit) =
        events.onEach(processor).launchIn(viewModelScope)

    private fun CoroutineScope.loadOptionsAndSetupGame() = launch(dispatchers.io()) {
        val options = getGameOptionsUseCase()
            .onFailure { logcat { "Failed to load game options, falling-back to default. ${it.asLog()}" } }
            .getOrDefault(GameOptions.DEFAULT)
        gameOptions = gameOptions.copy(
            isMoveSuggestionsOn = options.isMoveSuggestionsOn,
            difficultyLevel = options.difficultyLevel,
            isClockOn = options.isClockOn,
            clockMinutes = options.clockMinutes,
            clockIncrementSeconds = options.clockIncrementSeconds
        )
        game.setup(options)
    }

    private fun CoroutineScope.loadSavedGame() = launch(dispatchers.io()) {
        getCurrentGameMovesUseCase()
            .onSuccess { game.loadMoves(it.orEmpty()) }
            .onFailure {
                // Kept, not deleted: most likely a reading bug that a later version can fix.
                logcat { "Failed load game moves. ${it.asLog()}" }
                isSavedGameUnreadable = true
            }
    }

    private fun setupGameAutoSave(skipInitialState: Boolean) =
        game.board.states()
            .drop(if (skipInitialState) 1 else 0)
            .map { it.moves }
            .distinctUntilChanged()
            .map { moves -> moves.map { it.toString() } }
            .onEach { saveCurrentGameMovesUseCase(it) }
            .launchIn(viewModelScope)

    private fun initialUiState(initialBoardState: ChessBoardState, isRestoringGame: Boolean): GameplayUiState {
        val isTopSelected = !isRestoringGame && initialBoardState.sideToMove == topSide
        val isBottomSelected = !isRestoringGame && initialBoardState.sideToMove == bottomSide
        val topParticipant = if (isTwoPlayerMode) {
            mapper.toBlackParticipant(isSelected = isTopSelected)
        } else {
            mapper.toComputer(topSide, isSelected = isTopSelected)
        }
        val bottomParticipant = if (isTwoPlayerMode) {
            mapper.toWhiteParticipant(isSelected = isBottomSelected)
        } else {
            mapper.toPlayer(bottomSide, isSelected = isBottomSelected)
        }
        return GameplayUiState(
            board = mapper.toBoardUi(initialBoardState),
            topParticipant = topParticipant,
            bottomParticipant = bottomParticipant,
            isConfirmMoveButtonVisible = initialBoardState.isMoveManualConfirmationRequired,
            dialog = LoadingDialogUi.takeIf { isRestoringGame }
        )
    }

    private suspend fun navigateToMain() = emitNavAction(
        NavigateTo(
            route = MainRoute,
            options = navOptions { popUpTo<RootRoute>() }
        )
    )

    private suspend fun navigateToOptionsMenu() = emitNavAction(
        NavigateTo(
            route = OptionsMenuRoute(
                isPlayerWhite = gameOptions.isPlayerWhite,
                isMoveSuggestionsOn = gameOptions.isMoveSuggestionsOn,
                difficultyLevel = gameOptions.difficultyLevel.value,
                isTwoPlayerMode = gameOptions.isTwoPlayerMode,
                isClockOn = gameOptions.isClockOn,
                clockMinutes = gameOptions.clockMinutes,
                clockIncrementSeconds = gameOptions.clockIncrementSeconds
            ),
            options = navOptions { popUpTo<MainRoute>() }
        )
    )

    private fun SavedStateHandle.markGameStarted() =
        set(KEY_GAME_STARTED_BEFORE, true)

    private fun SavedStateHandle.wasGameStarted() =
        get<Boolean>(KEY_GAME_STARTED_BEFORE) == true

    companion object {
        @VisibleForTesting
        const val KEY_GAME_STARTED_BEFORE = "GAME_STARTED_BEFORE"

        /** Twenty moves by each side. */
        @VisibleForTesting
        const val DRAW_ACCEPTED_FROM_MOVES = 40
    }
}
