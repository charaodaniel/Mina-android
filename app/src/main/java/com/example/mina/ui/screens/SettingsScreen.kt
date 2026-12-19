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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Weekend
import com.example.mina.data.DocumentAttachmentHelper
import com.example.mina.data.MinaDeviceHelper
import com.example.mina.ui.components.VoiceEditorDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.mina.auth.onGoogleSignInClicked
import com.example.mina.data.ClonedArtifact
import com.example.mina.data.ImageStorageHelper
import com.example.mina.data.MinaCatalog
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.UserProfile
import com.example.mina.ui.CloneState
import com.example.mina.ui.theme.MinaDangerRed
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

@Composable
fun SettingsScreen(
    profile: UserProfile,
    customOutfitPath: String?,
    uploadedImages: List<String>,
    clonedRepoName: String,
    clonedAtLabel: String,
    clonedArtifacts: List<ClonedArtifact>,
    cloneState: CloneState,
    isSignedIn: Boolean,
    userEmail: String?,
    onSaveSettings: (
        themeMode: String,
        voiceEnabled: Boolean,
        language: String,
        notificationsEnabled: Boolean,
        animationsEnabled: Boolean
    ) -> Unit,
    onSaveVoiceSettings: ((
        voiceEnabled: Boolean,
        pitch: Float,
        speed: Float,
        preset: String,
        voiceName: String
    ) -> Unit)? = null,
    onOpenPersonality: () -> Unit,
    onOpenAiModels: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onOpenAlbum: () -> Unit = {},
    onOpenManual: () -> Unit = {},
    onOpenDevStudio: () -> Unit = {},
    onOpenCharacter: () -> Unit = {},
    onOpenManu: () -> Unit = {},
    onOpenMemories: () -> Unit = {},
    onOpenRoom: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onMinaAutonomousChoose: () -> Unit = {},
    wakeWordEnabled: Boolean = false,
    onToggleWakeWord: (Boolean) -> Unit = {},
    locationSharingEnabled: Boolean = false,
    lastLocationSummary: String = "",
    onToggleLocationSharing: (Boolean) -> Unit = {},
    onRefreshLocation: () -> Unit = {},
    onUploadDeviceFile: (Uri) -> Unit = {},
    onUploadImage: (Uri) -> Unit,
    onUseImageAsMina: (String) -> Unit,
    onSendImageToChat: (String) -> Unit,
    onRemoveImage: (String) -> Unit,
    onCloneRepository: (repoInput: String, token: String?) -> Unit,
    onClearCloneError: () -> Unit,
    onSendArtifactToChat: (ClonedArtifact) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var selectedCategoryTab by remember { mutableStateOf("personalizacao") }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var repoInput by remember { mutableStateOf("charaodaniel/Mina-android") }
    var showTokenField by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }
    var previewArtifact by remember { mutableStateOf<ClonedArtifact?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadImage(uri)
        }
    }

    var cameraGranted by remember { mutableStateOf(MinaDeviceHelper.hasCameraPermission(context)) }
    var locationGranted by remember { mutableStateOf(MinaDeviceHelper.hasLocationPermission(context)) }
    var micGranted by remember { mutableStateOf(MinaDeviceHelper.hasMicPermission(context)) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val deviceFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { onUploadDeviceFile(it) }
    }

    val takePhotoSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            onUploadImage(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        if (granted) {
            runCatching {
                val (uri, _) = MinaDeviceHelper.createTempCameraCapture(context)
                pendingCameraUri = uri
                takePhotoSettingsLauncher.launch(uri)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        locationGranted = granted
        if (granted) {
            onToggleLocationSharing(true)
            onRefreshLocation()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
    }

    val isLight = profile.themeMode == "Claro"
    val bgBrush = if (isLight) {
        Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFF17082C), Color(0xFF230E40), Color(0xFF120720))
        )
    }
    val dividerColor = if (isLight) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    } else {
        Color.White.copy(alpha = 0.09f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .padding(top = topInset + 6.dp)
    ) {
        // Centered Top Header matching Phone 9 ("<   Configurações")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Configurações",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Separated Category Switcher: Personalização vs Sistema
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .border(1.dp, MinaVioletPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsCategoryTabButton(
                icon = Icons.Default.AutoAwesome,
                label = "Personalização",
                selected = selectedCategoryTab == "personalizacao",
                testTag = "settings_tab_personalization",
                modifier = Modifier.weight(1f),
                onClick = { selectedCategoryTab = "personalizacao" }
            )
            SettingsCategoryTabButton(
                icon = Icons.Default.Tune,
                label = "Sistema",
                selected = selectedCategoryTab == "sistema",
                testTag = "settings_tab_system",
                modifier = Modifier.weight(1f),
                onClick = { selectedCategoryTab = "sistema" }
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomInset + 28.dp)
        ) {

        if (selectedCategoryTab == "personalizacao") {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Visual & Figurinos da Mina",
                    style = MaterialTheme.typography.labelLarge,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCleanNavRow(
                        icon = Icons.Default.Face,
                        title = "Personalizar Personagem",
                        valueText = profile.selectedExpression,
                        modifier = Modifier.testTag("settings_character_row"),
                        onClick = onOpenCharacter
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.Checkroom,
                        title = "Guarda-Roupa",
                        valueText = MinaCatalog.outfitFor(profile.selectedOutfitId).name,
                        modifier = Modifier.testTag("settings_wardrobe_row"),
                        onClick = onOpenWardrobe
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.PhotoLibrary,
                        title = "Álbum de Roupas & Cenários",
                        valueText = "Troca rápida",
                        modifier = Modifier.testTag("settings_album_row"),
                        onClick = onOpenAlbum
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Mina, Escolha seu Figurino & Cenário",
                        valueText = "Automático",
                        modifier = Modifier.testTag("settings_mina_choose_outfit_row"),
                        onClick = onMinaAutonomousChoose
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Companheiras, Voz & Memórias",
                    style = MaterialTheme.typography.labelLarge,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCleanNavRow(
                        icon = Icons.Default.Psychology,
                        title = "Personalidade",
                        valueText = profile.conversationStyle,
                        modifier = Modifier.testTag("settings_personality_row"),
                        onClick = onOpenPersonality
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.Person,
                        title = "Fichas & Assistentes (Mina / Manu)",
                        valueText = when {
                            profile.dualModeEnabled -> "Turnos"
                            profile.activeAssistant == "manu" -> "Manu"
                            else -> "Mina"
                        },
                        modifier = Modifier.testTag("settings_manu_row"),
                        onClick = onOpenManu
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        title = "Voz e Áudio",
                        valueText = if (profile.voiceEnabled) profile.voicePreset else "Silencioso",
                        modifier = Modifier.testTag("settings_voice_row"),
                        onClick = { showVoiceDialog = true }
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.AutoStories,
                        title = "Memórias ♡",
                        valueText = "",
                        modifier = Modifier.testTag("settings_memories_row"),
                        onClick = onOpenMemories
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.Weekend,
                        title = "Quarto Virtual",
                        valueText = "",
                        modifier = Modifier.testTag("settings_room_row"),
                        onClick = onOpenRoom
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Aparência do Aplicativo",
                    style = MaterialTheme.typography.labelLarge,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCleanNavRow(
                        icon = Icons.Default.DarkMode,
                        title = "Tema",
                        valueText = profile.themeMode,
                        modifier = Modifier.testTag("settings_theme_row"),
                        onClick = { showThemeDialog = true }
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanSwitchRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Animações",
                        checked = profile.animationsEnabled,
                        switchTag = "settings_animations_switch",
                        onCheckedChange = {
                            onSaveSettings(
                                profile.themeMode,
                                profile.voiceEnabled,
                                profile.language,
                                profile.notificationsEnabled,
                                it
                            )
                        }
                    )
                }
            }
        } else {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "IA, Conversas & Ativação por Voz",
                    style = MaterialTheme.typography.labelLarge,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCleanNavRow(
                        icon = Icons.Default.Memory,
                        title = "Modelos de IA",
                        valueText = profile.selectedModel,
                        modifier = Modifier.testTag("settings_ai_models_row"),
                        onClick = onOpenAiModels
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.Speed,
                        title = "Desempenho",
                        valueText = profile.thinkingMode,
                        modifier = Modifier.testTag("settings_performance_row"),
                        onClick = onOpenAiModels
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.History,
                        title = "Histórico de Conversas",
                        valueText = "",
                        modifier = Modifier.testTag("settings_history_row"),
                        onClick = onOpenChat
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanSwitchRow(
                        icon = Icons.Default.RecordVoiceOver,
                        title = "Palavra de ativação \"Ei Mina\"",
                        checked = wakeWordEnabled,
                        switchTag = "settings_wake_word_switch",
                        onCheckedChange = onToggleWakeWord
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Sistema, Idioma & Segurança",
                    style = MaterialTheme.typography.labelLarge,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCleanNavRow(
                        icon = Icons.Default.Language,
                        title = "Idioma",
                        valueText = profile.language,
                        modifier = Modifier.testTag("settings_language_row"),
                        onClick = { showLanguageDialog = true }
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanSwitchRow(
                        icon = Icons.Default.Notifications,
                        title = "Notificações",
                        checked = profile.notificationsEnabled,
                        switchTag = "settings_notifications_switch",
                        onCheckedChange = {
                            onSaveSettings(
                                profile.themeMode,
                                profile.voiceEnabled,
                                profile.language,
                                it,
                                profile.animationsEnabled
                            )
                        }
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.Lock,
                        title = "Privacidade",
                        valueText = "",
                        modifier = Modifier.testTag("settings_privacy_row"),
                        onClick = { showPrivacyDialog = true }
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.Default.CloudSync,
                        title = "Backup e Sincronização",
                        valueText = if (isSignedIn) "Conectado" else "",
                        modifier = Modifier.testTag("settings_backup_nav_row"),
                        onClick = { showBackupDialog = true }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Programação, Servidor Local & Ajuda",
                    style = MaterialTheme.typography.labelLarge,
                    color = MinaSakuraPink,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsCleanNavRow(
                        icon = Icons.Default.Terminal,
                        title = "Estúdio Dev & Termux",
                        valueText = "Servidor & projetos",
                        modifier = Modifier.testTag("settings_dev_studio_row"),
                        onClick = onOpenDevStudio
                    )
                    SettingsDivider(dividerColor)

                    SettingsCleanNavRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Manual & Comandos",
                        valueText = "Guia de uso",
                        modifier = Modifier.testTag("settings_manual_row"),
                        onClick = onOpenManual
                    )
                }
            }
        }

        // Permissões e Recursos do Dispositivo (Sistema tab)
        if (selectedCategoryTab == "sistema") {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        1.dp,
                        MinaVioletPrimary.copy(alpha = 0.4f),
                        RoundedCornerShape(20.dp)
                    )
                    .testTag("settings_device_permissions_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Permissões e Recursos do Aparelho",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Controle câmera, localização, microfone e arquivos do dispositivo usados pela Mina.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Câmera
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, tint = MinaSakuraPink, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Câmera", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (cameraGranted) "Autorizada • pronta para tirar fotos" else "Toque para permitir acesso à câmera",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cameraGranted) MinaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (cameraGranted) {
                                    runCatching {
                                        val (uri, _) = MinaDeviceHelper.createTempCameraCapture(context)
                                        pendingCameraUri = uri
                                        takePhotoSettingsLauncher.launch(uri)
                                    }
                                } else {
                                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_camera_permission_button")
                        ) {
                            Text(if (cameraGranted) "Tirar foto" else "Permitir")
                        }
                    }

                    SettingsDivider(dividerColor)

                    // Localização
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = MinaSakuraPink, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Localização", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = when {
                                        !locationGranted -> "Permissão não concedida"
                                        lastLocationSummary.isNotBlank() -> lastLocationSummary
                                        else -> "Autorizada • toque em atualizar"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (locationGranted) MinaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = locationSharingEnabled && locationGranted,
                                onCheckedChange = { enable ->
                                    if (enable && !locationGranted) {
                                        locationPermissionLauncher.launch(MinaDeviceHelper.LOCATION_PERMISSIONS)
                                    } else {
                                        onToggleLocationSharing(enable)
                                        if (enable) onRefreshLocation()
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = MinaVioletPrimary),
                                modifier = Modifier.testTag("settings_location_switch")
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (locationGranted) {
                                    onRefreshLocation()
                                } else {
                                    locationPermissionLauncher.launch(MinaDeviceHelper.LOCATION_PERMISSIONS)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_location_refresh_button")
                        ) {
                            Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, tint = MinaSakuraPink, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (locationGranted) "Atualizar localização atual" else "Permitir localização")
                        }
                    }

                    SettingsDivider(dividerColor)

                    // Microfone
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Mic, contentDescription = null, tint = MinaSakuraPink, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Microfone", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (micGranted) "Autorizado • voz e \"Ei Mina\"" else "Necessário para conversar por voz",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (micGranted) MinaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!micGranted) {
                            OutlinedButton(
                                onClick = { micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_mic_permission_button")
                            ) {
                                Text("Permitir")
                            }
                        }
                    }

                    SettingsDivider(dividerColor)

                    Button(
                        onClick = {
                            deviceFilePickerLauncher.launch(DocumentAttachmentHelper.ALL_DEVICE_FILE_MIME_TYPES)
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MinaVioletDeep,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_upload_device_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Carregar Arquivo do Dispositivo")
                    }
                }
            }
        }
        } // end Permissões if (sistema)

        // Imagens & Galeria section (Personalização tab)
        if (selectedCategoryTab == "personalizacao") {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        1.dp,
                        MinaSakuraPink.copy(alpha = 0.35f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Imagens & Galeria",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Carregue imagens do telefone ou do GitHub para a Mina ver ou usar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MinaVioletDeep,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_upload_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Carregar Imagem do Telefone")
                    }

                    if (uploadedImages.isEmpty()) {
                        Text(
                            text = "Nenhuma imagem carregada ainda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uploadedImages, key = { it }) { imgPath ->
                                val isActiveMina = profile.selectedOutfitId == "custom_photo" &&
                                    customOutfitPath == imgPath
                                UploadedImageGalleryCard(
                                    imagePath = imgPath,
                                    isActiveMina = isActiveMina,
                                    onUseAsMina = { onUseImageAsMina(imgPath) },
                                    onSendToChat = { onSendImageToChat(imgPath) },
                                    onRemove = { onRemoveImage(imgPath) }
                                )
                            }
                        }
                    }
                }
            }
        }
        } // end Galeria if (personalizacao)

        // Habilidade: Git Clone & Conta Google (Sistema tab)
        if (selectedCategoryTab == "sistema") {
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        1.dp,
                        MinaVioletPrimary.copy(alpha = 0.4f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Habilidade: Git Clone (GitHub)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Baixa assets e artefatos do GitHub para a Mina usar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        singleLine = true,
                        label = { Text("Repositório ou URL do GitHub") },
                        placeholder = { Text("usuario/repositorio") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_git_repo_input")
                    )

                    TextButton(
                        onClick = { showTokenField = !showTokenField },
                        modifier = Modifier.testTag("settings_git_token_toggle")
                    ) {
                        Text(if (showTokenField) "Ocultar Token" else "Repositório privado? Adicionar Token")
                    }

                    if (showTokenField) {
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text("GitHub Token (opcional)") },
                            placeholder = { Text("ghp_...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_git_token_input")
                        )
                    }

                    if (cloneState.errorMessage != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cloneState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearCloneError) {
                                    Text("OK")
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onClearCloneError()
                            onCloneRepository(repoInput, tokenInput.takeIf { it.isNotBlank() })
                        },
                        enabled = !cloneState.isCloning && repoInput.isNotBlank(),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MinaVioletDeep,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_git_clone_button")
                    ) {
                        if (cloneState.isCloning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = cloneState.progressMessage ?: "Clonando...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clonar Arquivos e Imagens")
                        }
                    }

                    if (clonedRepoName.isNotBlank()) {
                        HorizontalDivider(color = dividerColor)
                        Text(
                            text = "Clonado: $clonedRepoName • $clonedAtLabel (${clonedArtifacts.size} artefatos)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MinaOnlineGreen
                        )

                        if (clonedArtifacts.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                clonedArtifacts.take(12).forEach { artifact ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clickable { previewArtifact = artifact }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = null,
                                                tint = MinaSakuraPink,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = artifact.path,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Abrir artefato",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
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

        // Conta Google inline section (also accessible from row 7 "Backup e Sincronização")
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isSignedIn) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (isSignedIn) MinaOnlineGreen else MinaSakuraPink,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Conta Google e Backup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isSignedIn) {
                                    userEmail?.ifBlank { "Conta Google conectada" } ?: "Conta Google conectada"
                                } else {
                                    "Modo local • Entre para salvar suas memórias na nuvem"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (authError != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (isSignedIn) {
                        OutlinedButton(
                            onClick = onSignOut,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MinaDangerRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sair da conta")
                        }
                    } else {
                        Button(
                            onClick = {
                                authError = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = { isSigningIn = false },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isSigningIn = false }
                                )
                            },
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MinaVioletDeep,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = MinaSakuraPink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Entrar com Google")
                            }
                        }
                    }
                }
            }
        }
        } // end Sistema cards if
        } // end LazyColumn
    } // end Column

    if (showVoiceDialog) {
        VoiceEditorDialog(
            profile = profile,
            onDismiss = { showVoiceDialog = false },
            onSave = { enabled, pitch, speed, preset, voiceName ->
                if (onSaveVoiceSettings != null) {
                    onSaveVoiceSettings(enabled, pitch, speed, preset, voiceName)
                } else {
                    onSaveSettings(
                        profile.themeMode,
                        enabled,
                        profile.language,
                        profile.notificationsEnabled,
                        profile.animationsEnabled
                    )
                }
                showVoiceDialog = false
            }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Backup e Sincronização") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isSignedIn) {
                            "Conectado como ${userEmail ?: "Conta Google"}. Suas memórias e preferências são sincronizadas na nuvem."
                        } else {
                            "Seus dados estão salvos localmente. Entre com sua conta Google para fazer backup e sincronizar entre dispositivos."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (authError != null) {
                        Text(
                            text = authError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                if (isSignedIn) {
                    TextButton(
                        onClick = {
                            onSignOut()
                            showBackupDialog = false
                        }
                    ) {
                        Text("Sair da conta", color = MinaDangerRed)
                    }
                } else {
                    Button(
                        onClick = {
                            authError = null
                            isSigningIn = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isSigningIn = false
                                    showBackupDialog = false
                                },
                                onAuthError = { msg ->
                                    isSigningIn = false
                                    authError = msg
                                },
                                scope = scope,
                                onAuthCancelled = { isSigningIn = false }
                            )
                        },
                        enabled = !isSigningIn
                    ) {
                        Text(if (isSigningIn) "Conectando..." else "Entrar com Google")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacidade e Segurança") },
            text = {
                Text(
                    text = "Suas conversas, memórias e imagens ficam salvas localmente no aparelho por padrão. " +
                        "O seletor de fotos usa o Photo Picker do Android sem exigir acesso amplo ao armazenamento. " +
                        "Ao conectar sua conta Google, apenas seu perfil, histórico e memórias são sincronizados com segurança."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Entendi") }
            }
        )
    }

    val selectedArtifact = previewArtifact
    if (selectedArtifact != null) {
        AlertDialog(
            onDismissRequest = { previewArtifact = null },
            title = { Text(selectedArtifact.path) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = selectedArtifact.content,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        previewArtifact = null
                        onSendArtifactToChat(selectedArtifact)
                    }
                ) {
                    Text("Enviar p/ Mina")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewArtifact = null }) { Text("Fechar") }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Escolher Tema") },
            text = {
                Column {
                    MinaCatalog.themeModes.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    onSaveSettings(
                                        mode,
                                        profile.voiceEnabled,
                                        profile.language,
                                        profile.notificationsEnabled,
                                        profile.animationsEnabled
                                    )
                                    showThemeDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = mode == profile.themeMode, onClick = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = mode)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Fechar") }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Idioma da Mina") },
            text = {
                Column {
                    listOf("Português", "English", "Español").forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable {
                                    onSaveSettings(
                                        profile.themeMode,
                                        profile.voiceEnabled,
                                        lang,
                                        profile.notificationsEnabled,
                                        profile.animationsEnabled
                                    )
                                    showLanguageDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = lang == profile.language, onClick = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = lang)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Fechar") }
            }
        )
    }
}

@Composable
private fun SettingsCategoryTabButton(
    icon: ImageVector,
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
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MinaSakuraPink else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingsDivider(color: Color) {
    HorizontalDivider(
        color = color,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
private fun SettingsCleanNavRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MinaVioletPrimary.copy(alpha = 0.2f))
                .border(1.dp, MinaVioletPrimary.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFE6D4FF),
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (valueText.isNotBlank()) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsCleanSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    switchTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MinaVioletPrimary.copy(alpha = 0.2f))
                .border(1.dp, MinaVioletPrimary.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFE6D4FF),
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MinaVioletPrimary,
                uncheckedThumbColor = Color(0xFFD8C6F2),
                uncheckedTrackColor = Color(0xFF341E57)
            ),
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Composable
private fun UploadedImageGalleryCard(
    imagePath: String,
    isActiveMina: Boolean,
    onUseAsMina: () -> Unit,
    onSendToChat: () -> Unit,
    onRemove: () -> Unit
) {
    val bitmap = remember(imagePath) { ImageStorageHelper.loadBitmapFromPath(imagePath) }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .width(172.dp)
            .border(
                width = if (isActiveMina) 2.dp else 1.dp,
                color = if (isActiveMina) MinaSakuraPink else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Imagem carregada",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                if (isActiveMina) {
                    Surface(
                        shape = CircleShape,
                        color = MinaSakuraPink,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Em uso na Mina",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(Color(0x88120820), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remover imagem",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onUseAsMina,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Face,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Usar na Mina",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onSendToChat,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MinaVioletDeep,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Enviar p/ Mina",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
