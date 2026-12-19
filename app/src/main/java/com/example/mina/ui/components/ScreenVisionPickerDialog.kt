package com.example.mina.ui.components

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaScreenCaptureHelper
import com.example.mina.data.ScreenCaptureResult
import com.example.mina.data.ScreenCaptureResultBus
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletPrimary
import kotlinx.coroutines.launch

class ScreenVisionActions(
    val captureInApp: () -> Unit,
    val captureSystemScreen: () -> Unit,
    val pickScreenshot: () -> Unit
)

@Composable
fun rememberScreenVisionActions(
    onCaptured: (ScreenCaptureResult) -> Unit,
    onError: (String) -> Unit
): ScreenVisionActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnCaptured by rememberUpdatedState(onCaptured)
    val currentOnError by rememberUpdatedState(onError)

    DisposableEffect(Unit) {
        onDispose {
            ScreenCaptureResultBus.clear()
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val data = activityResult.data
        if (activityResult.resultCode == Activity.RESULT_OK && data != null) {
            ScreenCaptureResultBus.register { captureResult ->
                captureResult
                    .onSuccess { currentOnCaptured(it) }
                    .onFailure { currentOnError(it.localizedMessage ?: "Falha ao capturar a tela do celular.") }
            }
            MinaScreenCaptureHelper.startExternalCaptureService(context, activityResult.resultCode, data)
        } else {
            currentOnError("Captura de tela cancelada.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        val intent = MinaScreenCaptureHelper.createMediaProjectionIntent(context)
        if (intent != null) {
            mediaProjectionLauncher.launch(intent)
        } else {
            currentOnError("Captura de tela não suportada neste aparelho.")
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageStorageHelper.savePickedImage(context, uri, subfolder = "chat_screen_caps")
                    .onSuccess { (path, bitmap) ->
                        currentOnCaptured(ScreenCaptureResult(path = path, bitmap = bitmap))
                    }
                    .onFailure { err ->
                        currentOnError(err.localizedMessage ?: "Não foi possível carregar a captura da tela.")
                    }
            }
        }
    }

    return ScreenVisionActions(
        captureInApp = {
            scope.launch {
                MinaScreenCaptureHelper.captureCurrentAppScreen(context)
                    .onSuccess { currentOnCaptured(it) }
                    .onFailure { err ->
                        currentOnError(err.localizedMessage ?: "Não foi possível capturar esta tela.")
                    }
            }
        },
        captureSystemScreen = {
            val needsNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsNotifPerm) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                val intent = MinaScreenCaptureHelper.createMediaProjectionIntent(context)
                if (intent != null) {
                    mediaProjectionLauncher.launch(intent)
                } else {
                    currentOnError("Captura de tela não suportada neste aparelho.")
                }
            }
        },
        pickScreenshot = {
            galleryPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    )
}

@Composable
fun ScreenVisionPickerDialog(
    onDismiss: () -> Unit,
    onCaptureCurrentApp: () -> Unit,
    onCaptureSystemScreen: () -> Unit,
    onPickScreenshot: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mostrar a tela para a Mina",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Escolha como você quer que a Mina veja a tela agora:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ScreenVisionOptionRow(
                    icon = Icons.Default.Visibility,
                    title = "Capturar esta tela agora",
                    subtitle = "Instantâneo dentro do app (wallpaper, visual ou chat)",
                    testTag = "screen_vision_option_in_app",
                    onClick = {
                        onDismiss()
                        onCaptureCurrentApp()
                    }
                )
                ScreenVisionOptionRow(
                    icon = Icons.Default.Screenshot,
                    title = "Ver tela do celular",
                    subtitle = "Captura única via permissão do Android (outros apps)",
                    testTag = "screen_vision_option_system",
                    onClick = {
                        onDismiss()
                        onCaptureSystemScreen()
                    }
                )
                ScreenVisionOptionRow(
                    icon = Icons.Default.PhotoLibrary,
                    title = "Escolher print da galeria",
                    subtitle = "Sem permissões extras usando o seletor do sistema",
                    testTag = "screen_vision_option_gallery",
                    onClick = {
                        onDismiss()
                        onPickScreenshot()
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Composable
private fun ScreenVisionOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .border(
                1.dp,
                MinaVioletPrimary.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MinaVioletPrimary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
