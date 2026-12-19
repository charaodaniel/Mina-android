package com.example.mina.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.max

data class ScreenCaptureResult(
    val path: String,
    val bitmap: Bitmap
)

object ScreenCaptureResultBus {
    @Volatile
    private var pendingCallback: ((Result<ScreenCaptureResult>) -> Unit)? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun register(callback: (Result<ScreenCaptureResult>) -> Unit) {
        pendingCallback = callback
    }

    fun clear() {
        pendingCallback = null
    }

    fun deliver(result: Result<ScreenCaptureResult>) {
        val cb = pendingCallback ?: return
        pendingCallback = null
        mainHandler.post { cb(result) }
    }
}

object MinaScreenCaptureHelper {
    private const val MAX_CAPTURE_DIM = 1024

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun createMediaProjectionIntent(context: Context): Intent? {
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            ?: return null
        return manager.createScreenCaptureIntent()
    }

    suspend fun captureCurrentAppScreen(context: Context): Result<ScreenCaptureResult> {
        val activity = findActivity(context)
            ?: return Result.failure(IllegalStateException("Não foi possível acessar a tela atual."))
        val window = activity.window
            ?: return Result.failure(IllegalStateException("Janela indisponível para captura."))
        val decorView = window.decorView
        val width = decorView.width
        val height = decorView.height
        if (width <= 0 || height <= 0) {
            return Result.failure(IllegalStateException("A tela ainda está sendo desenhada. Tente novamente."))
        }

        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            suspendCancellableCoroutine<Bitmap?> { cont ->
                val target = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    PixelCopy.request(
                        window,
                        target,
                        { copyResult ->
                            if (cont.isActive) {
                                if (copyResult == PixelCopy.SUCCESS) {
                                    cont.resume(target)
                                } else {
                                    target.recycle()
                                    cont.resume(null)
                                }
                            } else {
                                target.recycle()
                            }
                        },
                        Handler(Looper.getMainLooper())
                    )
                } catch (_: Exception) {
                    target.recycle()
                    if (cont.isActive) cont.resume(null)
                }
            } ?: captureViewFallback(decorView, width, height)
        } else {
            captureViewFallback(decorView, width, height)
        } ?: return Result.failure(IllegalStateException("Falha ao capturar a imagem da tela."))

        return saveBitmap(context, rawBitmap)
    }

    private fun captureViewFallback(view: android.view.View, width: Int, height: Int): Bitmap? = try {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        view.draw(canvas)
        bmp
    } catch (_: Exception) {
        null
    }

    suspend fun saveBitmap(
        context: Context,
        bitmap: Bitmap,
        subfolder: String = "chat_screen_caps"
    ): Result<ScreenCaptureResult> = withContext(Dispatchers.IO) {
        try {
            val scaled = scaleDownIfNeeded(bitmap, MAX_CAPTURE_DIM)
            if (scaled !== bitmap && !bitmap.isRecycled) {
                bitmap.recycle()
            }
            val dir = File(context.applicationContext.filesDir, subfolder).apply { mkdirs() }
            val outFile = File(dir, "screen_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            Result.success(ScreenCaptureResult(path = outFile.absolutePath, bitmap = scaled))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int = MAX_CAPTURE_DIM): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / longest.toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    fun startExternalCaptureService(
        context: Context,
        resultCode: Int,
        resultData: Intent
    ) {
        val serviceIntent = Intent(context, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_CAPTURE_ONCE
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, resultData)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}
