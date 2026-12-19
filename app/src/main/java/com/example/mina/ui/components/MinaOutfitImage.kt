package com.example.mina.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.mina.data.CustomOutfitRecord
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog

@Composable
fun MinaOutfitImage(
    outfitId: String,
    customOutfitPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    customOutfits: List<CustomOutfitRecord> = emptyList()
) {
    val resolvedPath = remember(outfitId, customOutfitPath, customOutfits) {
        val byId = customOutfits.firstOrNull { it.id == outfitId }?.imagePath
        when {
            !byId.isNullOrBlank() -> byId
            outfitId == "custom_photo" && !customOutfitPath.isNullOrBlank() -> customOutfitPath
            outfitId.startsWith("custom_") && !customOutfitPath.isNullOrBlank() -> customOutfitPath
            else -> null
        }
    }

    val customBitmap = remember(resolvedPath) {
        if (!resolvedPath.isNullOrBlank()) {
            ImageStorageHelper.loadBitmapFromPath(resolvedPath)
        } else {
            null
        }
    }

    if (customBitmap != null) {
        Image(
            bitmap = customBitmap.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        val outfit = MinaCatalog.outfitFor(outfitId, customOutfits)
        Image(
            painter = painterResource(id = outfit.drawableRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}
