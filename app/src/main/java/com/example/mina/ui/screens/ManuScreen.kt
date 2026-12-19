package com.example.mina.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.AssistantSheet
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.TtsVoiceOption
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManuScreen(
    activeAssistant: String = "mina",
    onSelectAssistant: (String) -> Unit = {},
    dualModeEnabled: Boolean = false,
    onToggleDualMode: (Boolean) -> Unit = {},
    assistantSheets: Map<String, AssistantSheet> = AssistantDefaults.defaultMap(),
    onSaveSheet: (AssistantSheet) -> Unit = {},
    onResetSheet: (String) -> Unit = {},
    onPickSheetAvatar: (String, Uri) -> Unit = { _, _ -> },
    onClearSheetAvatar: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val minaSheet = assistantSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
    val manuSheet = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()

    var currentActive by remember(activeAssistant) { mutableStateOf(activeAssistant) }
    var isDual by remember(dualModeEnabled) { mutableStateOf(dualModeEnabled) }
    var editingId by remember { mutableStateOf(if (activeAssistant == "manu") "manu" else "mina") }
    val sourceSheet = if (editingId == "manu") manuSheet else minaSheet

    var name by remember(editingId) { mutableStateOf(sourceSheet.name) }
    var roleTitle by remember(editingId) { mutableStateOf(sourceSheet.roleTitle) }
    var age by remember(editingId) { mutableStateOf(sourceSheet.age) }
    var appearance by remember(editingId) { mutableStateOf(sourceSheet.appearance) }
    var personalitySummary by remember(editingId) { mutableStateOf(sourceSheet.personalitySummary) }
    var speechStyle by remember(editingId) { mutableStateOf(sourceSheet.speechStyle) }
    var specialties by remember(editingId) { mutableStateOf(sourceSheet.specialties) }
    var customNotes by remember(editingId) { mutableStateOf(sourceSheet.customNotes) }

    var affection by remember(editingId) { mutableIntStateOf(sourceSheet.affection) }
    var playfulness by remember(editingId) { mutableIntStateOf(sourceSheet.playfulness) }
    var shyness by remember(editingId) { mutableIntStateOf(sourceSheet.shyness) }
    var initiative by remember(editingId) { mutableIntStateOf(sourceSheet.initiative) }
    var conversationStyle by remember(editingId) { mutableStateOf(sourceSheet.conversationStyle) }
    var moreAffectionate by remember(editingId) { mutableStateOf(sourceSheet.moreAffectionate) }
    var tellJokes by remember(editingId) { mutableStateOf(sourceSheet.tellJokes) }

    var voicePitch by remember(editingId) { mutableFloatStateOf(sourceSheet.voicePitch) }
    var voiceSpeed by remember(editingId) { mutableFloatStateOf(sourceSheet.voiceSpeed) }
    var voicePreset by remember(editingId) { mutableStateOf(sourceSheet.voicePreset) }
    var voiceName by remember(editingId) { mutableStateOf(sourceSheet.voiceName) }
    var avatarPath by remember(editingId, sourceSheet.avatarPath) { mutableStateOf(sourceSheet.avatarPath) }

    LaunchedEffect(sourceSheet) {
        name = sourceSheet.name
        roleTitle = sourceSheet.roleTitle
        age = sourceSheet.age
        appearance = sourceSheet.appearance
        personalitySummary = sourceSheet.personalitySummary
        speechStyle = sourceSheet.speechStyle
        specialties = sourceSheet.specialties
        customNotes = sourceSheet.customNotes
        affection = sourceSheet.affection
        playfulness = sourceSheet.playfulness
        shyness = sourceSheet.shyness
        initiative = sourceSheet.initiative
        conversationStyle = sourceSheet.conversationStyle
        moreAffectionate = sourceSheet.moreAffectionate
        tellJokes = sourceSheet.tellJokes
        voicePitch = sourceSheet.voicePitch
        voiceSpeed = sourceSheet.voiceSpeed
        voicePreset = sourceSheet.voicePreset
        voiceName = sourceSheet.voiceName
        avatarPath = sourceSheet.avatarPath
    }

    fun buildEditedSheet(): AssistantSheet = AssistantSheet(
        id = editingId,
        name = name.trim().ifBlank { if (editingId == "manu") "Manu" else "Mina" },
        roleTitle = roleTitle.trim().ifBlank {
            if (editingId == "manu") "Colega de Apartamento & Co-Assistente" else "Companheira Virtual & Ajudante"
        },
        age = age.trim().ifBlank { "22 anos" },
        appearance = appearance.trim(),
        personalitySummary = personalitySummary.trim(),
        speechStyle = speechStyle.trim(),
        specialties = specialties.trim(),
        customNotes = customNotes.trim(),
        affection = affection,
        playfulness = playfulness,
        shyness = shyness,
        initiative = initiative,
        conversationStyle = conversationStyle,
        moreAffectionate = moreAffectionate,
        tellJokes = tellJokes,
        voicePitch = voicePitch,
        voiceSpeed = voiceSpeed,
        voicePreset = voicePreset,
        voiceName = voiceName,
        avatarPath = avatarPath
    )

    var availableVoices by remember { mutableStateOf<List<TtsVoiceOption>>(emptyList()) }
    val engineHolder = remember { arrayOf<MinaSpeechEngine?>(null) }
    val testSpeechEngine = remember(context) {
        MinaSpeechEngine(
            context = context,
            pitch = voicePitch,
            speechRate = voiceSpeed,
            selectedVoiceName = voiceName,
            onTtsReady = {
                availableVoices = engineHolder[0]?.getAvailableVoices().orEmpty()
            }
        ).also { engineHolder[0] = it }
    }

    LaunchedEffect(voicePitch, voiceSpeed, voiceName) {
        testSpeechEngine.updateVoiceConfig(voicePitch, voiceSpeed, voiceName)
    }

    DisposableEffect(testSpeechEngine) {
        onDispose { testSpeechEngine.destroy() }
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickSheetAvatar(editingId, uri)
        }
    }

    val avatarBitmap = remember(avatarPath) {
        ImageStorageHelper.loadBitmapFromPath(avatarPath)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("manu_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                title = {
                    Text(
                        text = "Assistentes & Fichas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("manu_sheets_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Quick Mode Card: Mina | Manu | Modo Duplo (Turnos)
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MinaSakuraPink.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Alternar Assistente & Turnos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "A ${manuSheet.name} tem todas as funções da ${minaSheet.name} (voz, câmera, arquivos, quarto, visão de tela, Termux e servidor web), com personalidade própria.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (currentActive == "mina" && !isDual) MinaVioletPrimary else Color(0x22FFFFFF),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(
                                            1.dp,
                                            if (currentActive == "mina") MinaSakuraPink else Color.White.copy(alpha = 0.16f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .testTag("select_mina_btn")
                                        .clickable {
                                            currentActive = "mina"
                                            isDual = false
                                            onSelectAssistant("mina")
                                            onToggleDualMode(false)
                                        }
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "🌸 ${minaSheet.name}",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (currentActive == "manu" && !isDual) MinaSakuraPink else Color(0x22FFFFFF),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(
                                            1.dp,
                                            if (currentActive == "manu") MinaSakuraPink else Color.White.copy(alpha = 0.16f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .testTag("select_manu_btn")
                                        .clickable {
                                            currentActive = "manu"
                                            isDual = false
                                            onSelectAssistant("manu")
                                            onToggleDualMode(false)
                                        }
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "💜 ${manuSheet.name}",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Modo Duplo (Alternado por Turnos)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "As duas interagem com você em turnos alternados sem falar uma por cima da outra.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = isDual,
                                    onCheckedChange = {
                                        isDual = it
                                        onToggleDualMode(it)
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MinaSakuraPink),
                                    modifier = Modifier.testTag("dual_mode_switch")
                                )
                            }
                        }
                    }
                }

                // Selector Tabs to edit Mina's or Manu's Character Sheet
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Editar Ficha da Personagem",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MinaSakuraPink
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MinaVioletPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SheetSelectorTab(
                                label = "🌸 Ficha da ${minaSheet.name}",
                                selected = editingId == "mina",
                                testTag = "sheet_tab_mina",
                                modifier = Modifier.weight(1f),
                                onClick = { editingId = "mina" }
                            )
                            SheetSelectorTab(
                                label = "💜 Ficha da ${manuSheet.name}",
                                selected = editingId == "manu",
                                testTag = "sheet_tab_manu",
                                modifier = Modifier.weight(1f),
                                onClick = { editingId = "manu" }
                            )
                        }
                    }
                }

                // Avatar & Photo Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap.asImageBitmap(),
                                    contentDescription = "Foto da ficha $name",
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, MinaSakuraPink, CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(MinaVioletPrimary, MinaSakuraPink))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (editingId == "manu") "M♡" else "🌸",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Foto / Avatar de $name",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            avatarPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("sheet_pick_avatar_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddPhotoAlternate,
                                            contentDescription = null,
                                            tint = MinaSakuraPink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Escolher Foto")
                                    }
                                    if (avatarPath != null) {
                                        IconButton(
                                            onClick = {
                                                avatarPath = null
                                                onClearSheetAvatar(editingId)
                                            },
                                            modifier = Modifier.testTag("sheet_clear_avatar_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remover foto da ficha",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Identity & Description Fields Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Identidade & História da Ficha",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MinaSakuraPink
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it.take(36) },
                                label = { Text("Nome da personagem") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_name_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = roleTitle,
                                    onValueChange = { roleTitle = it.take(64) },
                                    label = { Text("Papel / Título") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1.7f)
                                        .testTag("sheet_role_input")
                                )
                                OutlinedTextField(
                                    value = age,
                                    onValueChange = { age = it.take(20) },
                                    label = { Text("Idade (+18)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sheet_age_input")
                                )
                            }
                            OutlinedTextField(
                                value = appearance,
                                onValueChange = { appearance = it.take(320) },
                                label = { Text("Aparência & Visual") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_appearance_input")
                            )
                            OutlinedTextField(
                                value = personalitySummary,
                                onValueChange = { personalitySummary = it.take(360) },
                                label = { Text("Personalidade & Traços") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_personality_input")
                            )
                            OutlinedTextField(
                                value = speechStyle,
                                onValueChange = { speechStyle = it.take(320) },
                                label = { Text("Jeito de Falar & Tom") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_speech_input")
                            )
                            OutlinedTextField(
                                value = specialties,
                                onValueChange = { specialties = it.take(320) },
                                label = { Text("Especialidades & Funções") },
                                minLines = 2,
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_specialties_input")
                            )
                            OutlinedTextField(
                                value = customNotes,
                                onValueChange = { customNotes = it.take(360) },
                                label = { Text("Notas Extras / Segredos da Ficha") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sheet_notes_input")
                            )
                        }
                    }
                }

                // Sliders & Style Card per character
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Parâmetros de Personalidade ($name)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MinaSakuraPink
                            )
                            SheetTraitSlider("Carinho", affection) { affection = it }
                            SheetTraitSlider("Brincadeira", playfulness) { playfulness = it }
                            SheetTraitSlider("Timidez", shyness) { shyness = it }
                            SheetTraitSlider("Iniciativa", initiative) { initiative = it }

                            Text(
                                text = "Estilo de Conversa",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Fofa", "Brincalhona", "Provocante", "Romântica", "Direta").forEach { style ->
                                    FilterChip(
                                        selected = conversationStyle == style,
                                        onClick = { conversationStyle = style },
                                        label = { Text(style) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MinaVioletPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ser mais carinhosa", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = moreAffectionate,
                                    onCheckedChange = { moreAffectionate = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MinaSakuraPink)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Fazer piadas e provocações leves", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = tellJokes,
                                    onCheckedChange = { tellJokes = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = MinaSakuraPink)
                                )
                            }
                        }
                    }
                }

                // Voice Settings Card per character
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MinaSakuraPink
                                )
                                Text(
                                    text = "Voz & Tonalidade ($name)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Jovem & Doce", "Suave & Romântica", "Alegre & Atrevida", "Natural").forEach { preset ->
                                    FilterChip(
                                        selected = voicePreset == preset,
                                        onClick = {
                                            voicePreset = preset
                                            val cfg = MinaSpeechEngine.presetConfig(preset)
                                            voicePitch = cfg.pitch
                                            voiceSpeed = cfg.speed
                                        },
                                        label = { Text(preset) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MinaVioletPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            if (availableVoices.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = voiceName.isBlank(),
                                        onClick = { voiceName = "" },
                                        label = { Text("Voz Automática") }
                                    )
                                    availableVoices.take(6).forEach { voice ->
                                        FilterChip(
                                            selected = voiceName == voice.id,
                                            onClick = {
                                                voiceName = voice.id
                                                voicePreset = "Personalizada"
                                            },
                                            label = { Text(voice.displayLabel, maxLines = 1) }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Tonalidade (Pitch)", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = String.format(Locale.US, "%.2fx", voicePitch),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MinaSakuraPink,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    voicePitch = (voicePitch - 0.05f).coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH)
                                    voicePreset = "Personalizada"
                                }) {
                                    Icon(Icons.Default.Remove, contentDescription = "Diminuir pitch")
                                }
                                Slider(
                                    value = voicePitch,
                                    onValueChange = {
                                        voicePitch = it
                                        voicePreset = "Personalizada"
                                    },
                                    valueRange = MinaSpeechEngine.MIN_PITCH..MinaSpeechEngine.MAX_PITCH,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MinaSakuraPink,
                                        activeTrackColor = MinaVioletPrimary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    voicePitch = (voicePitch + 0.05f).coerceIn(MinaSpeechEngine.MIN_PITCH, MinaSpeechEngine.MAX_PITCH)
                                    voicePreset = "Personalizada"
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = "Aumentar pitch")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Velocidade", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = String.format(Locale.US, "%.2fx", voiceSpeed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MinaSakuraPink,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = voiceSpeed,
                                onValueChange = {
                                    voiceSpeed = it
                                    voicePreset = "Personalizada"
                                },
                                valueRange = MinaSpeechEngine.MIN_SPEED..MinaSpeechEngine.MAX_SPEED,
                                colors = SliderDefaults.colors(
                                    thumbColor = MinaSakuraPink,
                                    activeTrackColor = MinaVioletPrimary
                                )
                            )

                            OutlinedButton(
                                onClick = {
                                    testSpeechEngine.updateVoiceConfig(voicePitch, voiceSpeed, voiceName)
                                    testSpeechEngine.testVoice("Oi! Eu sou a $name. Gostou da minha voz personalizada?")
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sheet_test_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = MinaSakuraPink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ouvir Voz da $name")
                            }
                        }
                    }
                }
            }

            // Pinned Save / Reset Footer Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onResetSheet(editingId) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restaurar")
                    }

                    Button(
                        onClick = { onSaveSheet(buildEditedSheet()) },
                        colors = ButtonDefaults.buttonColors(containerColor = MinaVioletPrimary),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("sheet_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salvar Ficha", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSelectorTab(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MinaVioletPrimary else Color.Transparent,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SheetTraitSlider(
    title: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text(text = "$value%", style = MaterialTheme.typography.bodySmall, color = MinaSakuraPink, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MinaSakuraPink,
                activeTrackColor = MinaVioletPrimary
            )
        )
    }
}
