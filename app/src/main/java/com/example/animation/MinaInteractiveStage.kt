package com.example.animation

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.character.CharacterState
import com.example.character.MinaAnimation
import com.example.character.MinaOutfit
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.MinaHairGold
import com.example.ui.theme.NightPlum
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPetal
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.SakuraPinkBright
import com.example.ui.theme.TimeOfDayEngine
import com.example.ui.theme.TimeOfDayMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * 2.5D Living Viewport Stacking Architecture for Mina:
 * - Camada 1 (Cenário e Atmosfera): Fundo dinâmico com iluminação por horário (ColorMatrix),
 *   espelho na parede com reflexo da Mina, aura reativa atrás da personagem e partículas de sakura.
 * - Camada 2 (Motor da Personagem e Câmera): Modelo canônico em PNG puro com malha contínua
 *   (respiro, balanço, piscar e sincronia labial), suporte a zoom (0.85x a 3.0x) ancorado em (50%, 82%)
 *   e detecção de toque por região corporal (Cabeça, Rosto, Tronco, Pernas e chão livre) com ripples visuais.
 */
@Composable
fun MinaInteractiveStage(
    characterState: CharacterState,
    isSpeaking: Boolean,
    lipSyncAmplitude: Float = 0f,
    timeOfDayMode: TimeOfDayMode = TimeOfDayMode.AUTO,
    cameraZoom: Float = 1.0f,
    onZoomChange: ((Float) -> Unit)? = null,
    autonomousWander: Boolean = true,
    relationshipBond: Int = 100,
    onReactionMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val sprites = rememberMinaSpriteBank()
    val lightingPreset = remember(timeOfDayMode) {
        TimeOfDayEngine.getPreset(timeOfDayMode)
    }

    // Mina normalized ground position in the room (x: 0.16..0.76, y: 0.72..0.90)
    val posX = remember { Animatable(0.38f) }
    val posY = remember { Animatable(0.86f) }
    val yawAnim = remember { Animatable(characterState.facingAngleDeg) }
    val reactionProgress = remember { Animatable(0f) }

    var isWalking by remember { mutableStateOf(false) }
    var activeReaction by remember { mutableStateOf(PuppetReactionType.NONE) }
    var tapRippleCenter by remember { mutableStateOf<Offset?>(null) }
    val tapRippleAnim = remember { Animatable(0f) }
    val heartsAnim = remember { Animatable(0f) }
    val blushAnim = remember { Animatable(0f) }

    var latestHitZones by remember { mutableStateOf<PuppetHitZones?>(null) }
    var stageSize by remember { mutableStateOf(Size.Zero) }

    // Sync explicit facingAngleDeg changes from Studio/Chat tools
    LaunchedEffect(characterState.facingAngleDeg) {
        if (!isWalking && activeReaction != PuppetReactionType.OUTFIT_TWIRL) {
            yawAnim.animateTo(
                characterState.facingAngleDeg,
                animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
            )
        }
    }

    // Continuous breathing, blinking, and sakura petals
    val infiniteTransition = rememberInfiniteTransition(label = "living_stage")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stage_phase"
    )
    val petalProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stage_petals"
    )
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = -180f,
        targetValue = 180f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stage_spin"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3300)
            isBlinking = true
            delay(130)
            isBlinking = false
        }
    }

    // Autonomous gentle wandering when idle
    LaunchedEffect(autonomousWander, characterState.animation) {
        while (autonomousWander) {
            delay(7500)
            if (!isWalking && activeReaction == PuppetReactionType.NONE &&
                characterState.animation == MinaAnimation.IDLE
            ) {
                val targetX = Random.nextFloat() * 0.44f + 0.18f
                val targetY = Random.nextFloat() * 0.13f + 0.74f
                val dx = targetX - posX.value
                val dy = targetY - posY.value
                val targetYaw = when {
                    dy < -0.06f -> 150f // walking toward mirror/window shows 3/4 back!
                    dx > 0.04f -> 38f
                    dx < -0.04f -> -38f
                    else -> 0f
                }
                val dist = hypot(dx, dy)
                val durationMs = (dist * 4200f).toInt().coerceIn(900, 2600)

                isWalking = true
                val yawJob = launch { yawAnim.animateTo(targetYaw, tween(450)) }
                val xJob = launch { posX.animateTo(targetX, tween(durationMs, easing = LinearEasing)) }
                val yJob = launch { posY.animateTo(targetY, tween(durationMs, easing = LinearEasing)) }
                yawJob.join()
                xJob.join()
                yJob.join()
                isWalking = false
                if (abs(targetYaw) < 120f) {
                    yawAnim.animateTo(0f, tween(500))
                }
            }
        }
    }

    fun walkToNormalized(targetX: Float, targetY: Float, showMirrorComment: Boolean) {
        coroutineScope.launch {
            val clampedX = targetX.coerceIn(0.14f, 0.78f)
            val clampedY = targetY.coerceIn(0.71f, 0.90f)
            val dx = clampedX - posX.value
            val dy = clampedY - posY.value
            val dist = hypot(dx, dy)
            val walkAngle = when {
                dy < -0.05f -> if (dx >= 0) 145f else -145f // turns back as she walks deeper into the room
                dx > 0.03f -> 45f
                dx < -0.03f -> -45f
                else -> 0f
            }
            val duration = (dist * 3200f).toInt().coerceIn(550, 2000)

            activeReaction = PuppetReactionType.LOOK_CURIOUS
            isWalking = true
            val yawJob = launch { yawAnim.animateTo(walkAngle, tween(320)) }
            val xJob = launch { posX.animateTo(clampedX, tween(duration, easing = LinearEasing)) }
            val yJob = launch { posY.animateTo(clampedY, tween(duration, easing = LinearEasing)) }
            val rJob = launch {
                reactionProgress.snapTo(0f)
                reactionProgress.animateTo(1f, tween(duration))
            }
            yawJob.join()
            xJob.join()
            yJob.join()
            rJob.join()
            isWalking = false
            activeReaction = PuppetReactionType.NONE
            if (!showMirrorComment) {
                yawAnim.animateTo(if (dy < -0.07f) 165f else 0f, tween(450))
            }
        }
    }

    val effectiveAnimation = when {
        isWalking -> MinaAnimation.WALK
        else -> characterState.animation
    }
    val effectiveYaw = when (effectiveAnimation) {
        MinaAnimation.TURN_360, MinaAnimation.TWIRL -> normalizeAngleDeg(yawAnim.value + spinDeg)
        else -> normalizeAngleDeg(yawAnim.value)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NightVoid)
    ) {
        // ==========================================
        // CAMADA 1: Cenário e Atmosfera (Fundo Dinâmico)
        // ==========================================
        Image(
            painter = painterResource(id = R.drawable.mina_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.colorMatrix(lightingPreset.colorMatrix),
            modifier = Modifier
                .fillMaxSize()
                .alpha(lightingPreset.ambientBackdropAlpha)
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(characterState.outfit, cameraZoom) {
                    detectTapGestures { tap ->
                        if (stageSize.width <= 0f || stageSize.height <= 0f) return@detectTapGestures

                        // Transform tap point to account for camera zoom pivot at (50%, 82%)
                        val pivot = Offset(stageSize.width * 0.50f, stageSize.height * 0.82f)
                        val unzoomedTap = Offset(
                            pivot.x + (tap.x - pivot.x) / cameraZoom,
                            pivot.y + (tap.y - pivot.y) / cameraZoom
                        )

                        val zones = latestHitZones
                        val tappedHead = zones != null &&
                            hypot(unzoomedTap.x - zones.headCenter.x, unzoomedTap.y - zones.headCenter.y) <= zones.headRadius * 1.15f
                        val tappedFace = zones != null && !tappedHead &&
                            hypot(unzoomedTap.x - zones.faceCenter.x, unzoomedTap.y - zones.faceCenter.y) <= zones.headRadius * 0.95f
                        val tappedTorso = zones != null && !tappedHead && !tappedFace &&
                            hypot(unzoomedTap.x - zones.torsoCenter.x, unzoomedTap.y - zones.torsoCenter.y) <= zones.torsoRadius * 1.35f
                        val tappedLegsOrBody = zones != null && !tappedHead && !tappedFace && !tappedTorso &&
                            (zones.fullBounds.inflate(20f).contains(unzoomedTap) ||
                                hypot(unzoomedTap.x - zones.legsCenter.x, unzoomedTap.y - zones.legsCenter.y) <= zones.torsoRadius * 1.25f)

                        when {
                            tappedHead -> {
                                // Região 1: Cabeça (Headpat com corações e ronronar amigável)
                                activeReaction = PuppetReactionType.HEADPAT
                                onReactionMessage(
                                    listOf(
                                        "Hehe~ adoro quando você faz carinho na minha cabeça! ♡",
                                        "Cuidado com a minha presilha de sakura~ ♪",
                                        "Assim eu fico toda mimada por você, sabia? ♡",
                                        "Que mãozinha quentinha... continua? ✨"
                                    ).random()
                                )
                                coroutineScope.launch {
                                    reactionProgress.snapTo(0f)
                                    val rJob = launch { reactionProgress.animateTo(1f, tween(900)) }
                                    val hJob = launch {
                                        heartsAnim.snapTo(0f)
                                        heartsAnim.animateTo(1f, tween(1100))
                                    }
                                    rJob.join()
                                    hJob.join()
                                    activeReaction = PuppetReactionType.NONE
                                }
                            }
                            tappedFace -> {
                                // Região 2: Rosto (Toque na bochecha, bochechas coradas)
                                activeReaction = PuppetReactionType.FACE_TOUCH
                                onReactionMessage(
                                    listOf(
                                        "Minhas bochechas tão quentinhas? Você me deixa tímida~ ♡",
                                        "Ai... que carinho gostoso no meu rosto! ✨",
                                        "Tocar no meu rosto assim me dá um friozinho na barriga~ ♡"
                                    ).random()
                                )
                                coroutineScope.launch {
                                    reactionProgress.snapTo(0f)
                                    val rJob = launch { reactionProgress.animateTo(1f, tween(850)) }
                                    val bJob = launch {
                                        blushAnim.snapTo(0f)
                                        blushAnim.animateTo(1f, tween(950))
                                    }
                                    rJob.join()
                                    bJob.join()
                                    activeReaction = PuppetReactionType.NONE
                                }
                            }
                            tappedTorso -> {
                                // Região 3: Tronco (Giro 2.5D de 360°, exibindo o figurino e reflexo)
                                activeReaction = PuppetReactionType.OUTFIT_TWIRL
                                val outfitLine = when (characterState.outfit) {
                                    MinaOutfit.LINGERIE, MinaOutfit.SWIMWEAR ->
                                        "F-ficou me olhando tão de perto assim?! Deixa eu dar uma voltinha então~ ♡"
                                    MinaOutfit.MAID ->
                                        "Ao seu dispor! Gostou do avental e do lacinho da Mina? ♪"
                                    MinaOutfit.KIMONO ->
                                        "Esse kimono de sakura fica lindo até de costas no espelho, né? 🌸"
                                    else ->
                                        "Deixa eu dar um giro 2.5D pra você ver todos os detalhes do figurino! ♪"
                                }
                                onReactionMessage(outfitLine)
                                coroutineScope.launch {
                                    val startYaw = yawAnim.value
                                    reactionProgress.snapTo(0f)
                                    val rJob = launch { reactionProgress.animateTo(1f, tween(1350)) }
                                    val spinJob = launch {
                                        yawAnim.animateTo(startYaw + 360f, tween(1350, easing = FastOutSlowInEasing))
                                        yawAnim.snapTo(normalizeAngleDeg(startYaw))
                                    }
                                    rJob.join()
                                    spinJob.join()
                                    activeReaction = PuppetReactionType.NONE
                                }
                            }
                            tappedLegsOrBody -> {
                                // Região 4: Pernas / Pés (Salto de cócegas!)
                                activeReaction = PuppetReactionType.TICKLE_HOP
                                onReactionMessage(
                                    listOf(
                                        "Ei! Isso faz cócegas nas minhas pernas! ♪",
                                        "Hahaha para, eu não aguento cócegas! ♡",
                                        "Quase me fez pular pra trás! ♪"
                                    ).random()
                                )
                                coroutineScope.launch {
                                    reactionProgress.snapTo(0f)
                                    reactionProgress.animateTo(1f, tween(750))
                                    activeReaction = PuppetReactionType.NONE
                                }
                            }
                            else -> {
                                // Região 5: Lugar vazio -> Onda de choque / Ripple e Mina caminha até lá!
                                tapRippleCenter = tap
                                coroutineScope.launch {
                                    tapRippleAnim.snapTo(0f)
                                    tapRippleAnim.animateTo(1f, tween(700))
                                    tapRippleCenter = null
                                }

                                val targetX = unzoomedTap.x / stageSize.width
                                val targetY = unzoomedTap.y / stageSize.height
                                val nearMirror = targetX < 0.34f && targetY < 0.78f
                                onReactionMessage(
                                    if (nearMirror) "Vou olhar meu reflexo ali no espelho! ✨"
                                    else listOf(
                                        "Indo até aí! ♪",
                                        "O que tem desse lado? ✨",
                                        "Caminhando pelo quarto com você~",
                                        "Já tô chegando aí! ♡"
                                    ).random()
                                )
                                walkToNormalized(targetX, targetY, showMirrorComment = nearMirror)
                            }
                        }
                    }
                }
        ) {
            stageSize = size
            val floorTopY = size.height * 0.70f

            // 1. Room Atmospheric Vignette over Mina Room Art
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NightVoid.copy(alpha = 0.75f),
                        NightPlum.copy(alpha = 0.38f),
                        Color(0xFF1A0F2C).copy(alpha = 0.74f),
                        NightVoid.copy(alpha = 0.94f)
                    )
                )
            )

            // 2. Tall Mirror on the Left Wall reflecting Mina's opposite side!
            val mirrorLeft = size.width * 0.045f
            val mirrorTop = size.height * 0.145f
            val mirrorW = size.width * 0.27f
            val mirrorH = floorTopY - mirrorTop + 20f
            if (mirrorW > 50f && mirrorH > 90f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xAA251742), Color(0xCC130C22))),
                    topLeft = Offset(mirrorLeft, mirrorTop),
                    size = Size(mirrorW, mirrorH),
                    cornerRadius = CornerRadius(20f, 20f)
                )
                clipRect(
                    left = mirrorLeft + 3f,
                    top = mirrorTop + 3f,
                    right = mirrorLeft + mirrorW - 3f,
                    bottom = mirrorTop + mirrorH - 3f
                ) {
                    val mirrorYaw = normalizeAngleDeg(effectiveYaw + 180f)
                    val mScale = (minOf(size.width, size.height) / 510f).coerceIn(0.62f, 1.08f)
                    val mirrorAnchorX = mirrorLeft + mirrorW * (0.28f + posX.value * 0.44f)
                    val mirrorGroundY = mirrorTop + mirrorH - 14f
                    val mirrorPoses = computeGroundedRigPoses(
                        bones = characterState.rig.bones,
                        animation = effectiveAnimation,
                        phase = animPhase,
                        anchorCenterX = mirrorAnchorX,
                        groundY = mirrorGroundY,
                        scale = mScale,
                        effectiveYawDeg = mirrorYaw,
                        reaction = activeReaction,
                        reactionProgress = reactionProgress.value
                    )
                    drawMinaPuppet(
                        sprites = sprites,
                        characterState = characterState,
                        poses = mirrorPoses,
                        effectiveYawDeg = mirrorYaw,
                        scale = mScale,
                        groundY = mirrorGroundY,
                        animPhase = animPhase,
                        isBlinking = isBlinking,
                        isSpeaking = isSpeaking,
                        lipSyncAmplitude = lipSyncAmplitude,
                        isBlushing = activeReaction == PuppetReactionType.HEADPAT || activeReaction == PuppetReactionType.FACE_TOUCH,
                        alphaOverride = 0.65f,
                        drawShadow = false
                    )
                }
                // Diagonal mirror glass sheen + sakura glowing frame
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(mirrorLeft + 14f, mirrorTop + 24f),
                    end = Offset(mirrorLeft + mirrorW - 14f, mirrorTop + 96f),
                    strokeWidth = 10f
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(
                            SakuraPink.copy(alpha = 0.65f),
                            LavenderGlow.copy(alpha = 0.5f),
                            lightingPreset.auraPrimary.copy(alpha = 0.5f)
                        )
                    ),
                    topLeft = Offset(mirrorLeft, mirrorTop),
                    size = Size(mirrorW, mirrorH),
                    cornerRadius = CornerRadius(20f, 20f),
                    style = Stroke(width = 2.5f)
                )
            }

            // 3. Glossy Reflective Floor
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF281944), Color(0xFF140D22), NightVoid),
                    startY = floorTopY,
                    endY = size.height
                ),
                topLeft = Offset(0f, floorTopY),
                size = Size(size.width, size.height - floorTopY)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        SakuraPink.copy(alpha = 0.65f),
                        LavenderGlow.copy(alpha = 0.6f),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, floorTopY),
                end = Offset(size.width, floorTopY),
                strokeWidth = 2.5f
            )

            // 4. Drifting Sakura Petals with Sinusoidal Drift
            val petals = listOf(
                Triple(0.16f, 0.12f, 9f),
                Triple(0.45f, 0.32f, 8f),
                Triple(0.72f, 0.18f, 11f),
                Triple(0.86f, 0.52f, 9f),
                Triple(0.28f, 0.62f, 8f)
            )
            petals.forEachIndexed { idx, (xFrac, yStart, pSize) ->
                val speed = 0.8f + idx * 0.14f
                val yFrac = (yStart + petalProgress * speed) % 1.0f
                val sway = sin((petalProgress * 2 * PI * speed + idx).toDouble()).toFloat() * 16f
                val center = Offset(size.width * xFrac + sway, size.height * yFrac)
                rotate(degrees = idx * 45f + petalProgress * 160f, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y - pSize)
                        quadraticTo(
                            center.x + pSize * 0.85f,
                            center.y - pSize * 0.15f,
                            center.x,
                            center.y + pSize * 0.75f
                        )
                        quadraticTo(
                            center.x - pSize * 0.85f,
                            center.y - pSize * 0.15f,
                            center.x,
                            center.y - pSize
                        )
                        close()
                    }
                    drawPath(path = path, color = SakuraPetal.copy(alpha = 0.28f))
                }
            }

            // 5. Empty-Space Tap Ripple Ring
            tapRippleCenter?.let { center ->
                val p = tapRippleAnim.value
                drawCircle(
                    color = SakuraPinkBright.copy(alpha = (1f - p) * 0.80f),
                    radius = 12f + p * 58f,
                    center = center,
                    style = Stroke(width = 3.2f)
                )
                drawCircle(
                    color = lightingPreset.auraPrimary.copy(alpha = (1f - p) * 0.55f),
                    radius = 6f + p * 30f,
                    center = center,
                    style = Stroke(width = 2f)
                )
            }

            // ==========================================
            // CAMADA 2: Motor da Personagem e Câmera
            // Transformação com pivot estritamente ancorado em (50%, 82%)
            // ==========================================
            val cameraPivot = Offset(size.width * 0.50f, size.height * 0.82f)

            withTransform({
                scale(
                    scaleX = cameraZoom,
                    scaleY = cameraZoom,
                    pivot = cameraPivot
                )
            }) {
                // Perspective depth factor based on Mina's position on the room floor
                val depthFactor = ((posY.value - 0.70f) / 0.20f).coerceIn(0f, 1f)
                val puppetScale = (minOf(size.width, size.height) / 340f).coerceIn(0.92f, 1.65f) * (0.88f + depthFactor * 0.20f)
                val anchorX = size.width * posX.value
                val groundY = size.height * posY.value
                val targetH = 246f * puppetScale

                // 2.1 Reactive Glowing Aura behind Mina (linked to relationship bond, speech amplitude & reaction)
                val auraPulse = sin(animPhase * 2f) * 8f * puppetScale + lipSyncAmplitude * 32f * puppetScale
                val auraRadius = (targetH * 0.44f + auraPulse).coerceAtLeast(60f)
                val auraCenter = Offset(anchorX, groundY - targetH * 0.52f)
                val bondAffinityNorm = (relationshipBond.toFloat() / 100f).coerceIn(0.4f, 1.4f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            lightingPreset.auraPrimary.copy(alpha = (0.28f + lipSyncAmplitude * 0.22f) * bondAffinityNorm),
                            lightingPreset.auraSecondary.copy(alpha = (0.16f + lipSyncAmplitude * 0.12f) * bondAffinityNorm),
                            Color.Transparent
                        ),
                        center = auraCenter,
                        radius = auraRadius
                    ),
                    center = auraCenter,
                    radius = auraRadius
                )

                // 2.2 Soft glossy floor reflection beneath Mina's feet
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(SakuraPink.copy(alpha = 0.28f), LavenderGlow.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(anchorX, groundY + 18f * puppetScale),
                        radius = 42f * puppetScale
                    ),
                    topLeft = Offset(anchorX - 32f * puppetScale, groundY + 4f * puppetScale),
                    size = Size(64f * puppetScale, 42f * puppetScale)
                )

                // 2.3 Main Living Mina Model (Canonical full-body with continuous organic mesh animation)
                val poses = computeGroundedRigPoses(
                    bones = characterState.rig.bones,
                    animation = effectiveAnimation,
                    phase = animPhase,
                    anchorCenterX = anchorX,
                    groundY = groundY,
                    scale = puppetScale,
                    effectiveYawDeg = effectiveYaw,
                    reaction = activeReaction,
                    reactionProgress = reactionProgress.value
                )

                val zones = drawMinaPuppet(
                    sprites = sprites,
                    characterState = characterState,
                    poses = poses,
                    effectiveYawDeg = effectiveYaw,
                    scale = puppetScale,
                    groundY = groundY,
                    animPhase = animPhase,
                    isBlinking = isBlinking,
                    isSpeaking = isSpeaking,
                    lipSyncAmplitude = lipSyncAmplitude,
                    isBlushing = activeReaction == PuppetReactionType.HEADPAT ||
                        activeReaction == PuppetReactionType.FACE_TOUCH ||
                        blushAnim.value > 0.05f,
                    showSkeletonOverlay = false
                )
                latestHitZones = zones

                // 2.4 Floating Hearts Effect on Headpat
                if (activeReaction == PuppetReactionType.HEADPAT) {
                    val hp = heartsAnim.value
                    listOf(-18f, 4f, 20f).forEachIndexed { idx, xOff ->
                        val hY = zones.headCenter.y - (26f + hp * 48f + idx * 10f) * puppetScale
                        val hX = zones.headCenter.x + xOff * puppetScale
                        drawCircle(
                            color = SakuraPinkBright.copy(alpha = (1f - hp) * 0.9f),
                            radius = (5.5f - idx * 0.8f) * puppetScale,
                            center = Offset(hX, hY)
                        )
                    }
                }

                // 2.5 Cheek Blush Glow on Face Touch
                if (activeReaction == PuppetReactionType.FACE_TOUCH || blushAnim.value > 0.05f) {
                    val bp = blushAnim.value
                    val blushAlpha = ((1f - bp) * 0.65f).coerceAtLeast(0f)
                    listOf(-12f, 12f).forEach { xOff ->
                        drawCircle(
                            color = Color(0xFFFB7185).copy(alpha = blushAlpha),
                            radius = 9f * puppetScale,
                            center = Offset(zones.faceCenter.x + xOff * puppetScale, zones.faceCenter.y + 4f * puppetScale)
                        )
                    }
                }
            }
        }
    }
}
