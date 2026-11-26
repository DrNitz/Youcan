package com.drnitz.youcan.ui.studyroom

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Vintage brass study lamp with warm downward light cone.
 * Tapping toggles lamp illumination.
 */
@Composable
fun DeskVintageLamp(
    lampOn: Boolean,
    onToggleLamp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lightAlpha by animateFloatAsState(
        targetValue = if (lampOn) 0.32f else 0.0f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "LampAlpha"
    )

    InteractiveHotspot(
        onClick = onToggleLamp,
        badgeLabel = if (lampOn) "GLOW ON" else "OFF",
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Cone lamp shade & curved stem
            Canvas(
                modifier = Modifier
                    .size(width = 46.dp, height = 50.dp)
            ) {
                val w = size.width
                val h = size.height

                // Curved stem
                val stemPath = Path().apply {
                    moveTo(w * 0.70f, h)
                    cubicTo(w * 0.70f, h * 0.4f, w * 0.35f, h * 0.3f, w * 0.35f, h * 0.15f)
                }
                drawPath(stemPath, Color(0xFFD4AF37), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))

                // Lamp cone shade
                val shadePath = Path().apply {
                    moveTo(w * 0.15f, h * 0.32f)
                    lineTo(w * 0.55f, h * 0.12f)
                    lineTo(w * 0.65f, h * 0.38f)
                    close()
                }
                drawPath(shadePath, Color(0xFF996515))

                // Bulb glow point
                if (lampOn) {
                    drawCircle(Color(0xFFFFF4D0), radius = 6f, center = Offset(w * 0.42f, h * 0.32f))
                }
            }

            // Heavy brass lamp base
            Box(
                modifier = Modifier
                    .size(width = 24.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF8B6B23))
            )
        }
    }
}

/**
 * Smartphone resting face-down on the desk with shield emblem.
 * Tapping toggles or opens Focus Shield (App Blocker).
 */
@Composable
fun DeskPhoneShield(
    blockerEnabled: Boolean,
    onOpenBlocker: () -> Unit,
    modifier: Modifier = Modifier
) {
    InteractiveHotspot(
        onClick = onOpenBlocker,
        badgeLabel = if (blockerEnabled) "SHIELD ON" else "SHIELD",
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .width(42.dp)
                .height(72.dp)
                .rotate(4.0f)
                .shadow(5.dp, RoundedCornerShape(7.dp), ambientColor = Color.Black.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(7.dp),
            color = Color(0xFF1A1F26), // Dark obsidian glass back
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF333C4A))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Camera bump dot
                Box(
                    modifier = Modifier
                        .size(width = 12.dp, height = 5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF0F1318))
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Shield emblem
                val shieldColor = if (blockerEnabled) Color(0xFF48BB78) else Color(0xFF718096)
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Distraction Shield",
                    tint = shieldColor,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (blockerEnabled) "ACTIVE" else "READY",
                    fontSize = 6.sp,
                    fontWeight = FontWeight.Bold,
                    color = shieldColor,
                    letterSpacing = 0.3.sp
                )
            }
        }
    }
}
