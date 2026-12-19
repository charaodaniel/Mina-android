package com.example.mina.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.TtsVoiceOption
import com.example.mina.data.UserProfile
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceEditorDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (
        voiceEnabled: Boolean,
        pitch: Float,
        speed: Float,
        preset: String,
        voiceName: String
    ) -> Unit
) {
    val context = LocalContext.current
    var tempVoiceEnabled by remember(profile.voiceEnabled) { mutableStateOf(profile.voiceEnabled) }
    var tempPitch by remember(profile.voicePitch) { mutableStateOf(profile.voicePitch) }
    var tempSpeed by remember(profile.voiceSpeed) { mutableStateOf(profile.voiceSpeed) }
    var tempPreset by remember(profile.voicePreset) { mutableStateOf(profile.voicePreset) }
    var tempVoiceName by remember(profile.voiceName) { mutableStateOf(profile.voiceName) }
    var testPhrase by remember {
        mutableStateOf("Oi meu amor! Esta é a minha voz personalizada para conversar com você ♡ O que achou?")
    }
    var availableVoices by remember { mutableStateOf<List<TtsVoiceOption>>(emptyList()) }

    val testEngineHolder = remember { arrayOf<MinaSpeechEngine?>(null) }
    val testSpeechEngine = remember(context) {
        MinaSpeechEngine(
            context = context,
            pitch = tempPitch,
            speechRate = tempSpeed,
            selectedVoiceName = tempVoiceName,
            onTtsReady = {
                availableVoices = testEngineHolder[0]?.getAvailableVoices().orEmpty()
            }
        ).also { testEngineHolder[0] = it }
    }

    DisposableEffect(testSpeechEngine) {
        onDispose { testSpeechEngine.destroy() }
    }

    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)

    AlertDialog(
        onDismissRequest = {
            testSpeechEngine.stopSpeaking()
            onDismiss()
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Editar Voz e Tonalidade", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ativar Fala da Mina",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Respostas faladas em voz alta",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = tempVoiceEnabled,
                        onCheckedChange = { tempVoiceEnabled = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = MinaVioletPrimary),
                        modifier = Modifier.testTag("settings_voice_switch")
                    )
                }

                HorizontalDivider(color = dividerColor)

                Text(
                    text = "Estilos de Voz",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                val presets = listOf(
                    Triple("Jovem & Doce", "🌸", "Tom jovem, carinhoso e doce"),
                    Triple("Suave & Romântica", "💕", "Tom aveludado, meigo e calmo"),
                    Triple("Alegre & Atrevida", "😏", "Tom brincalhão e ágil"),
                    Triple("Natural", "✨", "Tom equilibrado e natural")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (preset, emoji, desc) ->
                        val isSelected = tempPreset == preset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MinaVioletPrimary.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("voice_preset_${preset.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")}")
                                .clickable {
                                    tempPreset = preset
                                    val cfg = MinaSpeechEngine.presetConfig(preset)
                                    tempPitch = cfg.pitch
                                    tempSpeed = cfg.speed
                                    testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = emoji, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = preset, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text(text = desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isSelected) {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = "Selecionado", tint = MinaSakuraPink)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = dividerColor)

                // Voice selector from installed PT/PT-BR TTS voices
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Voz do Aparelho",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = tempVoiceName.isBlank(),
                        onClick = {
                            tempVoiceName = ""
                            testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, "")
                        },
                        label = { Text("Automática (Feminina)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MinaVioletPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("voice_option_auto")
                    )
                    availableVoices.take(8).forEach { voice ->
                        val label = buildString {
                            if (voice.isFemaleHint) append("♀ ")
                            append(voice.displayLabel)
                            if (voice.requiresNetwork) append(" (Online)")
                        }
                        FilterChip(
                            selected = tempVoiceName == voice.id,
                            onClick = {
                                tempVoiceName = voice.id
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, voice.id)
                            },
                            label = { Text(label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MinaVioletPrimary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("voice_option_${voice.id.take(18)}")
                        )
                    }
                }
                if (availableVoices.isEmpty()) {
                    Text(
                        text = "Usando a melhor voz em português instalada no dispositivo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = dividerColor)

                // Tonalidade (Pitch) with +/- fine buttons
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tonalidade (Pitch)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", tempPitch),
                            style = MaterialTheme.typography.bodySmall,
                            color = MinaSakuraPink,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("voice_pitch_value_text")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                tempPitch = (tempPitch - 0.05f).coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH)
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                            },
                            modifier = Modifier.testTag("voice_pitch_minus")
                        ) {
                            Icon(imageVector = Icons.Default.Remove, contentDescription = "Diminuir tonalidade")
                        }
                        Slider(
                            value = tempPitch,
                            onValueChange = {
                                tempPitch = it
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                            },
                            valueRange = MinaSpeechEngine.MIN_PITCH..MinaSpeechEngine.MAX_PITCH,
                            colors = SliderDefaults.colors(
                                thumbColor = MinaSakuraPink,
                                activeTrackColor = MinaVioletPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_pitch_slider")
                        )
                        IconButton(
                            onClick = {
                                tempPitch = (tempPitch + 0.05f).coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH)
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                            },
                            modifier = Modifier.testTag("voice_pitch_plus")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Aumentar tonalidade")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Mais grave (0.5x)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Mais aguda (2.0x)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Velocidade
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Velocidade da Fala",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", tempSpeed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MinaSakuraPink,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                tempSpeed = (tempSpeed - 0.05f).coerceIn(MinaSpeechEngine.MIN_SPEED, MinaSpeechEngine.MAX_SPEED)
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                            },
                            modifier = Modifier.testTag("voice_speed_minus")
                        ) {
                            Icon(imageVector = Icons.Default.Remove, contentDescription = "Diminuir velocidade")
                        }
                        Slider(
                            value = tempSpeed,
                            onValueChange = {
                                tempSpeed = it
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                            },
                            valueRange = MinaSpeechEngine.MIN_SPEED..MinaSpeechEngine.MAX_SPEED,
                            colors = SliderDefaults.colors(
                                thumbColor = MinaSakuraPink,
                                activeTrackColor = MinaVioletPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_speed_slider")
                        )
                        IconButton(
                            onClick = {
                                tempSpeed = (tempSpeed + 0.05f).coerceIn(MinaSpeechEngine.MIN_SPEED, MinaSpeechEngine.MAX_SPEED)
                                tempPreset = "Personalizada"
                                testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                            },
                            modifier = Modifier.testTag("voice_speed_plus")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Aumentar velocidade")
                        }
                    }
                }

                OutlinedTextField(
                    value = testPhrase,
                    onValueChange = { testPhrase = it.take(180) },
                    label = { Text("Frase para testar a voz") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_voice_test_phrase_input")
                )

                Button(
                    onClick = {
                        testSpeechEngine.updateVoiceConfig(tempPitch, tempSpeed, tempVoiceName)
                        testSpeechEngine.testVoice(
                            testPhrase.trim().ifBlank { "Oi! Esta é a minha nova voz ♡" }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MinaVioletDeep),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_voice_test_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ouvir Teste da Voz", color = Color.White)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    testSpeechEngine.stopSpeaking()
                    onSave(tempVoiceEnabled, tempPitch, tempSpeed, tempPreset, tempVoiceName)
                },
                modifier = Modifier.testTag("settings_voice_save_button")
            ) {
                Text("Salvar Voz")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    testSpeechEngine.stopSpeaking()
                    onDismiss()
                }
            ) {
                Text("Cancelar")
            }
        }
    )
}
