package com.mudita.chess.gameplay.design

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mudita.chess.gameplay.model.SquareUi
import com.mudita.chess.ui.compontent.Piece
import com.mudita.chess.ui.design.AppTheme
import com.mudita.chess.ui.design.appColorBlack
import com.mudita.chess.ui.design.appColorWhite
import com.mudita.chess.ui.model.PieceTypeUi
import com.mudita.chess.ui.model.PieceUi
import com.mudita.chess.ui.model.PositionUi
import com.mudita.chess.ui.model.PositionUi.A1
import com.mudita.chess.frontitude.R as RFrontitude

private val LAST_MOVE_INSET = 2.dp
private val LAST_MOVE_STROKE = 2.dp

/** The white kept clear on each side of the last move's frame. */
private val LAST_MOVE_CLEARANCE = 2.dp

/**
 * One square. A dark one is hatched and not black, so every piece and every mark is drawn the
 * same way on both: a white piece is an outline, a black one is filled, wherever it stands.
 */
@Composable
internal fun Square(
    square: SquareUi,
    onClick: (PositionUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val description = squareDescription(square)
    Box(
        modifier = modifier
            .size(45.dp)
            .background(appColorWhite)
            .then(if (square.isWhite) Modifier else Modifier.hatched())
            .clickable { onClick(square.position) }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (square.isLastMove) {
            // A frame set in from the edge, with white on both sides of it on a hatched square. Two
            // boxes, because a border is drawn over what it holds: in one, the white hid the black.
            Box(
                Modifier
                    .matchParentSize()
                    .border(LAST_MOVE_INSET + LAST_MOVE_STROKE + LAST_MOVE_CLEARANCE, appColorWhite)
            )
            Box(
                Modifier
                    .matchParentSize()
                    .padding(LAST_MOVE_INSET)
                    .border(LAST_MOVE_STROKE, appColorBlack)
            )
        }
        square.piece?.let { Piece(it, haloed = !square.isWhite) }
        if (square.isHighlighted) {
            PieceSelector(haloed = !square.isWhite)
        }
    }
}

/** What a screen reader says: "e4, White pawn, last move". */
@Composable
private fun squareDescription(square: SquareUi): String = listOfNotNull(
    square.position.name.lowercase(),
    stringResource(square.piece?.nameResId() ?: RFrontitude.string.chess_cd_square_empty),
    stringResource(RFrontitude.string.chess_cd_square_marked).takeIf { square.isHighlighted },
    stringResource(RFrontitude.string.chess_cd_square_lastmove).takeIf { square.isLastMove }
).joinToString()

@StringRes
private fun PieceUi.nameResId(): Int = when (type) {
    PieceTypeUi.PAWN -> if (isWhite) RFrontitude.string.chess_common_label_whitepawn else RFrontitude.string.chess_common_label_blackpawn
    PieceTypeUi.ROOK -> if (isWhite) RFrontitude.string.chess_common_label_whiterook else RFrontitude.string.chess_common_label_blackrook
    PieceTypeUi.KNIGHT -> if (isWhite) RFrontitude.string.chess_common_label_whiteknight else RFrontitude.string.chess_common_label_blackknight
    PieceTypeUi.BISHOP -> if (isWhite) RFrontitude.string.chess_common_label_whitebishop else RFrontitude.string.chess_common_label_blackbishop
    PieceTypeUi.QUEEN -> if (isWhite) RFrontitude.string.chess_common_label_whitequeen else RFrontitude.string.chess_common_label_blackqueen
    PieceTypeUi.KING -> if (isWhite) RFrontitude.string.chess_common_label_whiteking else RFrontitude.string.chess_common_label_blackking
}

@Preview
@Composable
private fun SquarePreview() = AppTheme {
    Row {
        EmptySquares()
        SquareWithPieces()
        HighlightedSquares()
    }
}

@Composable
private fun EmptySquares() {
    Square(SquareUi(position = A1, isWhite = true), onClick = {})
    Square(SquareUi(position = A1, isWhite = false), onClick = {})
}

@Composable
private fun SquareWithPieces() {
    Square(
        SquareUi(
            position = A1,
            isWhite = true,
            piece = PieceUi(PieceTypeUi.ROOK, isWhite = false)
        ),
        onClick = {}
    )
    Square(
        SquareUi(
            position = A1,
            isWhite = false,
            piece = PieceUi(PieceTypeUi.KNIGHT, isWhite = true)
        ),
        onClick = {}
    )
}

@Composable
private fun HighlightedSquares() {
    Square(
        SquareUi(
            position = A1,
            isHighlighted = true,
            isWhite = true,
            piece = PieceUi(PieceTypeUi.ROOK, isWhite = false)
        ),
        onClick = {}
    )
    Square(
        SquareUi(
            position = A1,
            isHighlighted = true,
            isWhite = false,
            piece = PieceUi(PieceTypeUi.KNIGHT, isWhite = true)
        ),
        onClick = {}
    )
}
