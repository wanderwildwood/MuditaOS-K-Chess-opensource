package com.mudita.chess.gameplay.model

import androidx.annotation.StringRes

/** The two ways to end a game by word and not on the board, as the game menu offers them. */
internal data class GameEndActionsUi(
    @StringRes val resignResId: Int,
    @StringRes val drawResId: Int,
    /** The computer has said no in this position: the button says so and takes no press. */
    val isDrawDeclined: Boolean = false
)
