package com.mudita.chess.gameplay

import androidx.lifecycle.SavedStateHandle
import com.github.bhlangonijr.chesslib.Side.BLACK
import com.github.bhlangonijr.chesslib.Side.WHITE
import com.google.common.truth.Truth.assertThat
import com.mudita.chess.coroutines.Dispatchers
import com.mudita.chess.coroutines.MainDispatcherExtension
import com.mudita.chess.gameoptions.model.DifficultyLevel
import com.mudita.chess.gameoptions.model.GameOptions
import com.mudita.chess.gameoptions.usecase.GetGameOptionsUseCase
import com.mudita.chess.gameoptions.usecase.SaveGameOptionsUseCase
import com.mudita.chess.gameplay.GameplayUiEvent.AppMinimized
import com.mudita.chess.gameplay.GameplayUiEvent.ConfirmMoveButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.DrawButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.EndgameUndoButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.MoveSuggestionsSwitchToggled
import com.mudita.chess.gameplay.GameplayUiEvent.PauseButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.ResignButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.ResumeButtonClicked
import com.mudita.chess.gameplay.GameplayUiEvent.SquareClicked
import com.mudita.chess.gameplay.GameplayUiEvent.UndoMoveButtonClicked
import com.mudita.chess.gameplay.fixtures.TestGame
import com.mudita.chess.gameplay.game.ChessBoard
import com.mudita.chess.gameplay.model.EndgameUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.GameMenuDialogUi
import com.mudita.chess.games.clock.ClockTimes
import com.mudita.chess.games.clock.SavedClock
import com.mudita.chess.games.usecase.GetCurrentGameMovesUseCase
import com.mudita.chess.games.usecase.GetGameClockUseCase
import com.mudita.chess.games.usecase.SaveGameClockUseCase
import com.mudita.chess.navigation.routes.GameplayRoute
import com.mudita.chess.ui.model.PieceTypeUi.PAWN
import com.mudita.chess.ui.model.PieceUi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import com.mudita.chess.frontitude.R as RFrontitude
import com.mudita.chess.ui.model.PositionUi as Ui

/** A two-player game with a clock, played through the view model on the test's own time. */
@ExtendWith(MainDispatcherExtension::class)
internal class GameplayClockTest {

    private val options = GameOptions(
        isMoveSuggestionsOn = false,
        isPlayerWhite = true,
        difficultyLevel = DifficultyLevel(1),
        isTwoPlayerMode = true,
        isClockOn = true,
        clockMinutes = 5,
        clockIncrementSeconds = 2
    )
    private val saveGameOptionsUseCase: SaveGameOptionsUseCase = mockk(relaxed = true)
    private val saved = mutableListOf<SavedClock?>()
    private val saveGameClockUseCase: SaveGameClockUseCase = mockk {
        coEvery { this@mockk.invoke(any()) } answers {
            saved += firstArg<SavedClock?>()
            Result.success(Unit)
        }
    }

    private fun TestScope.game(
        gameOptions: GameOptions = options,
        restored: SavedClock? = null,
        playedMoves: List<String> = emptyList(),
        isNewGame: Boolean = true
    ): GameplayViewModel {
        val mapper = GameplayMapper()
        return GameplayViewModel(
            args = mockk {
                every { value } returns
                    GameplayRoute(isPlayerWhite = true, isNewGame = isNewGame, isTwoPlayerMode = gameOptions.isTwoPlayerMode)
            },
            savedStateHandle = SavedStateHandle(),
            mapper = mapper,
            uiEvents = GameplayUiEvents(),
            getGameOptionsUseCase = mockk<GetGameOptionsUseCase> {
                coEvery { this@mockk.invoke() } returns Result.success(gameOptions)
            },
            saveGameOptionsUseCase = saveGameOptionsUseCase,
            getCurrentGameMovesUseCase = mockk<GetCurrentGameMovesUseCase> {
                coEvery { this@mockk.invoke() } returns Result.success(playedMoves)
            },
            saveCurrentGameMovesUseCase = mockk(relaxed = true),
            removeCurrentGameUseCase = mockk(relaxed = true),
            addToGameStatisticsUseCase = mockk(relaxed = true),
            getGameClockUseCase = mockk<GetGameClockUseCase> {
                coEvery { this@mockk.invoke() } returns Result.success(restored)
            },
            saveGameClockUseCase = saveGameClockUseCase,
            elapsedTime = { testScheduler.currentTime },
            dispatchers = mockk<Dispatchers> { every { io() } returns UnconfinedTestDispatcher() },
            gameFactory = TestGame(mapper).run {
                if (gameOptions.isTwoPlayerMode) twoPlayerLocalFactory() else playerVsComputerFactory()
            }
        ).also { runCurrent() }
    }

    private fun GameplayViewModel.clocks() = state.bottomParticipant.clock to state.topParticipant.clock

    private fun TestScope.move(game: GameplayViewModel, from: Ui, to: Ui) {
        game.handleUiEvent(SquareClicked(from))
        game.handleUiEvent(SquareClicked(to))
        game.handleUiEvent(ConfirmMoveButtonClicked)
        runCurrent()
    }

    private fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun `without a clock there is no time to see and nothing is kept`() = runTest {
        val game = game(options.copy(isClockOn = false))
        move(game, Ui.E2, Ui.E4)
        pass(600_000)

        assertThat(game.clocks()).isEqualTo(null to null)
        assertThat(game.state.endgame).isNull()
        assertThat(saved).containsExactly(null)
    }

    @Test
    fun `a game against the computer has no clock`() = runTest {
        val game = game(options.copy(isTwoPlayerMode = false))

        assertThat(game.clocks()).isEqualTo(null to null)
    }

    @Test
    fun `the clock waits for the first move and then follows the moves`() = runTest {
        val game = game()
        pass(30_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "5:00")
        assertThat(game.state.isClockRunning).isFalse()

        move(game, Ui.E2, Ui.E4)
        assertThat(game.state.isClockRunning).isTrue()
        pass(10_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "4:50")

        move(game, Ui.E7, Ui.E5)
        pass(5_000)
        assertThat(game.clocks()).isEqualTo("4:55" to "4:52")
    }

    @Test
    fun `a move that is not confirmed goes on costing time`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        game.handleUiEvent(SquareClicked(Ui.E7))
        game.handleUiEvent(SquareClicked(Ui.E5))
        pass(7_000)

        assertThat(game.clocks()).isEqualTo("5:00" to "4:53")
    }

    @Test
    fun `pausing or leaving the app stops the clock and keeps it`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        pass(10_000)
        game.handleUiEvent(PauseButtonClicked)
        pass(100_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "4:50")
        assertThat(game.state.isClockRunning).isFalse()
        assertThat(saved.last()?.times).isEqualTo(ClockTimes(300_000, 290_000))

        game.handleUiEvent(ResumeButtonClicked)
        pass(1_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "4:49")

        game.handleUiEvent(AppMinimized)
        pass(100_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "4:49")
    }

    @Test
    fun `undo gives the time back`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        pass(10_000)
        move(game, Ui.E7, Ui.E5)
        pass(20_000)
        game.handleUiEvent(UndoMoveButtonClicked)
        runCurrent()

        assertThat(game.clocks()).isEqualTo("5:00" to "5:00")
        pass(1_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "4:59")
    }

    @Test
    fun `running out of time loses the game and the board takes no more moves`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        game.handleUiEvent(SquareClicked(Ui.E7))
        game.handleUiEvent(SquareClicked(Ui.E5))
        pass(299_999)
        assertThat(game.state.endgame).isNull()
        pass(1)

        assertThat(game.state.endgame).isEqualTo(EndgameUi(RFrontitude.string.chess_endingscreen_time_whitewins))
        assertThat(game.clocks()).isEqualTo("5:00" to "0:00")
        assertThat(game.state.isClockRunning).isFalse()
        assertThat(game.state.topParticipant.isSelected).isFalse()
        // The move that was not confirmed in time is off the board again
        assertThat(game.pieceAt(Ui.E7)).isEqualTo(PieceUi(PAWN, isWhite = false))
        assertThat(game.state.isConfirmMoveButtonVisible).isFalse()

        val board = game.state.board
        game.handleUiEvent(SquareClicked(Ui.D7))
        game.handleUiEvent(SquareClicked(Ui.D5))
        game.handleUiEvent(ConfirmMoveButtonClicked)
        runCurrent()
        assertThat(game.state.board).isEqualTo(board)
    }

    @Test
    fun `white can run out of time too`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        move(game, Ui.E7, Ui.E5)
        pass(300_000)

        assertThat(game.state.endgame).isEqualTo(EndgameUi(RFrontitude.string.chess_endingscreen_time_blackwins))
    }

    @Test
    fun `a loss on time cannot be undone`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        move(game, Ui.E7, Ui.E5)
        pass(300_000)
        val lost = game.state
        assertThat(lost.isUndoMoveButtonVisible).isFalse()

        game.handleUiEvent(EndgameUndoButtonClicked)
        runCurrent()

        assertThat(game.state).isEqualTo(lost)
        assertThat(game.clocks()).isEqualTo("0:00" to "5:02")
    }

    @Test
    fun `the player to move resigns, and both times stay`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        pass(10_000)
        game.handleUiEvent(PauseButtonClicked)
        runCurrent()
        assertThat((game.state.dialog as GameMenuDialogUi).endActions?.resignResId)
            .isEqualTo(RFrontitude.string.chess_gamemenu_button_blackresigns)
        game.handleUiEvent(ResignButtonClicked)
        runCurrent()

        assertThat(game.state.endgame).isEqualTo(EndgameUi(RFrontitude.string.chess_endingscreen_resigned_black))
        assertThat(game.state.dialog).isNull()
        assertThat(game.state.isUndoMoveButtonVisible).isFalse()
        assertThat(game.clocks()).isEqualTo("5:00" to "4:50")
        pass(5_000)
        assertThat(game.clocks()).isEqualTo("5:00" to "4:50")
    }

    @Test
    fun `two players agree a draw`() = runTest {
        val game = game()
        move(game, Ui.E2, Ui.E4)
        game.handleUiEvent(PauseButtonClicked)
        game.handleUiEvent(DrawButtonClicked)
        runCurrent()

        assertThat(game.state.endgame).isEqualTo(EndgameUi(RFrontitude.string.chess_endingscreen_draw_agreed))
    }

    @Test
    fun `a game taken up again has the times it was left with`() = runTest {
        val game = game(
            restored = SavedClock(
                incrementMillis = 0,
                times = ClockTimes(100_000, 200_000),
                turns = listOf(ClockTimes(300_000, 300_000), ClockTimes(300_000, 300_000), ClockTimes(300_000, 200_000))
            ),
            playedMoves = listOf("e2e4", "e7e5"),
            isNewGame = false
        )
        pass(50_000)
        assertThat(game.clocks()).isEqualTo("1:40" to "3:20")

        game.handleUiEvent(ResumeButtonClicked)
        pass(1_000)
        assertThat(game.clocks()).isEqualTo("1:39" to "3:20")
    }

    @Test
    fun `a game taken up again after it was lost on time is still lost`() = runTest {
        val game = game(
            restored = SavedClock(
                incrementMillis = 0,
                times = ClockTimes(300_000, 0),
                turns = listOf(ClockTimes(300_000, 300_000), ClockTimes(300_000, 300_000))
            ),
            playedMoves = listOf("e2e4"),
            isNewGame = false
        )

        assertThat(game.state.endgame).isEqualTo(EndgameUi(RFrontitude.string.chess_endingscreen_time_whitewins))
        assertThat(game.state.dialog).isNull()
    }

    @Test
    fun `a saved game from before there were clocks plays on without one`() = runTest {
        val game = game(restored = null, playedMoves = listOf("e2e4"), isNewGame = false)

        assertThat(game.clocks()).isEqualTo(null to null)
    }

    @Test
    fun `the move suggestions switch keeps the clock that was chosen`() = runTest {
        val game = game()
        game.handleUiEvent(MoveSuggestionsSwitchToggled(on = true))
        runCurrent()

        coVerify { saveGameOptionsUseCase(options.copy(isMoveSuggestionsOn = true)) }
    }

    @Test
    fun `a lone king is told from a king with company`() {
        val board = ChessBoard(topParticipantSide = BLACK)
        board.loadFen("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1")

        assertThat(board.hasOnlyKing(BLACK)).isTrue()
        assertThat(board.hasOnlyKing(WHITE)).isFalse()
    }

    private fun GameplayViewModel.pieceAt(position: Ui) =
        state.board.flatten().single { it.position == position }.piece
}
