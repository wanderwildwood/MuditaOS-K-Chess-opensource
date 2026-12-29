package com.mudita.chess.gameplay.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mudita.chess.ui.compontent.Halo
import com.mudita.chess.ui.R

/** Four corners around a square; [haloed] clears the hatching beside them on a dark one. */
@Composable
internal fun PieceSelector(
    haloed: Boolean,
    modifier: Modifier = Modifier
) = Box(modifier) {
    val painter = painterResource(id = R.drawable.selector_black)
    if (haloed) Halo(painter, Modifier.size(38.dp))
    Image(
        modifier = Modifier.size(38.dp),
        painter = painter,
        contentDescription = null
    )
}
