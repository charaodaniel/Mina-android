package com.example.animation

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.character.CharacterState
import com.example.character.MinaAnimation
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassFillDark
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.SakuraPinkBright
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun MinaSkeletonCanvas(
    characterState: CharacterState,
    selectedBoneId: String?,
    onSelectBone: (String) -> Unit,
    modifier: Modifier = Modifier,
    isSpeaking: Boolean = false,
    showSkeletonOverlay: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mina_rig_anim")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = -180f,
        targetValue = 180f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "turn_360"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3400)
            isBlinking = true
            delay(130)
            isBlinking = false
        }
    }

    val sprites = rememberMinaSpriteBank()
    var latestPoses by remember { mutableStateOf<List<ComputedBonePose>>(emptyList()) }

    val effectiveYaw = when (characterState.animation) {
        MinaAnimation.TURN_360, MinaAnimation.TWIRL -> normalizeAngleDeg(characterState.facingAngleDeg + spinDeg)
        else -> normalizeAngleDeg(characterState.facingAngleDeg)
    }
    val viewLabel = when {
        abs(effectiveYaw) > 122f -> "Costas (${effectiveYaw.toInt()}°)"
        abs(effectiveYaw) > 45f -> "Perfil 3/4 (${effectiveYaw.toInt()}°)"
        else -> "Frente (${effectiveYaw.toInt()}°)"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(NightVoid, Color(0xFF231639), Color(0xFF170F27))
                )
            )
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(characterState.rig, showSkeletonOverlay) {
                    detectTapGestures { tapOffset ->
                        val hit = latestPoses.minByOrNull { pose ->
                            distancePointToSegment(tapOffset, pose.start, pose.end)
                        }
                        if (hit != null && distancePointToSegment(tapOffset, hit.start, hit.end) < 48f) {
                            onSelectBone(hit.bone.id)
                        }
                    }
                }
        ) {
            drawStudioGridAndFloor()

            val groundY = size.height * 0.90f
            val scale = (minOf(size.width, size.height) / 310f).coerceIn(0.78f, 1.6f)

            // Studio Background Mirror showing Mina's opposite side (back when facing front, front when facing back!)
            val mirrorLeft = size.width * 0.05f
            val mirrorTop = size.height * 0.16f
            val mirrorW = size.width * 0.27f
            val mirrorH = groundY - mirrorTop - 8f
            if (mirrorW > 56f && mirrorH > 96f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0x332D1F4D), Color(0x22160E24))),
                    topLeft = Offset(mirrorLeft, mirrorTop),
                    size = Size(mirrorW, mirrorH),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                clipRect(
                    left = mirrorLeft + 3f,
                    top = mirrorTop + 3f,
                    right = mirrorLeft + mirrorW - 3f,
                    bottom = mirrorTop + mirrorH - 3f
                ) {
                    val mirrorYaw = normalizeAngleDeg(effectiveYaw + 180f)
                    val mirrorScale = scale * 0.68f
                    val mirrorCenterX = mirrorLeft + mirrorW * 0.5f
                    val mirrorGroundY = mirrorTop + mirrorH - 12f
                    val mirrorPoses = computeGroundedRigPoses(
                        bones = characterState.rig.bones,
                        animation = characterState.animation,
                        phase = animPhase,
                        anchorCenterX = mirrorCenterX,
                        groundY = mirrorGroundY,
                        scale = mirrorScale,
                        effectiveYawDeg = mirrorYaw
                    )
                    drawMinaPuppet(
                        sprites = sprites,
                        characterState = characterState,
                        poses = mirrorPoses,
                        effectiveYawDeg = mirrorYaw,
                        scale = mirrorScale,
                        groundY = mirrorGroundY,
                        animPhase = animPhase,
                        isBlinking = isBlinking,
                        isSpeaking = isSpeaking,
                        showSkeletonOverlay = false,
                        alphaOverride = 0.65f,
                        drawShadow = false
                    )
                }
                drawRoundRect(
                    color = LavenderGlow.copy(alpha = 0.48f),
                    topLeft = Offset(mirrorLeft, mirrorTop),
                    size = Size(mirrorW, mirrorH),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 2f)
                )
            }

            // Main Grounded 2.5D Puppet
            val mainCenterX = size.width * 0.58f
            val poses = computeGroundedRigPoses(
                bones = characterState.rig.bones,
                animation = characterState.animation,
                phase = animPhase,
                anchorCenterX = mainCenterX,
                groundY = groundY,
                scale = scale,
                effectiveYawDeg = effectiveYaw
            )
            latestPoses = poses

            drawMinaPuppet(
                sprites = sprites,
                characterState = characterState,
                poses = poses,
                effectiveYawDeg = effectiveYaw,
                scale = scale,
                groundY = groundY,
                animPhase = animPhase,
                isBlinking = isBlinking,
                isSpeaking = isSpeaking,
                showSkeletonOverlay = showSkeletonOverlay,
                selectedBoneId = selectedBoneId
            )
        }

        // HUD badges
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GlassFillDark,
                modifier = Modifier.border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                    Text(
                        text = "${characterState.outfit.labelPt} • ${characterState.expression.labelPt} • $viewLabel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SakuraPinkBright
                    )
                    Text(
                        text = "${characterState.animation.labelPt} • Reflexo no espelho ativo",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawStudioGridAndFloor() {
    val step = 36f
    val gridColor = Color.White.copy(alpha = 0.045f)
    var x = 0f
    while (x <= size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
    val floorY = size.height * 0.89f
    drawRect(
        brush = Brush.verticalGradient(
            listOf(SakuraPink.copy(alpha = 0.14f), NightVoid.copy(alpha = 0.85f)),
            startY = floorY,
            endY = size.height
        ),
        topLeft = Offset(0f, floorY),
        size = Size(size.width, size.height - floorY)
    )
    drawLine(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, SakuraPink.copy(alpha = 0.6f), LavenderGlow.copy(alpha = 0.5f), Color.Transparent)),
        start = Offset(0f, floorY),
        end = Offset(size.width, floorY),
        strokeWidth = 2f
    )
}

private fun distancePointToSegment(p: Offset, a: Offset, b: Offset): Float {
    val l2 = (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)
    if (l2 == 0f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * (b.x - a.x) + (p.y - a.y) * (b.y - a.y)) / l2).coerceIn(0f, 1f)
    val proj = Offset(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y))
    return hypot(p.x - proj.x, p.y - proj.y)
}

/**
 * Renders an offscreen snapshot of the grounded 2.5D Mina skeleton rig for Multimodal Visual Inspection.
 */
fun renderRigSnapshotBitmap(characterState: CharacterState, width: Int = 512, height: Int = 512): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(android.graphics.Color.parseColor("#110B1C"))

    val scale = (minOf(width, height) / 315f).coerceIn(0.8f, 1.5f)
    val groundY = height * 0.88f
    val poses = computeGroundedRigPoses(
        bones = characterState.rig.bones,
        animation = characterState.animation,
        phase = 0f,
        anchorCenterX = width / 2f,
        groundY = groundY,
        scale = scale,
        effectiveYawDeg = characterState.facingAngleDeg
    )

    val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F4A9D6")
        strokeWidth = 3f
    }
    canvas.drawLine(0f, groundY, width.toFloat(), groundY, floorPaint)

    val bonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND
        color = android.graphics.Color.parseColor("#C084FC")
    }
    val pivotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F4A9D6")
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 18f
    }

    poses.forEach { pose ->
        canvas.drawLine(pose.start.x, pose.start.y, pose.end.x, pose.end.y, bonePaint)
        canvas.drawCircle(pose.pivot.x, pose.pivot.y, 6f, pivotPaint)
        canvas.drawText(pose.bone.id, pose.end.x + 6f, pose.end.y, labelPaint)
    }
    canvas.drawText(
        "Mina 2.5D: ${characterState.outfit.labelPt} | Yaw=${characterState.facingAngleDeg.toInt()}°",
        18f,
        34f,
        labelPaint
    )
    return bitmap
}
