package com.mudita.chess.gameplay.game

import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Side.BLACK
import com.github.bhlangonijr.chesslib.Side.WHITE
import com.mudita.chess.engine.EngineUnavailableException
import com.mudita.chess.gameoptions.model.GameOptions
import com.mudita.chess.gameplay.game.GameStatus.BLACK_WON
import com.mudita.chess.gameplay.game.GameStatus.CREATED
import com.mudita.chess.gameplay.game.GameStatus.DESTROYED
import com.mudita.chess.gameplay.game.GameStatus.DRAW
import com.mudita.chess.gameplay.game.GameStatus.PAUSED
import com.mudita.chess.gameplay.game.GameStatus.RESIGNED
import com.mudita.chess.gameplay.game.GameStatus.STARTED
import com.mudita.chess.gameplay.game.GameStatus.STOPPED
import com.mudita.chess.gameplay.game.GameStatus.WHITE_WON
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import logcat.logcat
import kotlin.coroutines.coroutineContext

internal enum class GameStatus {
    CREATED,
    STARTED,
    PAUSED,
    STOPPED,
    WHITE_WON,
    BLACK_WON,
    DRAW,
    RESIGNED,
    DESTROYED
}

@Suppress("TooManyFunctions")
internal class Game(
    val board: ChessBoard,
    private val whiteParticipant: Participant,
    private val blackParticipant: Participant,
    private val ioDispatcher: CoroutineDispatcher
) {

    private val _status = MutableStateFlow(CREATED)

    val status: GameStatus
        get() = _status.value

    private var gameJob: Job? = null

    /**
     * The participant the game loop is waiting on. Undo is routed here, once per tap, rather than
     * broadcast: in 2-player mode both participants are human and hear every tap, and because undo
     * changes whose turn it is, the second one to hear the tap would take it as its own and undo a
     * second move.
     */
    @Volatile
    private var participantToMove: Participant? = null

    private val _engineUnavailable = MutableStateFlow(false)

    /**
     * True once the computer player cannot be run: its engine would not start, or stopped
     * answering. The game is left where it is, with nobody to move, and the screen says so.
     */
    val isEngineUnavailable: Boolean
        get() = _engineUnavailable.value

    val engineUnavailable: Flow<Boolean>
        get() = _engineUnavailable

    suspend fun setup(options: GameOptions) = withContext(ioDispatcher) {
        try {
            whiteParticipant.setup(options)
            blackParticipant.setup(options)
        } catch (ex: EngineUnavailableException) {
            logcat { "No computer player: $ex" }
            _engineUnavailable.value = true
        }
    }

    /** Why the game was drawn, or null if it was not. */
    val drawReason: DrawReason?
        get() = board.drawReason

    /** How the game ended off the board, or null if it goes on or the board ended it. */
    @Volatile
    var ending: GameEnding? = null
        private set

    suspend fun loadMoves(moves: List<String>) = withContext(ioDispatcher) {
        board.loadMoves(moves)
        board.endgameStatus?.let { setStatus(it) }
    }

    suspend fun start(): Boolean =
        if (status in setOf(CREATED, STOPPED)) {
            gameJob = startGame()
            setStatus(STARTED)
            true
        } else {
            false
        }

    /**
     * Take back the last round from a finished game and carry on playing.
     *
     * The game loop exits the moment the board reaches an endgame, which is why the ordinary
     * undo button stops working once a game is decided: no participant is waiting for it any
     * more. Undoing the round and starting a fresh loop puts the position back to before the
     * losing move with the same side to move, which is the point of undo for someone studying a
     * game rather than trying to win one.
     *
     * Only a game the board ended can be taken up again. Undo after a loss on time would hand the
     * time back too, and a game the players ended themselves is over.
     */
    suspend fun undoRoundAndResume(): Boolean =
        if (ending == null && status in setOf(WHITE_WON, BLACK_WON, DRAW)) {
            withContext(ioDispatcher) { board.undoRound() }
            gameJob = startGame()
            setStatus(STARTED)
            true
        } else {
            false
        }

    /**
     * [side] has run out of time after [movesPlayed] moves. The other player wins, unless nothing
     * but their king is left to win with: that is a draw.
     *
     * A move can be confirmed in the very moment the time runs out. Then the move counts, and the
     * game goes on (or has ended on the board); the clock looks again for the next player.
     */
    suspend fun endOnTime(side: Side, movesPlayed: Int) {
        if (status !in setOf(CREATED, STARTED)) return
        val wasStarted = status == STARTED
        stopGame()
        // Paused or left while the loop was stopping: the clock is looked at again when play goes on
        if (status !in setOf(CREATED, STARTED)) return
        val endgameStatus = board.endgameStatus
        when {
            endgameStatus != null -> setStatus(endgameStatus)
            board.moves.size != movesPlayed -> if (wasStarted) gameJob = startGame()
            else -> {
                endOffTheBoard(
                    ending = GameEnding.ON_TIME,
                    status = if (board.hasOnlyKing(side.flip())) DRAW else wonBy(side.flip())
                )
            }
        }
    }

    /** [side] gives the game up, and the other player wins it. */
    suspend fun giveUp(side: Side): Boolean = endByPlayers(GameEnding.RESIGNED, wonBy(side.flip()))

    /** Both players leave it at a draw. */
    suspend fun agreeDraw(): Boolean = endByPlayers(GameEnding.DRAW_AGREED, DRAW)

    private suspend fun endByPlayers(ending: GameEnding, status: GameStatus): Boolean {
        if (this.status !in setOf(STARTED, PAUSED, STOPPED) || board.isEndgame) return false
        stopGame()
        // The last move may have been confirmed, and have ended the game, while the loop stopped
        val endgameStatus = board.endgameStatus
        if (endgameStatus != null) {
            setStatus(endgameStatus)
            return false
        }
        endOffTheBoard(ending, status)
        return true
    }

    private fun endOffTheBoard(ending: GameEnding, status: GameStatus) {
        board.endOffTheBoard()
        whiteParticipant.abandonMove()
        blackParticipant.abandonMove()
        this.ending = ending
        setStatus(status)
    }

    private fun wonBy(side: Side) = if (side == WHITE) WHITE_WON else BLACK_WON

    suspend fun startIfPaused() {
        if (status == PAUSED) {
            gameJob = startGame()
            setStatus(STARTED)
        }
    }

    suspend fun stop(): Boolean =
        if (status in setOf(STARTED, PAUSED)) {
            stopGame()
            setStatus(STOPPED)
            true
        } else {
            false
        }

    suspend fun pause() {
        if (status == STARTED) {
            stopGame()
            setStatus(PAUSED)
        }
    }

    suspend fun resign() {
        if (status in setOf(CREATED, STARTED, PAUSED, STOPPED)) {
            stopGame()
            setStatus(RESIGNED)
        }
    }

    fun undoMove() {
        if (status == STARTED) participantToMove?.undoMove()
    }

    suspend fun cleanup() = withContext(ioDispatcher) {
        whiteParticipant.cleanup()
        blackParticipant.cleanup()
        stopGame()
        setStatus(DESTROYED)
    }

    fun statuses(): Flow<GameStatus> =
        _status.asSharedFlow()

    private fun setStatus(status: GameStatus) {
        logcat { "Change game status from ${_status.value} to $status " }
        _status.update { status }
    }

    private suspend fun startGame(): Job {
        val supervisorJob = SupervisorJob()
        (CoroutineScope(coroutineContext) + supervisorJob).launch(ioDispatcher) {
            while (!board.isEndgame) {
                val sideToMove = board.sideToMove
                val participant = when (sideToMove) {
                    WHITE -> whiteParticipant
                    BLACK -> blackParticipant
                }
                participantToMove = participant
                try {
                    participant.doMove()
                } catch (ex: EngineUnavailableException) {
                    logcat { "No computer player: $ex" }
                    participantToMove = null
                    _engineUnavailable.value = true
                    return@launch
                }
            }
            participantToMove = null
            setStatus(requireNotNull(board.endgameStatus))
        }
        return supervisorJob
    }

    private val ChessBoard.endgameStatus: GameStatus?
        get() = when {
            isMate -> if (sideToMove == WHITE) WHITE_WON else BLACK_WON
            isDraw -> DRAW
            else -> null
        }

    private suspend fun stopGame() {
        if (gameJob?.isCancelled == false) {
            gameJob?.cancelAndJoin()
        }
    }
}
