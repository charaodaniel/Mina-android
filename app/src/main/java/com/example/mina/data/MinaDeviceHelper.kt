package com.example.mina.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

data class MinaLocationInfo(
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val accuracyMeters: Float? = null,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun toDisplaySummary(): String {
        val coords = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        return if (label.isNotBlank()) "$label ($coords)" else coords
    }

    fun toChatMessage(): String {
        val coords = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
        return if (label.isNotBlank()) {
            "📍 Minha localização atual: $label\nCoordenadas: $coords\nhttps://maps.google.com/?q=$coords"
        } else {
            "📍 Minha localização atual: $coords\nhttps://maps.google.com/?q=$coords"
        }
    }
}

object MinaDeviceHelper {
    val LOCATION_PERMISSIONS: Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun createTempCameraCapture(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val file = File(dir, "mina_cam_${UUID.randomUUID()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return uri to file
    }

    @Suppress("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): Result<MinaLocationInfo> {
        val appContext = context.applicationContext
        if (!hasLocationPermission(appContext)) {
            return Result.failure(IllegalStateException("Permissão de localização necessária."))
        }
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return Result.failure(IllegalStateException("Serviço de localização indisponível neste aparelho."))

        val lastBest = getBestLastKnownLocation(manager)
        val fresh = withTimeoutOrNull(7_000L) {
            requestSingleLocationUpdate(manager)
        }
        val chosen = fresh ?: lastBest
            ?: return Result.failure(
                IllegalStateException("Não consegui obter a localização agora. Verifique se o GPS está ativado.")
            )

        val addressLabel = withContext(Dispatchers.IO) {
            reverseGeocodeLabel(appContext, chosen.latitude, chosen.longitude)
        }

        return Result.success(
            MinaLocationInfo(
                latitude = chosen.latitude,
                longitude = chosen.longitude,
                label = addressLabel,
                accuracyMeters = if (chosen.hasAccuracy()) chosen.accuracy else null,
                timestampMs = chosen.time.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
        )
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(manager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        return providers.mapNotNull { provider ->
            runCatching {
                if (manager.isProviderEnabled(provider)) manager.getLastKnownLocation(provider) else null
            }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocationUpdate(manager: LocationManager): Location? =
        suspendCancellableCoroutine { cont ->
            val preferredProvider = when {
                runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.GPS_PROVIDER
                runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.NETWORK_PROVIDER
                else -> {
                    cont.resume(null)
                    return@suspendCancellableCoroutine
                }
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            runCatching {
                manager.requestLocationUpdates(
                    preferredProvider,
                    0L,
                    0f,
                    listener,
                    Looper.getMainLooper()
                )
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }

            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
        }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeLabel(context: Context, lat: Double, lon: Double): String {
        if (!Geocoder.isPresent()) return ""
        return runCatching {
            val geocoder = Geocoder(context, Locale("pt", "BR"))
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull() ?: return@runCatching ""
            listOfNotNull(
                addr.subLocality?.takeIf { it.isNotBlank() },
                addr.locality?.takeIf { it.isNotBlank() } ?: addr.subAdminArea?.takeIf { it.isNotBlank() },
                addr.adminArea?.takeIf { it.isNotBlank() }
            ).distinct().joinToString(", ")
        }.getOrDefault("")
    }

    fun formatLocationLabel(subLocality: String?, locality: String?, adminArea: String?): String =
        listOfNotNull(
            subLocality?.trim()?.takeIf { it.isNotEmpty() },
            locality?.trim()?.takeIf { it.isNotEmpty() },
            adminArea?.trim()?.takeIf { it.isNotEmpty() }
        ).distinct().joinToString(", ")
}
