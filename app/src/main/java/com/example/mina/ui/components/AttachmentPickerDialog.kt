package com.example.mina.ui.components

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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletPrimary

@Composable
fun AttachmentPickerDialog(
    savedDocumentCount: Int = 0,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit = {},
    onPickDocument: () -> Unit,
    onOpenLibrary: () -> Unit = {},
    onShareLocation: () -> Unit = {},
    onOpenScreenVision: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AttachFile,
                    contentDescription = null,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Anexar arquivo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Envie fotos, documentos ou a tela para a Mina analisar:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AttachmentOptionRow(
                    icon = Icons.Default.PhotoLibrary,
                    title = "Imagem da galeria",
                    subtitle = "JPG, PNG, WebP ou HEIC via seletor do Android",
                    testTag = "attach_option_image",
                    onClick = {
                        onDismiss()
                        onPickImage()
                    }
                )
                AttachmentOptionRow(
                    icon = Icons.Default.CameraAlt,
                    title = "Tirar foto (Câmera)",
                    subtitle = "Abrir a câmera e enviar a foto para a Mina",
                    testTag = "attach_option_camera",
                    onClick = {
                        onDismiss()
                        onTakePhoto()
                    }
                )
                AttachmentOptionRow(
                    icon = Icons.Default.Description,
                    title = "Arquivos do dispositivo",
                    subtitle = "PDF, Word, CSV, TXT e outros arquivos (até 5)",
                    testTag = "attach_option_document",
                    onClick = {
                        onDismiss()
                        onPickDocument()
                    }
                )
                AttachmentOptionRow(
                    icon = Icons.Default.FolderOpen,
                    title = "Biblioteca de documentos",
                    subtitle = if (savedDocumentCount > 0) "$savedDocumentCount arquivo(s) salvo(s) para reuso"
                        else "Reenviar arquivos já analisados",
                    testTag = "attach_option_library",
                    onClick = {
                        onDismiss()
                        onOpenLibrary()
                    }
                )
                AttachmentOptionRow(
                    icon = Icons.Default.LocationOn,
                    title = "Compartilhar localização",
                    subtitle = "Enviar sua localização atual para a Mina",
                    testTag = "attach_option_location",
                    onClick = {
                        onDismiss()
                        onShareLocation()
                    }
                )
                AttachmentOptionRow(
                    icon = Icons.Default.Visibility,
                    title = "Mostrar a tela",
                    subtitle = "Capturar o app agora, tela do celular ou print",
                    testTag = "attach_option_screen",
                    onClick = {
                        onDismiss()
                        onOpenScreenVision()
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
private fun AttachmentOptionRow(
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
