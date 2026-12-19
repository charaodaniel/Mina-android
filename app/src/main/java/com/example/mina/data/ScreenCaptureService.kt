package com.example.mina.data

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.mina.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * One-shot foreground service compliant with Android 14+ MediaProjection requirements.
 * Captures a single screenshot frame for Mina to inspect, delivers it via [ScreenCaptureResultBus],
 * tears down the virtual display and projection immediately, and stops itself.
 */
class ScreenCaptureService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var captured = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_CAPTURE_ONCE) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            ScreenCaptureResultBus.deliver(
                Result.failure(IllegalStateException("Permissão de captura de tela cancelada."))
            )
            stopSelf()
            return START_NOT_STICKY
        }

        startOneShotCapture(resultCode, resultData)
        return START_NOT_STICKY
    }

    private fun startOneShotCapture(resultCode: Int, resultData: Intent) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        val projection = try {
            manager?.getMediaProjection(resultCode, resultData)
        } catch (e: Exception) {
            ScreenCaptureResultBus.deliver(Result.failure(e))
            cleanupAndStop()
            return
        }
        if (projection == null) {
            ScreenCaptureResultBus.deliver(
                Result.failure(IllegalStateException("Não foi possível iniciar a captura de tela."))
            )
            cleanupAndStop()
            return
        }

        mediaProjection = projection
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)

        val scale = if (maxOf(metrics.widthPixels, metrics.heightPixels) > 1080) {
            1080f / maxOf(metrics.widthPixels, metrics.heightPixels).toFloat()
        } else 1f
        val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(1)
        val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(1)
        val density = metrics.densityDpi

        val thread = HandlerThread("MinaScreenCapture").apply { start() }
        val handler = Handler(thread.looper)
        captureThread = thread
        captureHandler = handler

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (!captured) {
                    ScreenCaptureResultBus.deliver(
                        Result.failure(IllegalStateException("A captura de tela foi encerrada."))
                    )
                }
                cleanupAndStop()
            }
        }, handler)

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        imageReader = reader

        val startTime = System.currentTimeMillis()
        reader.setOnImageAvailableListener({ ir ->
            if (captured) return@setOnImageAvailableListener
            // Small settle delay so the system consent dialog finishes dismissing
            if (System.currentTimeMillis() - startTime < 350L) {
                ir.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }

            val image = try {
                ir.acquireLatestImage()
            } catch (_: Exception) {
                null
            } ?: return@setOnImageAvailableListener

            captured = true
            try {
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * width
                val paddedBitmap = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888
                )
                paddedBitmap.copyPixelsFromBuffer(buffer)
                val cropped = Bitmap.createBitmap(paddedBitmap, 0, 0, width, height)
                if (cropped !== paddedBitmap) paddedBitmap.recycle()

                serviceScope.launch {
                    val saved = MinaScreenCaptureHelper.saveBitmap(applicationContext, cropped)
                    ScreenCaptureResultBus.deliver(saved)
                    cleanupAndStop()
                }
            } catch (e: Exception) {
                ScreenCaptureResultBus.deliver(Result.failure(e))
                cleanupAndStop()
            } finally {
                image.close()
            }
        }, handler)

        virtualDisplay = projection.createVirtualDisplay(
            "MinaScreenVision",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )

        // Safety timeout in case no frame arrives
        handler.postDelayed({
            if (!captured) {
                captured = true
                ScreenCaptureResultBus.deliver(
                    Result.failure(IllegalStateException("Tempo esgotado ao capturar a tela."))
                )
                cleanupAndStop()
            }
        }, 6_000L)
    }

    private fun cleanupAndStop() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) { }
        virtualDisplay = null

        try {
            imageReader?.close()
        } catch (_: Exception) { }
        imageReader = null

        try {
            mediaProjection?.stop()
        } catch (_: Exception) { }
        mediaProjection = null

        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Visão de Tela da Mina",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ativo brevemente quando a Mina captura a tela a seu pedido"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Mina está olhando sua tela")
            .setContentText("Capturando uma imagem única para comentar com você ♡")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

    companion object {
        const val ACTION_CAPTURE_ONCE = "com.example.mina.action.CAPTURE_ONCE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val CHANNEL_ID = "mina_screen_capture"
        private const val NOTIFICATION_ID = 4107
    }
}
