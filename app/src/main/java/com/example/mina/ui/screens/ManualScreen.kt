package com.example.mina.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SettingsVoice
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.mina.data.ManualAnswer
import com.example.mina.data.ManualEntry
import com.example.mina.data.MinaManualKnowledge
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.UserProfile
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualScreen(
    profile: UserProfile,
    wakeWordEnabled: Boolean,
    onToggleWakeWord: (Boolean) -> Unit,
    onRunCommand: (String) -> Unit,
    onAskInChat: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isLight = profile.themeMode == "Claro"
    val bgBrush = if (isLight) {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surfaceVariant))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF17082C), Color(0xFF230E40), Color(0xFF120720)))
    }

    var questionInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }
    var manualAnswer by remember { mutableStateOf<ManualAnswer?>(null) }
    var expandedId by remember { mutableStateOf<String?>("wake_word") }
    var isListening by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val speechEngine = remember(context) {
        MinaSpeechEngine(
            context = context,
            pitch = profile.voicePitch,
            speechRate = profile.voiceSpeed,
            selectedVoiceName = profile.voiceName
        )
    }
    DisposableEffect(speechEngine) {
        onDispose { speechEngine.destroy() }
    }

    fun submitQuestion(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        voiceError = null
        val answer = MinaManualKnowledge.answerQuestion(trimmed)
        manualAnswer = answer
        answer.entry?.let {
            selectedCategory = "Todos"
            expandedId = it.id
        }
    }

    fun startVoiceQuestion() {
        voiceError = null
        speechEngine.startListening(
            onResult = { spoken ->
                questionInput = spoken
                submitQuestion(spoken)
            },
            onPartial = { partial ->
                questionInput = partial
            },
            onError = { code ->
                voiceError = MinaSpeechEngine.describeSttError(code)
            },
            onListeningStateChange = { listening ->
                isListening = listening
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceQuestion()
        else voiceError = "Permissão de microfone necessária para perguntar por voz."
    }

    val filteredEntries = remember(selectedCategory, questionInput) {
        if (questionInput.isBlank()) {
            MinaManualKnowledge.filterEntries(selectedCategory, "")
        } else {
            val matched = MinaManualKnowledge.filterEntries(selectedCategory, questionInput)
            matched.ifEmpty { MinaManualKnowledge.filterEntries(selectedCategory, "") }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topInset + 6.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .testTag("manual_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "Manual da Mina",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Quick "Ei Mina" status card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (wakeWordEnabled) {
                        MinaVioletPrimary.copy(alpha = 0.28f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (wakeWordEnabled) MinaOnlineGreen.copy(alpha = 0.6f) else MinaSakuraPink.copy(alpha = 0.3f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (wakeWordEnabled) MinaOnlineGreen.copy(alpha = 0.2f)
                                else MinaSakuraPink.copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (wakeWordEnabled) MinaOnlineGreen else MinaSakuraPink,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (wakeWordEnabled) "\"Ei Mina\" está ativo" else "\"Ei Mina\" desativado",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Diga \"Ei Mina\" seguido de um comando com o app aberto",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onToggleWakeWord(!wakeWordEnabled) },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (wakeWordEnabled) MaterialTheme.colorScheme.surfaceVariant else MinaVioletPrimary,
                            contentColor = if (wakeWordEnabled) MaterialTheme.colorScheme.onSurface else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("manual_toggle_wake_word_button")
                    ) {
                        Text(if (wakeWordEnabled) "Pausar" else "Ativar")
                    }
                }
            }
        }

        // Ask the Manual hero card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MinaSakuraPink.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pergunte qualquer dúvida",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Digite ou fale sua pergunta para receber uma resposta instantânea do guia offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            placeholder = { Text("Ex: como ativo o Ei Mina?") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MinaSakuraPink,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_question_input")
                        )
                        IconButton(
                            onClick = {
                                if (isListening) {
                                    speechEngine.stopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startVoiceQuestion()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isListening) MinaSakuraPink else MinaVioletPrimary.copy(alpha = 0.28f))
                                .testTag("manual_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isListening) "Parar escuta" else "Perguntar por voz",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { submitQuestion(questionInput) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MinaVioletDeep)
                                .testTag("manual_ask_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Buscar resposta",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (isListening) {
                        Text(
                            text = "Ouvindo sua dúvida...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MinaSakuraPink
                        )
                    }
                    voiceError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Quick doubt chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MinaManualKnowledge.quickQuestions) { q ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MinaVioletPrimary.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .border(1.dp, MinaSakuraPink.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        questionInput = q
                                        submitQuestion(q)
                                    }
                            ) {
                                Text(
                                    text = q,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Instant Answer card
                    AnimatedVisibility(visible = manualAnswer != null) {
                        val ans = manualAnswer
                        if (ans != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .border(1.dp, MinaSakuraPink.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                    .testTag("manual_answer_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MinaSakuraPink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Resposta do Manual",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MinaSakuraPink
                                        )
                                    }
                                    Text(
                                        text = ans.answerText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val q = questionInput.trim().ifBlank { "Me ajuda com uma dúvida sobre o app" }
                                            onAskInChat(q)
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("manual_ask_in_chat_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChatBubbleOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Perguntar à Mina no Chat")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MinaManualKnowledge.categories) { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MinaVioletPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Guide entries
        items(filteredEntries, key = { it.id }) { entry ->
            ManualEntryCard(
                entry = entry,
                expanded = expandedId == entry.id,
                onToggleExpand = {
                    expandedId = if (expandedId == entry.id) null else entry.id
                },
                onTryCommand = onRunCommand
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualEntryCard(
    entry: ManualEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onTryCommand: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (expanded) MinaSakuraPink.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                RoundedCornerShape(18.dp)
            )
            .testTag("manual_entry_${entry.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SettingsVoice,
                    contentDescription = null,
                    tint = MinaSakuraPink,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MinaSakuraPink
                    )
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entry.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 4 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entry.steps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (entry.exampleCommands.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Toque para testar:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MinaSakuraPink,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            entry.exampleCommands.forEach { cmd ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MinaVioletPrimary.copy(alpha = 0.24f),
                                    modifier = Modifier
                                        .border(1.dp, MinaSakuraPink.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                        .clickable { onTryCommand(cmd) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = MinaSakuraPink,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = cmd,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
