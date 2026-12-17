package com.example.animation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import com.example.R
import com.example.character.MinaOutfit

/**
 * Pre-loaded cache of Mina's pre-cut anime Live2D parts, 2.5D turnaround angles,
 * and full wardrobe outfit sprites.
 */
data class MinaSpriteBank(
    // Modular Live2D Cut-Out Parts
    val headBase: ImageBitmap,
    val headGlasses: ImageBitmap,
    val headMaid: ImageBitmap,
    val bangs: ImageBitmap,
    val hairBack: ImageBitmap,
    val torsoLingerie: ImageBitmap,
    val armL: ImageBitmap,
    val armR: ImageBitmap,
    val forearmL: ImageBitmap,
    val forearmR: ImageBitmap,
    val legL: ImageBitmap,
    val legR: ImageBitmap,
    val legSocksL: ImageBitmap,
    val legSocksR: ImageBitmap,
    val dressSakura: ImageBitmap,
    val sleeveL: ImageBitmap,
    val sleeveR: ImageBitmap,
    val maidBodice: ImageBitmap,
    val maidApron: ImageBitmap,
    val maidSkirt: ImageBitmap,
    val glassesProp: ImageBitmap,
    val sakuraClipProp: ImageBitmap,
    val chokerProp: ImageBitmap,

    // 2.5D Turnaround Views (Front / 3/4 Side / Back)
    val turnLingerieFront: ImageBitmap,
    val turnLingerieSide: ImageBitmap,
    val turnLingerieBack: ImageBitmap,
    val turnCasualFront: ImageBitmap,
    val turnCasualSide: ImageBitmap,
    val turnCasualBack: ImageBitmap,

    // Full Wardrobe Outfits
    val outfitLingerieFull: ImageBitmap,
    val outfitCasual: ImageBitmap,
    val outfitFormal: ImageBitmap,
    val outfitEscolar: ImageBitmap,
    val outfitMaid: ImageBitmap,
    val outfitKimono: ImageBitmap,
    val outfitDormir: ImageBitmap,
    val outfitEsporte: ImageBitmap,
    val outfitInverno: ImageBitmap,
    val outfitNoite: ImageBitmap
) {
    fun spriteForWardrobe(outfit: MinaOutfit): ImageBitmap = when (outfit) {
        MinaOutfit.LINGERIE, MinaOutfit.SWIMWEAR -> turnLingerieFront
        MinaOutfit.DIA_A_DIA, MinaOutfit.CASUAL -> turnCasualFront
        MinaOutfit.TRABALHO, MinaOutfit.FORMAL -> outfitFormal
        MinaOutfit.ESCOLAR -> outfitEscolar
        MinaOutfit.MAID -> outfitMaid
        MinaOutfit.KIMONO -> outfitKimono
        MinaOutfit.DORMIR -> outfitDormir
        MinaOutfit.ESPORTE -> outfitEsporte
        MinaOutfit.INVERNO -> outfitInverno
        MinaOutfit.NOITE -> outfitNoite
    }
}

@Composable
fun rememberMinaSpriteBank(): MinaSpriteBank {
    val headBase = ImageBitmap.imageResource(R.drawable.sprite_part_head_base)
    val headGlasses = ImageBitmap.imageResource(R.drawable.sprite_part_head_glasses)
    val headMaid = ImageBitmap.imageResource(R.drawable.sprite_part_head_maid)
    val bangs = ImageBitmap.imageResource(R.drawable.sprite_part_bangs)
    val hairBack = ImageBitmap.imageResource(R.drawable.sprite_part_hair_back)
    val torsoLingerie = ImageBitmap.imageResource(R.drawable.sprite_part_torso_lingerie)
    val armL = ImageBitmap.imageResource(R.drawable.sprite_part_arm_l)
    val armR = ImageBitmap.imageResource(R.drawable.sprite_part_arm_r)
    val forearmL = ImageBitmap.imageResource(R.drawable.sprite_part_forearm_l)
    val forearmR = ImageBitmap.imageResource(R.drawable.sprite_part_forearm_r)
    val legL = ImageBitmap.imageResource(R.drawable.sprite_part_leg_l)
    val legR = ImageBitmap.imageResource(R.drawable.sprite_part_leg_r)
    val legSocksL = ImageBitmap.imageResource(R.drawable.sprite_part_leg_socks_l)
    val legSocksR = ImageBitmap.imageResource(R.drawable.sprite_part_leg_socks_r)
    val dressSakura = ImageBitmap.imageResource(R.drawable.sprite_part_dress_sakura)
    val sleeveL = ImageBitmap.imageResource(R.drawable.sprite_part_sleeve_l)
    val sleeveR = ImageBitmap.imageResource(R.drawable.sprite_part_sleeve_r)
    val maidBodice = ImageBitmap.imageResource(R.drawable.sprite_part_maid_bodice)
    val maidApron = ImageBitmap.imageResource(R.drawable.sprite_part_maid_apron)
    val maidSkirt = ImageBitmap.imageResource(R.drawable.sprite_part_maid_skirt)
    val glassesProp = ImageBitmap.imageResource(R.drawable.sprite_part_glasses)
    val sakuraClipProp = ImageBitmap.imageResource(R.drawable.sprite_part_sakura_clip)
    val chokerProp = ImageBitmap.imageResource(R.drawable.sprite_part_choker)

    val turnLingerieFront = ImageBitmap.imageResource(R.drawable.sprite_turn_lingerie_front)
    val turnLingerieSide = ImageBitmap.imageResource(R.drawable.sprite_turn_lingerie_side)
    val turnLingerieBack = ImageBitmap.imageResource(R.drawable.sprite_turn_lingerie_back)
    val turnCasualFront = ImageBitmap.imageResource(R.drawable.sprite_turn_casual_front)
    val turnCasualSide = ImageBitmap.imageResource(R.drawable.sprite_turn_casual_side)
    val turnCasualBack = ImageBitmap.imageResource(R.drawable.sprite_turn_casual_back)

    val outfitLingerieFull = ImageBitmap.imageResource(R.drawable.sprite_outfit_lingerie_full)
    val outfitCasual = ImageBitmap.imageResource(R.drawable.sprite_outfit_casual)
    val outfitFormal = ImageBitmap.imageResource(R.drawable.sprite_outfit_formal)
    val outfitEscolar = ImageBitmap.imageResource(R.drawable.sprite_outfit_escolar)
    val outfitMaid = ImageBitmap.imageResource(R.drawable.sprite_outfit_maid)
    val outfitKimono = ImageBitmap.imageResource(R.drawable.sprite_outfit_kimono)
    val outfitDormir = ImageBitmap.imageResource(R.drawable.sprite_outfit_dormir)
    val outfitEsporte = ImageBitmap.imageResource(R.drawable.sprite_outfit_esporte)
    val outfitInverno = ImageBitmap.imageResource(R.drawable.sprite_outfit_inverno)
    val outfitNoite = ImageBitmap.imageResource(R.drawable.sprite_outfit_noite)

    return remember(headBase) {
        MinaSpriteBank(
            headBase = headBase,
            headGlasses = headGlasses,
            headMaid = headMaid,
            bangs = bangs,
            hairBack = hairBack,
            torsoLingerie = torsoLingerie,
            armL = armL,
            armR = armR,
            forearmL = forearmL,
            forearmR = forearmR,
            legL = legL,
            legR = legR,
            legSocksL = legSocksL,
            legSocksR = legSocksR,
            dressSakura = dressSakura,
            sleeveL = sleeveL,
            sleeveR = sleeveR,
            maidBodice = maidBodice,
            maidApron = maidApron,
            maidSkirt = maidSkirt,
            glassesProp = glassesProp,
            sakuraClipProp = sakuraClipProp,
            chokerProp = chokerProp,
            turnLingerieFront = turnLingerieFront,
            turnLingerieSide = turnLingerieSide,
            turnLingerieBack = turnLingerieBack,
            turnCasualFront = turnCasualFront,
            turnCasualSide = turnCasualSide,
            turnCasualBack = turnCasualBack,
            outfitLingerieFull = outfitLingerieFull,
            outfitCasual = outfitCasual,
            outfitFormal = outfitFormal,
            outfitEscolar = outfitEscolar,
            outfitMaid = outfitMaid,
            outfitKimono = outfitKimono,
            outfitDormir = outfitDormir,
            outfitEsporte = outfitEsporte,
            outfitInverno = outfitInverno,
            outfitNoite = outfitNoite
        )
    }
}
