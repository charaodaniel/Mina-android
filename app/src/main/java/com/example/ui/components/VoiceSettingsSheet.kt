package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MinaHairGold
import com.example.ui.theme.MintOnline
import com.example.ui.theme.NightCard
import com.example.ui.theme.NightCardElevated
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.SakuraPinkBright
import com.example.viewmodel.MinaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsSheet(
    viewModel: MinaViewModel,
    onDismiss: () -> Unit
) {
    val autoSpeak by viewModel.autoSpeakEnabled.collectAsState()
    val useNeuralVoice by viewModel.useNeuralVoice.collectAsState()
    val selectedNeuralVoice by viewModel.selectedNeuralVoice.collectAsState()
    val isGeneratingVoice by viewModel.isGeneratingVoice.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val voiceError by viewModel.voiceError.collectAsState()
    val pitch by viewModel.voicePitch.collectAsState()
    val rate by viewModel.voiceRate.collectAsState()
    val selectedVoiceId by viewModel.selectedVoiceId.collectAsState()
    val activeVoiceName by viewModel.activeVoiceName.collectAsState()
    val availableVoices by viewModel.availableVoices.collectAsState()
    val cachedCount by viewModel.cachedVoiceClipsCount.collectAsState()
    val cachedBytes by viewModel.cachedVoiceBytesTotal.collectAsState()
    val characterState by viewModel.characterState.collectAsState()

    val cachedMbLabel = remember(cachedBytes) {
        val kb = cachedBytes / 1024.0
        if (kb >= 1024.0) "%.1f MB".format(kb / 1024.0) else "%.0f KB".format(kb)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NightCard,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mina_hero),
                        contentDescription = "Mina",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, SakuraPink, CircleShape)
                    )
                    Column {
                        Text(
                            text = "Voz da Mina",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (useNeuralVoice) {
                                "Voz Neural Natural ($selectedNeuralVoice) • ${characterState.expression.labelPt}"
                            } else {
                                "Modo Offline do Aparelho • ${characterState.expression.labelPt}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SakuraPinkBright
                        )
                    }
                }
                TextButton(
                    onClick = {
                        viewModel.setNeuralVoiceSettings(useNeural = true, neuralPreset = "Leda")
                        viewModel.setVoiceSettings(null, 1.15f, 0.94f)
                    },
                    modifier = Modifier.testTag("reset_voice_btn")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Padrão")
                }
            }

            if (voiceError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberNotice.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmberNotice.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = voiceError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.clearVoiceError() }) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar aviso", tint = Color.White)
                        }
                    }
                }
            }

            // Neural Voice Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NightCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SakuraPink.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Voz Neural Expressiva (IA)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "Voz humana feminina natural (sem som de Google Narrador), com emoção real em português",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useNeuralVoice,
                        onCheckedChange = { viewModel.setNeuralVoiceSettings(it, selectedNeuralVoice) },
                        modifier = Modifier.testTag("use_neural_voice_switch")
                    )
                }
            }

            // Local Disk Cache Status (to avoid repeat API requests)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NightVoid,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, tint = MinaHairGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Cache Local de Voz: $cachedCount áudios ($cachedMbLabel)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MinaHairGold
                            )
                        }
                        Text(
                            text = "As falas já geradas ficam salvas no aparelho e tocam sem gastar API ao repetir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (cachedCount > 0) {
                        IconButton(
                            onClick = { viewModel.clearVoiceCache() },
                            modifier = Modifier.testTag("clear_voice_cache_btn")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Limpar cache de voz", tint = SakuraPink)
                        }
                    }
                }
            }

            // Auto-speak switch
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NightCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Falar respostas automaticamente",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Desligue para gerar voz só quando tocar em Ouvir (economiza requisições)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSpeak,
                        onCheckedChange = { viewModel.setAutoSpeak(it) },
                        modifier = Modifier.testTag("sheet_auto_speak_switch")
                    )
                }
            }

            // Test / Stop button
            Button(
                onClick = {
                    if (isSpeaking || isGeneratingVoice) viewModel.stopSpeaking() else viewModel.testMinaVoice()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("test_voice_btn")
            ) {
                if (isGeneratingVoice) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = NightVoid,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gerando voz natural...")
                } else {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.GraphicEq,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSpeaking) "Parar Fala da Mina" else "Ouvir Voz da Mina")
                }
            }

            if (useNeuralVoice) {
                Text(
                    text = "Escolha o timbre feminino da Mina:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SakuraPink
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(viewModel.neuralVoicePresets, key = { it.id }) { preset ->
                        val isSelected = selectedNeuralVoice == preset.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) NightCardElevated else NightVoid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isSelected) SakuraPink else GlassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setNeuralVoiceSettings(useNeural = true, neuralPreset = preset.id)
                                    viewModel.testMinaVoice()
                                }
                                .testTag("neural_voice_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) SakuraPinkBright else Color.White
                                    )
                                    Text(
                                        text = preset.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selecionada",
                                        tint = MintOnline
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Offline device TTS fallback settings
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tom (Offline): ${"%.2f".format(pitch)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Slider(
                        value = pitch,
                        onValueChange = { viewModel.setVoiceSettings(selectedVoiceId, it, rate) },
                        valueRange = 0.85f..1.40f,
                        modifier = Modifier.testTag("voice_pitch_slider")
                    )

                    Text(
                        text = "Velocidade (Offline): ${"%.2f".format(rate)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Slider(
                        value = rate,
                        onValueChange = { viewModel.setVoiceSettings(selectedVoiceId, pitch, it) },
                        valueRange = 0.75f..1.25f,
                        modifier = Modifier.testTag("voice_rate_slider")
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(availableVoices, key = { it.id }) { voice ->
                        val isSelected = (selectedVoiceId ?: activeVoiceName) == voice.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) NightCardElevated else NightVoid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isSelected) SakuraPink else GlassBorder, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.setVoiceSettings(voice.id, pitch, rate)
                                    viewModel.testMinaVoice()
                                }
                                .testTag("voice_option_${voice.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = voice.localeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selecionada", tint = MintOnline)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
