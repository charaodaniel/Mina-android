package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.character.CharacterState
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardFill
import com.example.ui.theme.GlassFillDark
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.MinaHairGold
import com.example.ui.theme.NightPlum
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPetal
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.SakuraPinkBright
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class PetalSeed(
    val xFraction: Float,
    val yOffset: Float,
    val size: Float,
    val speed: Float,
    val swayAmp: Float,
    val baseRot: Float,
    val alpha: Float
)

private val SAKURA_SEEDS = listOf(
    PetalSeed(0.12f, 0.05f, 11f, 1.0f, 18f, 15f, 0.22f),
    PetalSeed(0.28f, 0.35f, 8f, 0.8f, 14f, 45f, 0.18f),
    PetalSeed(0.47f, 0.18f, 13f, 1.15f, 22f, 75f, 0.24f),
    PetalSeed(0.66f, 0.60f, 9f, 0.9f, 16f, 110f, 0.16f),
    PetalSeed(0.83f, 0.25f, 12f, 1.05f, 20f, 145f, 0.22f),
    PetalSeed(0.92f, 0.72f, 8f, 0.75f, 12f, 195f, 0.17f),
    PetalSeed(0.36f, 0.78f, 10f, 0.95f, 15f, 230f, 0.19f),
    PetalSeed(0.74f, 0.88f, 11f, 0.85f, 18f, 300f, 0.20f)
)

/**
 * Full-screen Mina Sakura Night atmospheric backdrop with twilight gradient,
 * glowing bokeh orbs, optional subtle character artwork watermark, and floating sakura petals.
 */
@Composable
fun MinaSakuraBackdrop(
    modifier: Modifier = Modifier,
    @DrawableRes backdropImageRes: Int? = R.drawable.mina_hero,
    imageAlpha: Float = 0.09f,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sakura_backdrop")
    val driftProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "petal_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NightVoid, NightPlum, Color(0xFF1A102C), NightVoid)
                )
            )
    ) {
        if (backdropImageRes != null && imageAlpha > 0f) {
            Image(
                painter = painterResource(id = backdropImageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(imageAlpha)
            )
        }

        // Ambient twilight glow + floating sakura petals
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SakuraPink.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.12f),
                    radius = size.minDimension * 0.55f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.12f),
                radius = size.minDimension * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(LavenderGlow.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.78f),
                    radius = size.minDimension * 0.6f
                ),
                center = Offset(size.width * 0.14f, size.height * 0.78f),
                radius = size.minDimension * 0.6f
            )

            SAKURA_SEEDS.forEach { seed ->
                val yFrac = (seed.yOffset + driftProgress * seed.speed) % 1.0f
                val sway = sin((driftProgress * 2 * PI * seed.speed + seed.baseRot).toDouble()).toFloat() * seed.swayAmp
                val center = Offset(
                    x = size.width * seed.xFraction + sway,
                    y = size.height * yFrac
                )
                val angle = seed.baseRot + driftProgress * 180f * seed.speed
                rotate(degrees = angle, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - seed.size)
                        quadraticTo(
                            center.x + seed.size * 0.9f,
                            center.y - seed.size * 0.15f,
                            center.x,
                            center.y + seed.size * 0.75f
                        )
                        quadraticTo(
                            center.x - seed.size * 0.9f,
                            center.y - seed.size * 0.15f,
                            center.x,
                            center.y - seed.size
                        )
                        close()
                    }
                    drawPath(
                        path = path,
                        color = SakuraPetal.copy(alpha = seed.alpha)
                    )
                }
            }
        }

        content()
    }
}

/**
 * Translucent glassmorphic card styled with Mina's sakura-lavender border gradient.
 */
@Composable
fun MinaGlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = GlassCardFill,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlighted) {
        Brush.linearGradient(listOf(SakuraPink, LavenderGlow, MinaHairGold.copy(alpha = 0.7f)))
    } else {
        Brush.linearGradient(listOf(GlassBorder, LavenderGlow.copy(alpha = 0.25f)))
    }

    Surface(
        shape = shape,
        color = containerColor,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(width = if (highlighted) 1.5.dp else 1.dp, brush = borderBrush, shape = shape)
    ) {
        Column(content = content)
    }
}

/**
 * Consistent themed TopAppBar with Mina's circular avatar emblem, subtitle, and sakura hairline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    backTestTag: String,
    avatarRes: Int = R.drawable.mina_hero,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GlassFillDark)
    ) {
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = "Mina",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, SakuraPink, CircleShape)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = SakuraPinkBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag(backTestTag)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White
                    )
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = Color.White
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, SakuraPink.copy(alpha = 0.5f), LavenderGlow.copy(alpha = 0.45f), Color.Transparent)
                    )
                )
        )
    }
}

/**
 * Compact Mina Hero Character Banner for secondary tabs so her personality & artwork shine across the whole app.
 */
@Composable
fun MinaSectionBanner(
    title: String,
    description: String,
    characterState: CharacterState,
    @DrawableRes imageRes: Int = R.drawable.mina_outfits,
    badgeText: String? = null
) {
    MinaGlassCard(highlighted = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = "Mina",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.5.dp, SakuraPink, RoundedCornerShape(14.dp))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SakuraPink.copy(alpha = 0.2f),
                            modifier = Modifier.border(1.dp, SakuraPink.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = SakuraPinkBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "🌸 ${characterState.mode.labelPt} • ${characterState.outfit.labelPt} • ${characterState.expression.labelPt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MinaHairGold
                )
            }
        }
    }
}
