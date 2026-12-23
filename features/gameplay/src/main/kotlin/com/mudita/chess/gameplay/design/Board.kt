package com.mudita.chess.gameplay.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Side.BLACK
import com.mudita.chess.gameplay.BoardUi
import com.mudita.chess.gameplay.GameplayMapper
import com.mudita.chess.gameplay.game.ChessBoard
import com.mudita.chess.ui.model.PositionUi
import com.mudita.chess.ui.design.AppTheme
import com.mudita.chess.ui.design.keepColors

@Composable
internal fun Board(
    board: BoardUi,
    onSquareClick: (PositionUi) -> Unit,
    modifier: Modifier = Modifier
// Dark mode leaves the board alone: turned, the black pieces would be the white ones.
) = Column(modifier = modifier.keepColors()) {
    HorizontalFrame()
    Content(board, onSquareClick)
    HorizontalFrame()
}

@Composable
private fun HorizontalFrame() {
    HorizontalDivider(
        thickness = 2.dp,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun Content(board: BoardUi, onSquareClick: (PositionUi) -> Unit) {
    board.forEach { row ->
        Row {
            row.forEach { square ->
                // An eighth of the width each, not a fixed size: the board fills wider screens too.
                Square(square, onSquareClick, Modifier.weight(1f).aspectRatio(1f))
            }
        }
    }
}

@Preview
@Composable
private fun BoardPreview() = AppTheme {
    val mapper = GameplayMapper()
    Board(
        board = mapper.toBoardUi(ChessBoard(topParticipantSide = BLACK).state),
        onSquareClick = {}
    )
}
