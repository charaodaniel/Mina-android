package com.example.animation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.character.BoneNode
import com.example.character.CharacterState
import com.example.character.MinaAnimation
import com.example.character.MinaExpression
import com.example.character.MinaOutfit
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.MinaHairGold
import com.example.ui.theme.MintOnline
import com.example.ui.theme.SakuraPink
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class ComputedBonePose(
    val bone: BoneNode,
    val start: Offset,
    val end: Offset,
    val pivot: Offset,
    val angleDeg: Float
)

data class PuppetHitZones(
    val headCenter: Offset,
    val headRadius: Float,
    val faceCenter: Offset,
    val torsoCenter: Offset,
    val torsoRadius: Float,
    val legsCenter: Offset,
    val fullBounds: Rect
)

enum class PuppetReactionType {
    NONE,
    HEADPAT,
    FACE_TOUCH,
    OUTFIT_TWIRL,
    TICKLE_HOP,
    LOOK_CURIOUS
}

fun normalizeAngleDeg(deg: Float): Float {
    var a = deg % 360f
    if (a > 180f) a -= 360f
    if (a < -180f) a += 360f
    return a
}

/**
 * Computes grounded 2.5D skeletal poses with proximal anatomical joint pivots and
 * floor-contact snapping so Mina stands firmly on groundY instead of dangling.
 */
fun computeGroundedRigPoses(
    bones: List<BoneNode>,
    animation: MinaAnimation,
    phase: Float,
    anchorCenterX: Float,
    groundY: Float,
    scale: Float,
    effectiveYawDeg: Float,
    reaction: PuppetReactionType = PuppetReactionType.NONE,
    reactionProgress: Float = 0f
): List<ComputedBonePose> {
    val yawRad = Math.toRadians(effectiveYawDeg.toDouble())
    val cosYaw = cos(yawRad).toFloat()
    val sinYaw = sin(yawRad).toFloat()

    val breathLift = sin(phase) * 1.4f * scale
    val walkBob = if (animation == MinaAnimation.WALK) -abs(sin(phase * 2f)) * 4f * scale else 0f
    val jumpLift = when {
        animation == MinaAnimation.JUMP_JOY -> -abs(sin(phase * 1.5f)) * 28f * scale
        reaction == PuppetReactionType.TICKLE_HOP -> -sin(reactionProgress * PI).toFloat() * 18f * scale
        reaction == PuppetReactionType.HEADPAT -> sin(reactionProgress * PI).toFloat() * 3f * scale
        else -> 0f
    }

    val initialRoot = Offset(anchorCenterX, groundY - 122f * scale + breathLift + walkBob + jumpLift)

    val endMap = mutableMapOf<String, Offset>()
    val startMap = mutableMapOf<String, Offset>()
    val absAngleMap = mutableMapOf<String, Float>()
    val rawPoses = mutableListOf<ComputedBonePose>()

    fun animatedDelta(boneId: String): Float {
        val reactionDelta = when (reaction) {
            PuppetReactionType.HEADPAT -> when (boneId) {
                "head" -> sin(reactionProgress * PI * 2f).toFloat() * 9f
                "arm_left" -> -16f * sin(reactionProgress * PI).toFloat()
                "arm_right" -> 16f * sin(reactionProgress * PI).toFloat()
                else -> 0f
            }
            PuppetReactionType.OUTFIT_TWIRL -> when (boneId) {
                "arm_left" -> -40f * sin(reactionProgress * PI).toFloat()
                "arm_right" -> 40f * sin(reactionProgress * PI).toFloat()
                "hair_back" -> 14f * sin(reactionProgress * PI * 2f).toFloat()
                else -> 0f
            }
            PuppetReactionType.TICKLE_HOP -> when (boneId) {
                "arm_left" -> -55f * sin(reactionProgress * PI).toFloat()
                "arm_right" -> 55f * sin(reactionProgress * PI).toFloat()
                "shin_left" -> 18f * sin(reactionProgress * PI).toFloat()
                "shin_right" -> -18f * sin(reactionProgress * PI).toFloat()
                else -> 0f
            }
            PuppetReactionType.LOOK_CURIOUS -> when (boneId) {
                "head" -> 8f * sin(reactionProgress * PI).toFloat()
                else -> 0f
            }
            PuppetReactionType.FACE_TOUCH -> when (boneId) {
                "head" -> 4f * sin(reactionProgress * PI).toFloat()
                "hair_bangs" -> -3f * sin(reactionProgress * PI * 2f).toFloat()
                else -> 0f
            }
            PuppetReactionType.NONE -> 0f
        }

        val baseAnim = when (animation) {
            MinaAnimation.IDLE -> when (boneId) {
                "hair_back" -> sin(phase) * 3.5f
                "arm_left" -> sin(phase) * 2.5f
                "arm_right" -> -sin(phase) * 2.5f
                "head" -> sin(phase * 0.5f) * 2f
                else -> 0f
            }
            MinaAnimation.WAVE -> when (boneId) {
                "arm_right" -> -95f + sin(phase * 2f) * 14f
                "forearm_right" -> -35f + cos(phase * 2f) * 18f
                "head" -> sin(phase) * 4f
                "hair_back" -> sin(phase) * 4f
                else -> 0f
            }
            MinaAnimation.WALK -> when (boneId) {
                "thigh_left" -> sin(phase * 1.5f) * 16f
                "shin_left" -> max(0f, -sin(phase * 1.5f)) * 18f
                "thigh_right" -> -sin(phase * 1.5f) * 16f
                "shin_right" -> max(0f, sin(phase * 1.5f)) * 18f
                "arm_left" -> -sin(phase * 1.5f) * 15f
                "forearm_left" -> -10f - abs(sin(phase * 1.5f)) * 8f
                "arm_right" -> sin(phase * 1.5f) * 15f
                "forearm_right" -> 10f + abs(cos(phase * 1.5f)) * 8f
                "hair_back" -> sin(phase * 3f) * 6f
                else -> 0f
            }
            MinaAnimation.DANCE -> when (boneId) {
                "spine" -> sin(phase * 2f) * 6f
                "arm_left" -> -55f + sin(phase * 2f) * 18f
                "forearm_left" -> -22f + cos(phase * 2f) * 16f
                "arm_right" -> 55f + cos(phase * 2f) * 18f
                "forearm_right" -> 22f + sin(phase * 2f) * 16f
                "thigh_left" -> sin(phase * 2f) * 7f
                "thigh_right" -> -sin(phase * 2f) * 7f
                "head" -> cos(phase * 2f) * 6f
                "hair_back" -> -sin(phase * 2f) * 10f
                else -> 0f
            }
            MinaAnimation.TURN_360, MinaAnimation.TWIRL -> when (boneId) {
                "arm_left" -> -26f + sin(phase) * 10f
                "arm_right" -> 26f - sin(phase) * 10f
                "hair_back" -> sin(phase * 2f) * 12f
                else -> 0f
            }
            MinaAnimation.JUMP_JOY -> when (boneId) {
                "arm_left" -> -95f + sin(phase * 1.5f) * 12f
                "arm_right" -> 95f - sin(phase * 1.5f) * 12f
                "thigh_left" -> -12f * abs(sin(phase * 1.5f))
                "shin_left" -> 22f * abs(sin(phase * 1.5f))
                "thigh_right" -> 12f * abs(sin(phase * 1.5f))
                "shin_right" -> -22f * abs(sin(phase * 1.5f))
                "hair_back" -> abs(sin(phase * 1.5f)) * 14f
                else -> 0f
            }
        }
        return baseAnim + reactionDelta
    }

    fun baseDirectionDeg(boneId: String): Float = when (boneId) {
        "root", "spine", "chest", "neck", "head" -> -90f
        else -> 90f
    }

    val shoulderSpan = 16.5f * scale * cosYaw
    val hipSpan = 9.5f * scale * cosYaw

    for (bone in bones) {
        val parentEnd = bone.parentId?.let { endMap[it] } ?: initialRoot
        val parentStart = bone.parentId?.let { startMap[it] } ?: initialRoot

        val socketBase = when (bone.id) {
            "arm_left" -> Offset(parentEnd.x - shoulderSpan, parentEnd.y + 4f * scale)
            "arm_right" -> Offset(parentEnd.x + shoulderSpan, parentEnd.y + 4f * scale)
            "thigh_left" -> Offset(parentStart.x - hipSpan, parentStart.y + 2f * scale)
            "thigh_right" -> Offset(parentStart.x + hipSpan, parentStart.y + 2f * scale)
            "hair_back" -> {
                val headCenter = Offset((parentStart.x + parentEnd.x) / 2f, (parentStart.y + parentEnd.y) / 2f)
                Offset(headCenter.x - sinYaw * 5f * scale, parentEnd.y - 6f * scale)
            }
            else -> parentEnd
        }

        val start = Offset(
            socketBase.x + (bone.offsetX + (bone.pivotX - 0.5f) * 14f) * scale,
            socketBase.y + bone.offsetY * scale
        )

        val parentAngle = bone.parentId?.let { absAngleMap[it] }
        val baseDir = baseDirectionDeg(bone.id)
        val totalAngleDeg = when {
            bone.id in listOf("spine", "chest", "neck", "head") && parentAngle != null ->
                parentAngle + bone.rotationDeg + animatedDelta(bone.id)
            bone.id in listOf("forearm_left", "forearm_right", "shin_left", "shin_right") && parentAngle != null ->
                parentAngle + bone.rotationDeg + animatedDelta(bone.id)
            bone.id == "hair_back" ->
                baseDir + bone.rotationDeg + animatedDelta(bone.id) - sinYaw * 5f
            else ->
                baseDir + bone.rotationDeg * (if (cosYaw < 0f && bone.id.contains("arm")) -1f else 1f) + animatedDelta(bone.id)
        }

        val rad = Math.toRadians(totalAngleDeg.toDouble())
        val len = bone.length * scale
        val end = Offset(
            start.x + (cos(rad) * len).toFloat(),
            start.y + (sin(rad) * len).toFloat()
        )
        val pivot = Offset(
            start.x + (end.x - start.x) * bone.pivotY,
            start.y + (end.y - start.y) * bone.pivotY
        )

        startMap[bone.id] = start
        endMap[bone.id] = end
        absAngleMap[bone.id] = totalAngleDeg
        rawPoses.add(ComputedBonePose(bone, start, end, pivot, totalAngleDeg))
    }

    // Ground contact snapping
    val leftFootY = rawPoses.find { it.bone.id == "shin_left" }?.end?.y
    val rightFootY = rawPoses.find { it.bone.id == "shin_right" }?.end?.y
    val lowestFootY = listOfNotNull(leftFootY, rightFootY).maxOrNull() ?: groundY
    val desiredFootY = groundY + jumpLift
    val shiftY = desiredFootY - lowestFootY

    return if (abs(shiftY) > 0.05f) {
        rawPoses.map { pose ->
            pose.copy(
                start = Offset(pose.start.x, pose.start.y + shiftY),
                end = Offset(pose.end.x, pose.end.y + shiftY),
                pivot = Offset(pose.pivot.x, pose.pivot.y + shiftY)
            )
        }
    } else {
        rawPoses
    }
}

/**
 * Draws Mina using her real extracted pre-cut anime sprites:
 * - Modular Live2D Cut-Out Rig for Lingerie, Swimwear, Maid, and Sakura Kimono in front/light 3/4 view,
 *   where each real PNG body part & garment rotates cleanly around its anatomical joint pivot.
 * - Real 2.5D Turnaround Sprites (Front, 3/4 Side, Back) and Full Wardrobe Outfits for all other
 *   outfits & back/side turnaround angles, animated smoothly on the grounded skeletal rig.
 */
fun DrawScope.drawMinaPuppet(
    sprites: MinaSpriteBank,
    characterState: CharacterState,
    poses: List<ComputedBonePose>,
    effectiveYawDeg: Float,
    scale: Float,
    groundY: Float,
    animPhase: Float,
    isBlinking: Boolean = false,
    isSpeaking: Boolean = false,
    lipSyncAmplitude: Float = 0f,
    isBlushing: Boolean = false,
    showSkeletonOverlay: Boolean = false,
    selectedBoneId: String? = null,
    alphaOverride: Float = 1f,
    drawShadow: Boolean = true,
    preferModularRig: Boolean = false
): PuppetHitZones {
    val yawNorm = normalizeAngleDeg(effectiveYawDeg)
    val absYaw = abs(yawNorm)
    val yawRad = Math.toRadians(yawNorm.toDouble())
    val cosYaw = cos(yawRad).toFloat()
    val byId = poses.associateBy { it.bone.id }

    val root = byId["root"]
    val spine = byId["spine"]
    val chest = byId["chest"]
    val neck = byId["neck"]
    val head = byId["head"]
    val hairBack = byId["hair_back"]
    val armL = byId["arm_left"]
    val forearmL = byId["forearm_left"]
    val armR = byId["arm_right"]
    val forearmR = byId["forearm_right"]
    val thighL = byId["thigh_left"]
    val shinL = byId["shin_left"]
    val thighR = byId["thigh_right"]
    val shinR = byId["shin_right"]

    val centerX = root?.start?.x ?: (size.width / 2f)

    // 1. Grounded floor contact shadow
    if (drawShadow) {
        val lowestFoot = max(shinL?.end?.y ?: groundY, shinR?.end?.y ?: groundY)
        val airGap = (groundY - lowestFoot).coerceAtLeast(0f)
        val shadowScale = (1f - airGap / (90f * scale)).coerceIn(0.45f, 1f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.52f * shadowScale), Color.Transparent),
                center = Offset(centerX, groundY + 2f * scale),
                radius = 46f * scale * shadowScale
            ),
            topLeft = Offset(centerX - 42f * scale * shadowScale, groundY - 8f * scale * shadowScale),
            size = Size(84f * scale * shadowScale, 18f * scale * shadowScale)
        )
    }

    // Default to Canonical Full-Body PNG models with continuous mesh animation unless modular rig is explicitly preferred in Studio
    val useModularRig = preferModularRig && absYaw < 48f

    if (useModularRig) {
        drawModularCutOutRig(
            sprites = sprites,
            characterState = characterState,
            byId = byId,
            cosYaw = cosYaw,
            scale = scale,
            animPhase = animPhase,
            isBlinking = isBlinking,
            isSpeaking = isSpeaking,
            isBlushing = isBlushing,
            alpha = alphaOverride
        )
    } else {
        drawTurnaroundOrWardrobeSprite(
            sprites = sprites,
            characterState = characterState,
            root = root,
            spine = spine,
            head = head,
            shinL = shinL,
            shinR = shinR,
            yawNorm = yawNorm,
            scale = scale,
            groundY = groundY,
            animPhase = animPhase,
            isBlinking = isBlinking,
            isSpeaking = isSpeaking,
            lipSyncAmplitude = lipSyncAmplitude,
            alpha = alphaOverride
        )
    }

    // Optional Studio Skeleton Bones & Anatomical Pivot Overlay
    if (showSkeletonOverlay) {
        poses.forEach { pose ->
            val isSelected = pose.bone.id == selectedBoneId
            val boneColor = when {
                isSelected -> MintOnline
                pose.bone.id.contains("hair") -> MinaHairGold
                else -> LavenderGlow
            }
            drawLine(
                color = boneColor.copy(alpha = if (isSelected) 0.95f else 0.72f),
                start = pose.start,
                end = pose.end,
                strokeWidth = if (isSelected) 4.5f else 2.5f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White,
                radius = if (isSelected) 6f else 4f,
                center = pose.start
            )
            drawCircle(
                color = if (isSelected) MintOnline else SakuraPink,
                radius = if (isSelected) 5.5f else 3.5f,
                center = pose.pivot
            )
        }
    }

    val lowestFoot = max(shinL?.end?.y ?: groundY, shinR?.end?.y ?: groundY)
    val headTopY = (head?.end?.y ?: (groundY - 244f * scale)) - 14f * scale
    val targetH = (lowestFoot - headTopY).coerceAtLeast(180f * scale)
    val approxW = targetH * 0.35f

    val headCenter = Offset(centerX, lowestFoot - targetH * 0.90f)
    val faceCenter = Offset(centerX, lowestFoot - targetH * 0.78f)
    val torsoCenter = Offset(centerX, lowestFoot - targetH * 0.52f)
    val legsCenter = Offset(centerX, lowestFoot - targetH * 0.22f)
    val bounds = Rect(
        left = centerX - approxW,
        top = lowestFoot - targetH - 6f * scale,
        right = centerX + approxW,
        bottom = lowestFoot + 6f * scale
    )

    return PuppetHitZones(
        headCenter = headCenter,
        headRadius = 30f * scale,
        faceCenter = faceCenter,
        torsoCenter = torsoCenter,
        torsoRadius = 36f * scale,
        legsCenter = legsCenter,
        fullBounds = bounds
    )
}

private fun DrawScope.drawSpriteAtPivot(
    bitmap: ImageBitmap,
    anchor: Offset,
    dstWidth: Float,
    dstHeight: Float,
    pivotFractionX: Float,
    pivotFractionY: Float,
    rotationDeg: Float,
    scaleX: Float = 1f,
    alpha: Float = 1f
) {
    val wInt = dstWidth.roundToInt().coerceAtLeast(1)
    val hInt = dstHeight.roundToInt().coerceAtLeast(1)
    val left = (anchor.x - dstWidth * pivotFractionX).roundToInt()
    val top = (anchor.y - dstHeight * pivotFractionY).roundToInt()
    withTransform({
        rotate(degrees = rotationDeg, pivot = anchor)
        if (scaleX != 1f) {
            scale(scaleX = scaleX, scaleY = 1f, pivot = anchor)
        }
    }) {
        drawImage(
            image = bitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(wInt, hInt),
            alpha = alpha
        )
    }
}

private fun DrawScope.drawModularCutOutRig(
    sprites: MinaSpriteBank,
    characterState: CharacterState,
    byId: Map<String, ComputedBonePose>,
    cosYaw: Float,
    scale: Float,
    animPhase: Float,
    isBlinking: Boolean,
    isSpeaking: Boolean,
    isBlushing: Boolean,
    alpha: Float
) {
    // Unified native sheet pixel -> canvas unit ratio
    val u = 0.388f * scale
    val horizScale = abs(cosYaw).coerceIn(0.68f, 1f)

    val root = byId["root"]
    val spine = byId["spine"]
    val chest = byId["chest"]
    val neck = byId["neck"]
    val head = byId["head"]
    val hairBack = byId["hair_back"]
    val armL = byId["arm_left"]
    val forearmL = byId["forearm_left"]
    val armR = byId["arm_right"]
    val forearmR = byId["forearm_right"]
    val thighL = byId["thigh_left"]
    val shinL = byId["shin_left"]
    val thighR = byId["thigh_right"]
    val shinR = byId["shin_right"]

    // 1. Long Blonde Back Hair (behind body)
    if (hairBack != null && head != null) {
        val hairRot = hairBack.angleDeg - 90f
        drawSpriteAtPivot(
            bitmap = sprites.hairBack,
            anchor = Offset(head.end.x, head.end.y - 8f * scale),
            dstWidth = sprites.hairBack.width * u * horizScale,
            dstHeight = sprites.hairBack.height * u * 1.05f,
            pivotFractionX = 0.5f,
            pivotFractionY = 0.08f,
            rotationDeg = hairRot,
            alpha = alpha
        )
    }

    // 2. Legs (Bare + Mary-Janes for Lingerie/Swimwear, White Thigh-High Socks for Maid/Kimono)
    fun drawLeg(thigh: ComputedBonePose?, shin: ComputedBonePose?, isLeft: Boolean) {
        if (thigh == null || shin == null) return
        val useSocks = characterState.outfit == MinaOutfit.MAID || characterState.outfit == MinaOutfit.KIMONO
        val legBmp = if (useSocks) {
            if (isLeft) sprites.legSocksL else sprites.legSocksR
        } else {
            if (isLeft) sprites.legL else sprites.legR
        }
        val dx = shin.end.x - thigh.start.x
        val dy = shin.end.y - thigh.start.y
        val targetLen = hypot(dx, dy).coerceAtLeast(24f * scale)
        val legAngle = (Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat() - 90f)
        val w = legBmp.width * (targetLen / legBmp.height.toFloat())
        drawSpriteAtPivot(
            bitmap = legBmp,
            anchor = thigh.start,
            dstWidth = w * 1.04f,
            dstHeight = targetLen * 1.03f,
            pivotFractionX = 0.5f,
            pivotFractionY = 0.03f,
            rotationDeg = legAngle,
            alpha = alpha
        )
    }
    drawLeg(thighL, shinL, isLeft = true)
    drawLeg(thighR, shinR, isLeft = false)

    // 3. Arms & Forearms (behind torso slightly at shoulder socket, forearms overlap elbow smoothly)
    fun drawArm(arm: ComputedBonePose?, forearm: ComputedBonePose?, isLeft: Boolean) {
        if (arm == null || forearm == null) return
        val isKimono = characterState.outfit == MinaOutfit.KIMONO
        val upperBmp = if (isLeft) sprites.armL else sprites.armR
        val lowerBmp = when {
            isKimono -> if (isLeft) sprites.sleeveL else sprites.sleeveR
            else -> if (isLeft) sprites.forearmL else sprites.forearmR
        }
        val upperRot = arm.angleDeg - 90f
        val lowerRot = forearm.angleDeg - 90f

        drawSpriteAtPivot(
            bitmap = upperBmp,
            anchor = arm.start,
            dstWidth = upperBmp.width * u * 1.02f,
            dstHeight = upperBmp.height * u * 1.08f,
            pivotFractionX = if (isLeft) 0.58f else 0.42f,
            pivotFractionY = arm.bone.pivotY.coerceIn(0.05f, 0.25f),
            rotationDeg = upperRot,
            alpha = alpha
        )
        drawSpriteAtPivot(
            bitmap = lowerBmp,
            anchor = Offset(
                forearm.start.x + (arm.end.x - forearm.start.x) * 0.4f,
                forearm.start.y - 3f * scale
            ),
            dstWidth = lowerBmp.width * u * (if (isKimono) 0.92f else 0.98f),
            dstHeight = lowerBmp.height * u * (if (isKimono) 0.92f else 0.98f),
            pivotFractionX = if (isLeft) 0.65f else 0.35f,
            pivotFractionY = forearm.bone.pivotY.coerceIn(0.04f, 0.22f),
            rotationDeg = lowerRot,
            alpha = alpha
        )
    }
    drawArm(armL, forearmL, isLeft = true)
    drawArm(armR, forearmR, isLeft = false)

    // 4. Torso Base + Outfit Overlays
    if (root != null && chest != null) {
        val torsoRot = ((spine?.angleDeg ?: -90f) + 90f) * 0.65f
        val torsoAnchor = root.start
        val torsoW = sprites.torsoLingerie.width * u * horizScale
        val torsoH = sprites.torsoLingerie.height * u
        drawSpriteAtPivot(
            bitmap = sprites.torsoLingerie,
            anchor = torsoAnchor,
            dstWidth = torsoW,
            dstHeight = torsoH,
            pivotFractionX = 0.5f,
            pivotFractionY = 0.88f,
            rotationDeg = torsoRot,
            alpha = alpha
        )

        when (characterState.outfit) {
            MinaOutfit.KIMONO -> {
                drawSpriteAtPivot(
                    bitmap = sprites.dressSakura,
                    anchor = Offset(chest.end.x, chest.end.y - 2f * scale),
                    dstWidth = sprites.dressSakura.width * u * horizScale,
                    dstHeight = sprites.dressSakura.height * u,
                    pivotFractionX = 0.5f,
                    pivotFractionY = 0.06f,
                    rotationDeg = torsoRot,
                    alpha = alpha
                )
            }
            MinaOutfit.MAID -> {
                drawSpriteAtPivot(
                    bitmap = sprites.maidBodice,
                    anchor = Offset(chest.end.x, chest.end.y - 2f * scale),
                    dstWidth = sprites.maidBodice.width * u * horizScale,
                    dstHeight = sprites.maidBodice.height * u,
                    pivotFractionX = 0.5f,
                    pivotFractionY = 0.14f,
                    rotationDeg = torsoRot,
                    alpha = alpha
                )
                drawSpriteAtPivot(
                    bitmap = sprites.maidSkirt,
                    anchor = torsoAnchor,
                    dstWidth = sprites.maidSkirt.width * u * horizScale,
                    dstHeight = sprites.maidSkirt.height * u,
                    pivotFractionX = 0.5f,
                    pivotFractionY = 0.25f,
                    rotationDeg = torsoRot,
                    alpha = alpha
                )
                drawSpriteAtPivot(
                    bitmap = sprites.maidApron,
                    anchor = torsoAnchor,
                    dstWidth = sprites.maidApron.width * u * horizScale,
                    dstHeight = sprites.maidApron.height * u,
                    pivotFractionX = 0.5f,
                    pivotFractionY = 0.14f,
                    rotationDeg = torsoRot,
                    alpha = alpha
                )
            }
            else -> Unit // Lingerie & Swimwear showcase torsoLingerie directly
        }
    }

    // 5. Choker Accessory on Neck
    if (characterState.hasChoker && neck != null) {
        val neckMid = Offset((neck.start.x + neck.end.x) / 2f, (neck.start.y + neck.end.y) / 2f)
        drawSpriteAtPivot(
            bitmap = sprites.chokerProp,
            anchor = neckMid,
            dstWidth = 17f * scale * horizScale,
            dstHeight = 9f * scale,
            pivotFractionX = 0.5f,
            pivotFractionY = 0.5f,
            rotationDeg = neck.angleDeg + 90f,
            alpha = alpha
        )
    }

    // 6. Head + Face + Bangs + Accessories
    if (head != null) {
        val headRot = head.angleDeg + 90f
        val headAnchor = head.start
        val useBuiltInGlassesHead = characterState.hasGlasses
        val headBmp = if (useBuiltInGlassesHead) sprites.headGlasses else sprites.headBase
        val headScale = if (useBuiltInGlassesHead) u * 0.94f else u * 1.12f
        val headW = headBmp.width * headScale * horizScale
        val headH = headBmp.height * headScale

        drawSpriteAtPivot(
            bitmap = headBmp,
            anchor = headAnchor,
            dstWidth = headW,
            dstHeight = headH,
            pivotFractionX = head.bone.pivotX.coerceIn(0.25f, 0.75f),
            pivotFractionY = 0.94f,
            rotationDeg = headRot,
            alpha = alpha
        )

        // Subtle live blink / mouth lip-sync overlay ONLY during blink or speaking
        val faceCenter = Offset(
            (head.start.x + head.end.x) / 2f,
            head.start.y - headH * 0.44f
        )
        if (isBlushing || characterState.expression == MinaExpression.PROVOCATIVA) {
            drawCircle(
                color = Color(0xFFFB7185).copy(alpha = 0.24f * alpha),
                radius = 5.5f * scale,
                center = Offset(faceCenter.x - 8.5f * scale, faceCenter.y + 7f * scale)
            )
            drawCircle(
                color = Color(0xFFFB7185).copy(alpha = 0.24f * alpha),
                radius = 5.5f * scale,
                center = Offset(faceCenter.x + 8.5f * scale, faceCenter.y + 7f * scale)
            )
        }
        if (isBlinking || characterState.expression == MinaExpression.SONOLENTA) {
            drawLine(
                color = Color(0xFFFAD3C3).copy(alpha = 0.9f * alpha),
                start = Offset(faceCenter.x - 11f * scale, faceCenter.y + 3f * scale),
                end = Offset(faceCenter.x - 3.5f * scale, faceCenter.y + 3f * scale),
                strokeWidth = 4.5f * scale,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFFAD3C3).copy(alpha = 0.9f * alpha),
                start = Offset(faceCenter.x + 3.5f * scale, faceCenter.y + 3f * scale),
                end = Offset(faceCenter.x + 11f * scale, faceCenter.y + 3f * scale),
                strokeWidth = 4.5f * scale,
                cap = StrokeCap.Round
            )
        }
        if (isSpeaking) {
            val openH = (2.0f + abs(sin(animPhase * 4.5f)) * 3.5f) * scale
            drawOval(
                color = Color(0xFFEC4899).copy(alpha = 0.85f * alpha),
                topLeft = Offset(faceCenter.x - 3.2f * scale, faceCenter.y + 12.2f * scale - openH / 2f),
                size = Size(6.4f * scale, openH)
            )
        }

        // Front Bangs or Maid Headband Hair Crown
        val isMaid = characterState.outfit == MinaOutfit.MAID
        val bangsBmp = if (isMaid) sprites.headMaid else sprites.bangs
        val bangsAnchor = Offset(headAnchor.x, headAnchor.y - headH * 0.98f)
        drawSpriteAtPivot(
            bitmap = bangsBmp,
            anchor = bangsAnchor,
            dstWidth = bangsBmp.width * u * 1.05f * horizScale,
            dstHeight = bangsBmp.height * u * 1.05f,
            pivotFractionX = 0.5f,
            pivotFractionY = 0.08f,
            rotationDeg = headRot,
            alpha = alpha
        )

        // Sakura Flower Hairclip on upper-right side of bangs (Maid already includes it!)
        if (characterState.hasSakuraClip && !isMaid) {
            drawSpriteAtPivot(
                bitmap = sprites.sakuraClipProp,
                anchor = Offset(headAnchor.x + 13f * scale * horizScale, bangsAnchor.y + 8f * scale),
                dstWidth = 14f * scale,
                dstHeight = 14f * scale,
                pivotFractionX = 0.5f,
                pivotFractionY = 0.5f,
                rotationDeg = headRot,
                alpha = alpha
            )
        }
    }
}

private fun DrawScope.drawTurnaroundOrWardrobeSprite(
    sprites: MinaSpriteBank,
    characterState: CharacterState,
    root: ComputedBonePose?,
    spine: ComputedBonePose?,
    head: ComputedBonePose?,
    shinL: ComputedBonePose?,
    shinR: ComputedBonePose?,
    yawNorm: Float,
    scale: Float,
    groundY: Float,
    animPhase: Float,
    isBlinking: Boolean,
    isSpeaking: Boolean,
    lipSyncAmplitude: Float = 0f,
    alpha: Float
) {
    val absYaw = abs(yawNorm)
    val isBack = absYaw >= 122f
    val isSide = absYaw in 45f..122f
    val flipX = if (yawNorm < 0f && (isSide || isBack)) -1f else 1f

    val isLingerie = characterState.outfit == MinaOutfit.LINGERIE || characterState.outfit == MinaOutfit.SWIMWEAR
    val isCasual = characterState.outfit == MinaOutfit.DIA_A_DIA || characterState.outfit == MinaOutfit.CASUAL

    val bitmap = when {
        isLingerie -> when {
            isBack -> sprites.turnLingerieBack
            isSide -> sprites.turnLingerieSide
            else -> sprites.turnLingerieFront
        }
        isBack -> sprites.turnCasualBack
        isSide && isCasual -> sprites.turnCasualSide
        isSide -> sprites.turnCasualSide
        else -> sprites.spriteForWardrobe(characterState.outfit)
    }

    // Grounded target height based on actual rig height (~246 * scale)
    val lowestFoot = max(shinL?.end?.y ?: groundY, shinR?.end?.y ?: groundY)
    val headTopY = (head?.end?.y ?: (groundY - 244f * scale)) - 14f * scale
    val targetH = (lowestFoot - headTopY).coerceAtLeast(180f * scale)
    val aspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
    val rawW = targetH * aspect

    // Subtle 2.5D width foreshortening when transitioning between front, side, and back angles
    val angleForeshorten = when {
        absYaw < 45f -> 1f - (absYaw / 45f) * 0.14f
        absYaw < 122f -> 0.90f + 0.10f * sin(((absYaw - 45f) / 77f) * PI).toFloat()
        else -> 0.92f + ((absYaw - 122f) / 58f) * 0.08f
    }

    // Continuous mesh-like breathing: organic chest squash-and-stretch
    val breathScaleY = 1f + sin(animPhase * 2f) * 0.014f
    val breathScaleX = 1f - sin(animPhase * 2f) * 0.007f
    val walkTilt = if (characterState.animation == MinaAnimation.WALK) sin(animPhase * 1.5f) * 3.2f else 0f
    val spineTilt = ((spine?.angleDeg ?: -90f) + 90f) * 0.35f + walkTilt
    val anchorX = root?.start?.x ?: (size.width / 2f)
    val footGroundAnchor = Offset(anchorX, lowestFoot)

    drawSpriteAtPivot(
        bitmap = bitmap,
        anchor = footGroundAnchor,
        dstWidth = rawW * angleForeshorten * breathScaleX,
        dstHeight = targetH * breathScaleY,
        pivotFractionX = 0.5f,
        pivotFractionY = 0.985f,
        rotationDeg = spineTilt,
        scaleX = flipX,
        alpha = alpha
    )

    // Dynamic lip-sync & expression feedback in front/slight angle views
    if (!isBack && absYaw < 45f && (isSpeaking || isBlinking || lipSyncAmplitude > 0.05f)) {
        val faceApproxY = lowestFoot - targetH * 0.855f
        if (isSpeaking || lipSyncAmplitude > 0.05f) {
            val effectiveAmp = max(lipSyncAmplitude, if (isSpeaking) (0.22f + 0.38f * abs(sin(animPhase * 5f))) else 0f)
            val openH = (1.6f + effectiveAmp * 5.0f) * scale
            val openW = (4.2f + effectiveAmp * 3.2f) * scale
            drawOval(
                color = Color(0xFFE11D48).copy(alpha = 0.85f * alpha),
                topLeft = Offset(anchorX - openW / 2f, faceApproxY + 7.5f * scale - openH / 2f),
                size = Size(openW, openH)
            )
        }
    }
}
