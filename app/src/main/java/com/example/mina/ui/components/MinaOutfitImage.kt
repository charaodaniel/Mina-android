package com.example.mina.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog

@Composable
fun MinaOutfitImage(
    outfitId: String,
    customOutfitPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val customBitmap = remember(outfitId, customOutfitPath) {
        if (outfitId == "custom_photo" && !customOutfitPath.isNullOrBlank()) {
            ImageStorageHelper.loadBitmapFromPath(customOutfitPath)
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
        val outfit = MinaCatalog.outfitFor(outfitId)
        Image(
            painter = painterResource(id = outfit.drawableRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}
