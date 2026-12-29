package com.mudita.chess.gameplay

import com.github.bhlangonijr.chesslib.MoveBackup
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Side.BLACK
import com.github.bhlangonijr.chesslib.Side.WHITE
import com.github.bhlangonijr.chesslib.Square
import com.mudita.chess.gameplay.GameplayMapper.DialogsMapping.createCheckInfoDialog
import com.mudita.chess.gameplay.GameplayMapper.DialogsMapping.createEndgameFor
import com.mudita.chess.gameplay.GameplayMapper.DialogsMapping.createEndgameOnTimeFor
import com.mudita.chess.gameplay.GameplayMapper.DialogsMapping.createPawnPromotionDialogFor
import com.mudita.chess.gameplay.GameplayMapper.DialogsMapping.createResignedFor
import com.mudita.chess.gameplay.GameplayMapper.PieceMapping.toDomain
import com.mudita.chess.gameplay.GameplayMapper.PieceMapping.toUi
import com.mudita.chess.gameplay.GameplayMapper.PieceTypeMapping.toDomain
import com.mudita.chess.gameplay.GameplayMapper.PieceTypeMapping.toUi
import com.mudita.chess.gameplay.GameplayMapper.SquareMapping.toDomain
import com.mudita.chess.gameplay.GameplayMapper.SquareMapping.toUi
import com.mudita.chess.gameplay.game.CheckInfo
import com.mudita.chess.gameplay.game.ChessBoard.Companion.BOARD_SIZE
import com.mudita.chess.gameplay.game.ChessBoardState
import com.mudita.chess.gameplay.game.DrawReason
import com.mudita.chess.gameplay.game.GameEnding
import com.mudita.chess.gameplay.game.GameStatus
import com.mudita.chess.gameplay.game.GameStatus.BLACK_WON
import com.mudita.chess.gameplay.game.GameStatus.DRAW
import com.mudita.chess.gameplay.game.GameStatus.STARTED
import com.mudita.chess.gameplay.game.GameStatus.STOPPED
import com.mudita.chess.gameplay.game.GameStatus.WHITE_WON
import com.mudita.chess.gameplay.model.EndgameUi
import com.mudita.chess.gameplay.model.GameEndActionsUi
import com.mudita.chess.gameplay.model.GameplayDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.CheckInfoDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.GameMenuDialogUi
import com.mudita.chess.gameplay.model.GameplayDialogUi.PawnPromotionDialogUi
import com.mudita.chess.gameplay.model.ParticipantUi
import com.mudita.chess.gameplay.model.SquareUi
import com.mudita.chess.navigation.routes.MoveArg
import com.mudita.chess.ui.model.PieceTypeUi
import com.mudita.chess.ui.model.PieceUi
import com.mudita.chess.ui.model.PositionUi
import com.mudita.chess.frontitude.R as RFrontitude

@Suppress("TooManyFunctions")
internal class GameplayMapper {

    fun toBoardUi(chessBoardState: ChessBoardState): BoardUi = with(chessBoardState) {
        val lastMove = moves.lastOrNull()
        val lastMoveSquares = lastMove?.let { setOf(it.from, it.to) }.orEmpty()
        squares
            .withIndex()
            .chunked(BOARD_SIZE)
            .map { row ->
                row.map { (index, square) ->
                    val allSquaresToHighlight = highlights + checkInfo.highlights()
                    val piece = pieces.getOrNull(index)
                    SquareUi(
                        position = square.toUi(),
                        piece = piece?.toUi(),
                        isHighlighted = square in allSquaresToHighlight,
                        isLastMove = square in lastMoveSquares,
                        isWhite = square.isLightSquare
                    )
                }
            }
    }

    fun toComputer(side: Side, isSelected: Boolean = false) =
        ParticipantUi(
            nameResId = RFrontitude.string.common_label_computer,
            isWhite = side == WHITE,
            isSelected = isSelected
        )

    fun toPlayer(side: Side, isSelected: Boolean = false) =
        ParticipantUi(
            nameResId = RFrontitude.string.common_label_you,
            isWhite = side == WHITE,
            isSelected = isSelected
        )

    fun toWhiteParticipant(isSelected: Boolean = false) =
        ParticipantUi(
            nameResId = RFrontitude.string.common_label_white,
            isWhite = true,
            isSelected = isSelected
        )

    fun toBlackParticipant(isSelected: Boolean = false) =
        ParticipantUi(
            nameResId = RFrontitude.string.common_label_black,
            isWhite = false,
            isSelected = isSelected
        )

    fun toGameplayDialogUi(
        status: GameStatus,
        sideToMove: Side,
        isMoveSuggestionsOn: Boolean,
        isPromotionManualConfirmationRequired: Boolean,
        checkInfo: CheckInfo?,
        endActions: GameEndActionsUi? = null
    ): GameplayDialogUi? =
        when (status) {
            STOPPED -> GameMenuDialogUi(isMoveSuggestionsOn, endActions)

            STARTED -> when {
                isPromotionManualConfirmationRequired ->
                    createPawnPromotionDialogFor(sideToMove)

                checkInfo?.acknowledgeRequired == true ->
                    createCheckInfoDialog(checkInfo)

                else -> null
            }

            else -> null
        }

    /**
     * The result line. [playerSide] is the person's side in a game against the computer, which is
     * told to them ("You lost"); between two people it is null, and the winner's color is named.
     */
    fun toEndgameUi(
        status: GameStatus,
        drawReason: DrawReason? = null,
        ending: GameEnding? = null,
        playerSide: Side? = null
    ): EndgameUi? = when (ending) {
        GameEnding.ON_TIME -> createEndgameOnTimeFor(status)
        GameEnding.RESIGNED -> createResignedFor(status, playerSide)
        GameEnding.DRAW_AGREED -> EndgameUi(RFrontitude.string.chess_endingscreen_draw_agreed)
        null -> createEndgameFor(status, drawReason, playerSide)
    }

    /**
     * Resign and draw as the menu offers them, or null before the first move, when there is no
     * game to give up. Between two people it is the one to move who resigns.
     */
    fun toEndActions(
        sideToMove: Side,
        movesPlayed: Int,
        isTwoPlayerMode: Boolean,
        isDrawDeclined: Boolean
    ): GameEndActionsUi? = when {
        movesPlayed == 0 -> null
        isTwoPlayerMode -> GameEndActionsUi(
            resignResId = if (sideToMove == WHITE) {
                RFrontitude.string.chess_gamemenu_button_whiteresigns
            } else {
                RFrontitude.string.chess_gamemenu_button_blackresigns
            },
            drawResId = RFrontitude.string.chess_gamemenu_button_agreedraw
        )
        else -> GameEndActionsUi(
            resignResId = RFrontitude.string.chess_gamemenu_button_resign,
            drawResId = if (isDrawDeclined) {
                RFrontitude.string.chess_gamemenu_label_drawdeclined
            } else {
                RFrontitude.string.chess_gamemenu_button_offerdraw
            },
            isDrawDeclined = isDrawDeclined
        )
    }

    fun toSquare(positionUi: PositionUi) = positionUi.toDomain()

    fun toPiece(pieceUi: PieceUi): Piece = pieceUi.toDomain()

    fun toMoveArgs(moveBackup: List<MoveBackup>): List<MoveArg> =
        moveBackup.map {
            MoveArg(it.movingPiece.fenSymbol, it.move.toString())
        }

    private fun CheckInfo?.highlights(): Set<Square> = this
        ?.let {
            buildSet {
                add(king.square)
                addAll(attackedBy.map { it.square })
            }
        }.orEmpty()

    private object DialogsMapping {
        fun createPawnPromotionDialogFor(side: Side): PawnPromotionDialogUi =
            listOf(PieceTypeUi.QUEEN, PieceTypeUi.ROOK, PieceTypeUi.BISHOP, PieceTypeUi.KNIGHT)
                .map { type -> PieceUi(type = type, isWhite = side == WHITE) }
                .toSet()
                .let(::PawnPromotionDialogUi)

        fun createCheckInfoDialog(checkInfo: CheckInfo): CheckInfoDialogUi? {
            val kingUi = checkInfo.king.piece.toUi()
            val attackedBy = checkInfo.attackedBy.mapNotNull { it.piece.toUi() }
            return kingUi?.let { CheckInfoDialogUi(it, attackedBy) }
        }

        fun createEndgameFor(status: GameStatus, drawReason: DrawReason?, playerSide: Side?): EndgameUi? = when (status) {
            WHITE_WON -> EndgameUi(
                when (playerSide) {
                    null -> RFrontitude.string.chess_endingscreen_dialog_h1_whitewins
                    WHITE -> RFrontitude.string.chess_endingscreen_youwon
                    BLACK -> RFrontitude.string.chess_endingscreen_youlost
                }
            )
            BLACK_WON -> EndgameUi(
                when (playerSide) {
                    null -> RFrontitude.string.chess_endingscreen_dialog_h1_blackwins
                    WHITE -> RFrontitude.string.chess_endingscreen_youlost
                    BLACK -> RFrontitude.string.chess_endingscreen_youwon
                }
            )
            DRAW -> EndgameUi(drawResultResId(drawReason))
            else -> null
        }

        fun createResignedFor(status: GameStatus, playerSide: Side?): EndgameUi? = when {
            playerSide != null -> EndgameUi(RFrontitude.string.chess_endingscreen_resigned_you)
            status == WHITE_WON -> EndgameUi(RFrontitude.string.chess_endingscreen_resigned_black)
            else -> EndgameUi(RFrontitude.string.chess_endingscreen_resigned_white)
        }

        fun createEndgameOnTimeFor(status: GameStatus): EndgameUi? = when (status) {
            WHITE_WON -> EndgameUi(RFrontitude.string.chess_endingscreen_time_whitewins)
            BLACK_WON -> EndgameUi(RFrontitude.string.chess_endingscreen_time_blackwins)
            DRAW -> EndgameUi(RFrontitude.string.chess_endingscreen_time_draw)
            else -> null
        }

        /** A draw says which rule drew it; "It's a draw" is only for a reason that is not known. */
        private fun drawResultResId(drawReason: DrawReason?): Int = when (drawReason) {
            DrawReason.REPETITION -> RFrontitude.string.chess_endingscreen_draw_repetition
            DrawReason.FIFTY_MOVES -> RFrontitude.string.chess_endingscreen_draw_fiftymoves
            DrawReason.INSUFFICIENT_MATERIAL -> RFrontitude.string.chess_endingscreen_draw_material
            DrawReason.STALEMATE -> RFrontitude.string.chess_endingscreen_draw_stalemate
            null -> RFrontitude.string.chess_endingscreen_dialog_h1_itsadraw
        }
    }

    private object SquareMapping {
        fun Square.toUi(): PositionUi = when (this) {
            Square.NONE -> throw IllegalArgumentException("Square.NONE is not allowed here")
            else -> PositionUi.valueOf(this.name)
        }

        fun PositionUi.toDomain(): Square = Square.valueOf(this.name)
    }

    private object PieceTypeMapping {
        fun PieceType.toUi(): PieceTypeUi? = when (this) {
            PieceType.NONE -> null
            else -> PieceTypeUi.valueOf(this.name)
        }

        fun PieceTypeUi.toDomain(): PieceType = PieceType.valueOf(this.name)
    }

    private object PieceMapping {
        fun Piece.toUi(): PieceUi? = pieceType?.toUi()?.let { type ->
            PieceUi(type = type, isWhite = WHITE == pieceSide)
        }

        fun PieceUi.toDomain(): Piece = Piece.make(
            if (isWhite) WHITE else BLACK,
            type.toDomain()
        )
    }
}
