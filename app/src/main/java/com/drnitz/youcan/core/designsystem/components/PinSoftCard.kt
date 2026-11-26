package com.drnitz.youcan.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.core.designsystem.tactileSurface

/**
 * PinUI-inspired Soft Card with theme-reactive tactile depth, soft borders, and soft corners.
 */
@Composable
fun PinSoftCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color? = null,
    borderAlpha: Float = 0.16f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.tactileSurface(
            shape = shape,
            containerColor = containerColor,
            borderAlpha = borderAlpha,
            onClick = onClick
        )
    ) {
        content()
    }
}
