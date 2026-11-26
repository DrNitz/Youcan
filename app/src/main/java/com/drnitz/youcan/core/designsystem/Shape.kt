package com.drnitz.youcan.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val YoucanShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

// Expressive helper shapes
val PillShape = CircleShape
val HeroCardShape = RoundedCornerShape(24.dp)
val StandardCardShape = RoundedCornerShape(18.dp)
val CompactCardShape = RoundedCornerShape(14.dp)
val DialogShape = RoundedCornerShape(28.dp)
