package com.example.mina.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

object ImageStorageHelper {

    private const val MAX_IMAGE_DIMENSION = 1024
    private const val MAX_SOURCE_BYTES = 20L * 1024L * 1024L // 20 MB safety guard

    suspend fun savePickedImage(
        context: Context,
        uri: Uri,
        subfolder: String = "chat_images"
    ): Result<Pair<String, Bitmap>> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val tempFile = File(appContext.cacheDir, "pick_${UUID.randomUUID()}.tmp")
        try {
            copyUriToTempFile(appContext, uri, tempFile)
            val decoded = decodeBitmapRobust(tempFile)
                ?: return@withContext Result.failure(
                    IllegalStateException("Não foi possível ler esta imagem. Tente escolher outro formato (JPG, PNG ou WebP).")
                )

            val safeSoftware = ensureSoftwareArgbBitmap(decoded)
            if (safeSoftware !== decoded && !decoded.isRecycled) {
                decoded.recycle()
            }

            val scaled = scaleDownIfNeeded(safeSoftware, MAX_IMAGE_DIMENSION)
            if (scaled !== safeSoftware && !safeSoftware.isRecycled) {
                safeSoftware.recycle()
            }

            val dir = File(appContext.filesDir, subfolder).apply { mkdirs() }
            val outFile = File(dir, "img_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                val ok = scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                if (!ok) {
                    return@withContext Result.failure(IllegalStateException("Falha ao salvar a imagem selecionada."))
                }
            }
            Result.success(outFile.absolutePath to scaled)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Imagem muito grande para a memória disponível.", e))
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Sem permissão para ler esta imagem. Tente selecionar novamente.", e))
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Não foi possível carregar a imagem.",
                    e
                )
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri, dest: File) {
        val resolver = context.contentResolver
        val input = resolver.openInputStream(uri)
            ?: throw IllegalStateException("Não foi possível abrir o arquivo da galeria.")
        input.use { stream ->
            FileOutputStream(dest).use { out ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_SOURCE_BYTES) {
                        throw IllegalArgumentException("Imagem muito grande (limite de 20 MB).")
                    }
                    out.write(buffer, 0, read)
                }
                if (total == 0L) {
                    throw IllegalStateException("O arquivo selecionado está vazio.")
                }
            }
        }
    }

    private fun decodeBitmapRobust(file: File): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(file)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // Force software ARGB_8888 so JPEG compression and Firebase AI serialization never crash
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > MAX_IMAGE_DIMENSION) {
                        val scale = MAX_IMAGE_DIMENSION.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } catch (_: Exception) {
                // Fall through to BitmapFactory fallback
            }
        }
        return decodeWithBitmapFactory(file, MAX_IMAGE_DIMENSION)
    }

    private fun decodeWithBitmapFactory(file: File, maxDim: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        val longest = max(rawW, rawH)
        while (longest / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
        return applyExifRotationIfNeeded(file, raw)
    }

    private fun applyExifRotationIfNeeded(file: File, bitmap: Bitmap): Bitmap {
        val degrees = try {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
        if (degrees == 0f) return bitmap
        return try {
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        } catch (_: Exception) {
            bitmap
        }
    }

    fun ensureSoftwareArgbBitmap(bitmap: Bitmap): Bitmap {
        val needsCopy = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) ||
            bitmap.config != Bitmap.Config.ARGB_8888
        return if (needsCopy) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        } else {
            bitmap
        }
    }

    fun loadBitmapFromPath(path: String?, maxDim: Int = MAX_IMAGE_DIMENSION): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            decodeWithBitmapFactory(file, maxDim)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / longest.toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
