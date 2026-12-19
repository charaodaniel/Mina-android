package com.example.mina.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Subtle pink blush aura and floating badge rendered over Mina's artwork when
 * she feels shy/embarrassed (e.g., wearing a lighter or bold outfit model).
 */
@Composable
fun MinaBlushOverlay(
    visible: Boolean,
    intensity: Float = 0.65f,
    badgeLabel: String = "😳 Com vergonha",
    showBadge: Boolean = true,
    badgeAlignment: Alignment = Alignment.BottomStart,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(320)),
        exit = fadeOut(tween(260)),
        modifier = modifier
    ) {
        val pulse = rememberInfiniteTransition(label = "blush_pulse")
        val alphaFactor by pulse.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400),
                repeatMode = RepeatMode.Reverse
            ),
            label = "blush_alpha"
        )
        val clamped = intensity.coerceIn(0.25f, 1f)
        val edgePink = Color(0xFFFF6CA8).copy(alpha = 0.28f * clamped * alphaFactor)

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.0f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1.0f to edgePink
                        )
                    )
            )
            if (showBadge && badgeLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC3B1033),
                    modifier = Modifier
                        .align(badgeAlignment)
                        .padding(10.dp)
                        .border(
                            1.dp,
                            Color(0xFFFF88BA).copy(alpha = 0.75f),
                            RoundedCornerShape(16.dp)
                        )
                        .testTag("mina_blush_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFFDCEB)
                        )
                    }
                }
            }
        }
    }
}
