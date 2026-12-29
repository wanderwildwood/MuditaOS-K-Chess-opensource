package com.mudita.chess.gameplay.game

import androidx.annotation.VisibleForTesting
import com.github.bhlangonijr.chesslib.Bitboard
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.MoveBackup
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.PieceType.KING
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Side.BLACK
import com.github.bhlangonijr.chesslib.Side.WHITE
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.game.GameContext
import com.github.bhlangonijr.chesslib.move.Move
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import logcat.logcat

@Suppress("TooManyFunctions")
internal class ChessBoard(
    topParticipantSide: Side,
    private var isPiecesPositionReady: Boolean = true,
    /**
     * How many moves [undoRound] takes back. Against the computer that is a full round, the
     * player's move and the reply, so the player is to move again. Between two people at one board
     * it is a single move: taking back your opponent's move along with your own is not an undo.
     */
    val movesPerUndo: Int = COMPLETE_ROUND_MOVES_COUNT
) {

    private val squares = squaresFromTopLeftToBottomRight(topParticipantSide)
    private val board = Board()

    /**
     * chesslib's [Board] is not thread-safe, and this instance is shared by every participant plus
     * the game loop in [Game], all of which run on the multi-threaded IO dispatcher. In local
     * 2-player mode a single square click fans out to *two* PlayerParticipants, so one participant
     * can be inside [Board.doMove] while the other is reading [sideToMove] -- which transitively
     * runs full legal-move generation over the same mutable bitboards.
     *
     * When a read observes a half-applied move it can see a from-square that is already empty,
     * and chesslib's `Board.isMoveLegal` dereferences `Piece.NONE.getPieceType()` (which is null)
     * without a guard when `fullValidation` is false -- crashing the app with a
     * `MoveGeneratorException` wrapping an NPE.
     *
     * Every access to [board] and to the mutable state below is therefore serialized through this
     * lock. It is reentrant so that [update] blocks can freely call the other members.
     */
    private val lock = ReentrantLock()

    private var highlighted: Set<Square> = emptySet()

    private var updating = false
    private var isLastMoveConfirmed = true
    private var isLastMoveManualConfirmationRequired = false
    private var isPromotionManualConfirmationRequired = false
    private var checkInfo: CheckInfo? = null
    private var isEndedOffTheBoard = false

    private val _state = MutableStateFlow(
        ChessBoardState(
            sideToMove = sideToMove,
            squares = squares,
            pieces = boardPieces()
        )
    )

    val state: ChessBoardState
        get() = _state.value

    val sideToMove: Side
        get() = lock.withLock {
            if (isEndgame || !isLastMoveCompleted()) board.sideToMove.flip() else board.sideToMove
        }

    val moves: List<Move>
        get() = movesBackup
            .map { it.move }

    val movesBackup: List<MoveBackup>
        get() = lock.withLock {
            when (isLastMoveConfirmed) {
                true -> board.backup.toList()
                false -> board.backup.dropLast(1)
            }
        }

    val context: GameContext
        get() = lock.withLock { board.context }

    val isEndgame: Boolean
        get() = lock.withLock { isMate || isDraw }

    /** The game is over: by a rule of the board, on time, or because the players ended it. */
    val isDecided: Boolean
        get() = lock.withLock { isEndgame || isEndedOffTheBoard }

    val isMate: Boolean
        get() = lock.withLock { isLastMoveConfirmed && board.isMated }

    val isDraw: Boolean
        get() = lock.withLock { isLastMoveConfirmed && board.isDraw }

    /** Which rule drew the game, or null if it is not drawn. */
    val drawReason: DrawReason?
        get() = lock.withLock {
            if (!isDraw) {
                null
            } else {
                DrawReason.of(
                    isRepetition = board.isRepetition,
                    isInsufficientMaterial = board.isInsufficientMaterial,
                    halfMoveCounter = board.halfMoveCounter,
                    isStalemate = board.isStaleMate
                )
            }
        }

    fun getPiece(square: Square): Piece = lock.withLock {
        when (isPiecesPositionReady) {
            true -> board.getPiece(square)
            false -> Piece.NONE
        }
    }

    fun getLegalMoves(
        square: Square
    ): List<Move> = lock.withLock {
        when (isPiecesPositionReady) {
            true -> board.legalMoves().filter { it.from == square }
            false -> emptyList()
        }
    }

    fun <R> update(block: ChessBoard.() -> R): R = lock.withLock {
        updating = true
        try {
            val result = block(this)
            rebuildState()
            result
        } finally {
            // Without the finally, a throwing block would leave `updating` stuck true and
            // silently suppress every later rebuildState() call.
            updating = false
        }
    }

    fun setHighlighted(square: Square) = setHighlighted(setOf(square))

    fun setHighlighted(squares: Set<Square>) = lock.withLock {
        highlighted = squares
        if (!updating) rebuildState()
    }

    fun clearHighlighted() =
        setHighlighted(emptySet())

    fun setPromotionManualConfirmationRequired() = lock.withLock {
        isPromotionManualConfirmationRequired = true
        if (!updating) rebuildState()
    }

    fun clearPromotionManualConfirmationRequired() = lock.withLock {
        isPromotionManualConfirmationRequired = false
        if (!updating) rebuildState()
    }

    fun doUnconfirmedMove(move: Move, isManualConfirmationRequired: Boolean = false) = lock.withLock {
        board.doMove(move)
        isLastMoveConfirmed = false
        isLastMoveManualConfirmationRequired = isManualConfirmationRequired
        if (!updating) rebuildState()
    }

    fun undoUnconfirmedMove() = lock.withLock {
        check(!isLastMoveConfirmed) {
            "There is no unconfirmed move to undo"
        }
        board.undoMove()
        isLastMoveConfirmed = true
        isLastMoveManualConfirmationRequired = false
        if (!updating) rebuildState()
    }

    fun confirmMove(): MoveResult = lock.withLock {
        check(!isLastMoveConfirmed) {
            "There is no unconfirmed move to confirm"
        }
        isLastMoveConfirmed = true
        isLastMoveManualConfirmationRequired = false
        checkInfo = evaluateCheckInfo(checkAcknowledgeRequired = true)
        if (!updating) rebuildState()
        MoveResult(
            opponentInCheck = checkInfo != null
        )
    }

    /**
     * Ends the game where it stands: a player has no time left, resigned, or both agreed a draw.
     * A move put on the board but not confirmed was not played, so it goes back.
     */
    fun endOffTheBoard() = lock.withLock {
        if (!isLastMoveConfirmed) {
            board.undoMove()
            isLastMoveConfirmed = true
            isLastMoveManualConfirmationRequired = false
        }
        isEndedOffTheBoard = true
        isPromotionManualConfirmationRequired = false
        highlighted = emptySet()
        checkInfo = evaluateCheckInfo(checkAcknowledgeRequired = false)
        if (!updating) rebuildState()
    }

    /** Only the king is left, so there is nothing to give checkmate with. */
    fun hasOnlyKing(side: Side): Boolean = lock.withLock {
        board.getBitboard(side) == board.getBitboard(Piece.make(side, KING))
    }

    /** What [side] has on the board besides the king, in pawns: 9, 5, 3, 3 and 1. */
    fun material(side: Side): Int = lock.withLock {
        squares.map(board::getPiece).filter { it != Piece.NONE && it.pieceSide == side }.sumOf {
            when (it.pieceType) {
                PieceType.QUEEN -> 9
                PieceType.ROOK -> 5
                PieceType.BISHOP, PieceType.KNIGHT -> 3
                PieceType.PAWN -> 1
                else -> 0
            }.toInt()
        }
    }

    fun clearCheckAcknowledgeRequired() = lock.withLock {
        checkInfo = checkInfo?.copy(acknowledgeRequired = false)
        if (!updating) rebuildState()
    }

    fun undoRound() {
        lock.withLock {
            if (moves.isEmpty()) {
                logcat { "There is no move to undo" }
                return
            }
            if (!isLastMoveConfirmed) {
                undoUnconfirmedMove()
                // Between two people that was the undo: the opponent's move before it stays.
                if (movesPerUndo == 1) {
                    checkInfo = evaluateCheckInfo(checkAcknowledgeRequired = false)
                    if (!updating) rebuildState()
                    return
                }
            }
            repeat(moves.size.coerceAtMost(movesPerUndo)) {
                board.undoMove()
            }
            checkInfo = evaluateCheckInfo(checkAcknowledgeRequired = false)

            if (!updating) rebuildState()
        }
    }

    fun states(): Flow<ChessBoardState> {
        return _state.asSharedFlow()
    }

    fun loadMoves(moves: List<String>) = lock.withLock {
        generateSequence(WHITE, Side::flip)
            .zip(moves.asSequence())
            .map { (side, moveLAN) -> Move(moveLAN, side) }
            .forEach { move -> board.doMove(move, false) }
        checkInfo = evaluateCheckInfo(checkAcknowledgeRequired = false)
        isPiecesPositionReady = true
        rebuildState()
    }

    @VisibleForTesting
    fun loadFen(fen: String) = lock.withLock {
        board.loadFromFen(fen)
        rebuildState()
    }

    private fun evaluateCheckInfo(checkAcknowledgeRequired: Boolean): CheckInfo? {
        if (isEndgame) return null
        val kingSquare = board.getKingSquare(sideToMove)
        val attackedByBitboard = board.squareAttackedBy(kingSquare, sideToMove.flip())
        val attackedBySquares = Bitboard.bbToSquareList(attackedByBitboard)
        val attackedBy = attackedBySquares.map { square ->
            LocatedPiece(board.getPiece(square), square)
        }
        return attackedBy.takeIf { it.isNotEmpty() }?.let {
            CheckInfo(
                king = LocatedPiece(Piece.make(sideToMove, KING), kingSquare),
                attackedBy = it,
                acknowledgeRequired = checkAcknowledgeRequired
            )
        }
    }

    private fun isLastMoveCompleted(): Boolean =
        isLastMoveConfirmed && checkInfo?.acknowledgeRequired != true

    private fun rebuildState() = _state.update {
        it.copy(
            sideToMove = sideToMove,
            pieces = boardPieces(),
            highlights = highlighted,
            isMoveManualConfirmationRequired = isLastMoveManualConfirmationRequired,
            isPromotionManualConfirmationRequired = isPromotionManualConfirmationRequired,
            checkInfo = checkInfo,
            moves = moves
        )
    }

    private fun boardPieces(): List<Piece> = when (isPiecesPositionReady) {
        true -> squares.map(::getPiece)
        false -> emptyList()
    }

    private fun squaresFromTopLeftToBottomRight(topParticipantSide: Side): List<Square> {
        val allSquares = Square.entries.filter { it != Square.NONE }
        return when (topParticipantSide) {
            BLACK -> allSquares.chunked(BOARD_SIZE).reversed()
            WHITE -> allSquares.chunked(BOARD_SIZE).map { it.reversed() }
        }.flatten()
    }

    companion object {
        const val BOARD_SIZE = 8
        const val COMPLETE_ROUND_MOVES_COUNT = 2
    }
}
