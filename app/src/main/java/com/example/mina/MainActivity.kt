package com.example.mina

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.mina.auth.signOut
import com.example.mina.data.AssistantDefaults
import com.example.mina.data.LocalAiProviderStore
import com.example.mina.data.LocalMinaStore
import com.example.mina.data.MinaAiService
import com.example.mina.data.MinaRepository
import com.example.mina.data.MinaScreenKey
import com.example.mina.data.MinaSpeechEngine
import com.example.mina.data.MinaWakeWordManager
import com.example.mina.data.UserProfile
import com.example.mina.data.WakeListenerMode
import com.example.mina.firebase.configureAppCheck
import com.example.mina.ui.MinaViewModel
import com.example.mina.ui.UiState
import com.example.mina.ui.components.MinaWakeOverlay
import com.example.mina.ui.components.WakeOverlayState
import com.example.mina.ui.screens.AiModelsScreen
import com.example.mina.ui.screens.AlbumScreen
import com.example.mina.ui.screens.CharacterScreen
import com.example.mina.ui.screens.ChatScreen
import com.example.mina.ui.screens.DevStudioScreen
import com.example.mina.ui.screens.HomeScreen
import com.example.mina.ui.screens.ManualScreen
import com.example.mina.ui.screens.ManuScreen
import com.example.mina.ui.screens.MemoriesScreen
import com.example.mina.ui.screens.PersonalityScreen
import com.example.mina.ui.screens.SettingsScreen
import com.example.mina.ui.screens.VirtualRoomScreen
import com.example.mina.ui.screens.VoiceChatScreen
import com.example.mina.ui.screens.WardrobeScreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaTheme
import com.example.mina.ui.theme.MinaVioletPrimary
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object ChatRoute
@Serializable data object MemoriesRoute
@Serializable data object SettingsRoute
@Serializable data object VoiceChatRoute
@Serializable data object CharacterRoute
@Serializable data object ManuRoute
@Serializable data object WardrobeRoute
@Serializable data object PersonalityRoute
@Serializable data object AiModelsRoute
@Serializable data object VirtualRoomRoute
@Serializable data object ManualRoute
@Serializable data object AlbumRoute
@Serializable data object DevStudioRoute

private data class BottomNavTab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}.distinctUntilChanged { a, b -> a?.uid == b?.uid }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val firebaseAuth = remember { FirebaseAuth.getInstance() }
            val authFlow = remember { firebaseAuth.authStateFlow() }
            val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = firebaseAuth.currentUser)

            val scopeKey = currentUser?.uid ?: "local"
            key(scopeKey) {
                val context = LocalContext.current
                val firestoreDatabaseId = remember(context) {
                    context.applicationContext.getString(R.string.firestore_database_id)
                }
                val localStore = remember(context) { LocalMinaStore(context) }
                val providerStore = remember(context) { LocalAiProviderStore(context) }
                val repository = remember(firestoreDatabaseId) {
                    MinaRepository(
                        db = FirebaseFirestore.getInstance(firestoreDatabaseId),
                        auth = firebaseAuth
                    )
                }
                val aiService = remember { MinaAiService() }
                val minaViewModel: MinaViewModel = viewModel(
                    key = scopeKey,
                    factory = viewModelFactory {
                        initializer {
                            MinaViewModel(
                                localStore = localStore,
                                repository = repository,
                                aiService = aiService,
                                currentUserId = currentUser?.uid,
                                providerStore = providerStore
                            )
                        }
                    }
                )

                MinaAppContent(
                    viewModel = minaViewModel,
                    userId = currentUser?.uid,
                    userEmail = currentUser?.email
                )
            }
        }
    }
}

@Composable
private fun MinaAppContent(
    viewModel: MinaViewModel,
    userId: String?,
    userEmail: String?
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val chatStreamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val customOutfitPath by viewModel.customOutfitPath.collectAsStateWithLifecycle()
    val customOutfits by viewModel.customOutfits.collectAsStateWithLifecycle()
    val selectedScenarioId by viewModel.selectedScenarioId.collectAsStateWithLifecycle()
    val chatImagePaths by viewModel.chatImagePaths.collectAsStateWithLifecycle()
    val uploadedImages by viewModel.uploadedImages.collectAsStateWithLifecycle()
    val clonedRepoName by viewModel.clonedRepoName.collectAsStateWithLifecycle()
    val clonedAtLabel by viewModel.clonedAtLabel.collectAsStateWithLifecycle()
    val clonedArtifacts by viewModel.clonedArtifacts.collectAsStateWithLifecycle()
    val savedDocuments by viewModel.savedDocuments.collectAsStateWithLifecycle()
    val wakeWordEnabled by viewModel.wakeWordEnabled.collectAsStateWithLifecycle()
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsStateWithLifecycle()
    val locationSharingEnabled by viewModel.locationSharingEnabled.collectAsStateWithLifecycle()
    val lastLocationSummary by viewModel.lastLocationSummary.collectAsStateWithLifecycle()
    val devProjects by viewModel.devProjects.collectAsStateWithLifecycle()
    val devServerStatus by viewModel.devServerStatus.collectAsStateWithLifecycle()
    val lastTermuxResult by viewModel.lastTermuxResult.collectAsStateWithLifecycle()
    val cloneState by viewModel.cloneState.collectAsStateWithLifecycle()
    val providerSettings by viewModel.providerSettings.collectAsStateWithLifecycle()
    val assistantSheets by viewModel.assistantSheets.collectAsStateWithLifecycle()

    val activeProfile = (profileState as? UiState.Success)?.data
        ?: UserProfile(userId = userId ?: "local")
    val activeMessages = (messagesState as? UiState.Success)?.data ?: emptyList()
    val activeMemories = (memoriesState as? UiState.Success)?.data ?: emptyList()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    MinaTheme(themeMode = activeProfile.themeMode) {
        when (val pState = profileState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MinaSakuraPink,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Preparando a Mina ♡",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Não foi possível sincronizar os dados da nuvem.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = pState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = { signOut(credentialManager, scope) }) {
                            Text("Voltar ao modo local")
                        }
                    }
                }
            }

            is UiState.Success -> {
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                LaunchedEffect(statusBanner) {
                    val message = statusBanner
                    if (message != null) {
                        snackbarHostState.showSnackbar(message)
                        viewModel.clearStatusBanner()
                    }
                }

                val bottomTabs = remember {
                    listOf(
                        BottomNavTab(HomeRoute, "Início", Icons.Default.Home, "nav_home"),
                        BottomNavTab(ChatRoute, "Conversas", Icons.Default.ChatBubble, "nav_chat"),
                        BottomNavTab(MemoriesRoute, "Memórias", Icons.Default.AutoStories, "nav_memories"),
                        BottomNavTab(SettingsRoute, "Config.", Icons.Default.Settings, "nav_settings")
                    )
                }

                val showBottomBar = false

                Scaffold(
                    contentWindowInsets = WindowInsets.navigationBars,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = if (activeProfile.themeMode == "Claro") {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    androidx.compose.ui.graphics.Color(0xFF150826)
                                },
                                tonalElevation = 0.dp
                            ) {
                                bottomTabs.forEach { tab ->
                                    val selected = when (tab.route) {
                                        is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                        is ChatRoute -> currentDestination?.hasRoute<ChatRoute>() == true
                                        is MemoriesRoute -> currentDestination?.hasRoute<MemoriesRoute>() == true
                                        is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                        else -> false
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MinaSakuraPink,
                                            selectedTextColor = MinaSakuraPink,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MinaVioletPrimary.copy(alpha = 0.22f)
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                val isVoiceRouteActive = currentDestination?.hasRoute<VoiceChatRoute>() == true
                val lifecycleOwner = LocalLifecycleOwner.current
                val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                var wakeOverlayState by remember { mutableStateOf(WakeOverlayState()) }
                var isForeground by remember { mutableStateOf(true) }

                val wakeMinaSheet = assistantSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
                val wakeManuSheet = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()
                val wakeActiveSheet = if (!activeProfile.dualModeEnabled && activeProfile.activeAssistant == "manu") wakeManuSheet else wakeMinaSheet
                val wakeSpeechEngine = remember(context) {
                    MinaSpeechEngine(
                        context = context,
                        pitch = wakeActiveSheet.voicePitch,
                        speechRate = wakeActiveSheet.voiceSpeed,
                        selectedVoiceName = wakeActiveSheet.voiceName
                    )
                }
                LaunchedEffect(wakeActiveSheet.voicePitch, wakeActiveSheet.voiceSpeed, wakeActiveSheet.voiceName) {
                    wakeSpeechEngine.updateVoiceConfig(wakeActiveSheet.voicePitch, wakeActiveSheet.voiceSpeed, wakeActiveSheet.voiceName)
                }
                DisposableEffect(wakeSpeechEngine) {
                    onDispose { wakeSpeechEngine.destroy() }
                }

                val wakeManagerRef = remember { arrayOf<MinaWakeWordManager?>(null) }
                val wakeManager = remember(context) {
                    MinaWakeWordManager(
                        context = context,
                        onWakeDetected = { trailingCommand ->
                            val currentSheets = viewModel.assistantSheets.value
                            val currentProf = (viewModel.profileState.value as? UiState.Success)?.data ?: activeProfile
                            val currentSheet = if (!currentProf.dualModeEnabled && currentProf.activeAssistant == "manu") {
                                currentSheets["manu"] ?: AssistantDefaults.defaultManuSheet()
                            } else {
                                currentSheets["mina"] ?: AssistantDefaults.defaultMinaSheet()
                            }
                            if (trailingCommand.isBlank()) {
                                val greeting = if (currentSheet.id == "manu") {
                                    "E aí! Tô ouvindo 💜 Pode falar!"
                                } else {
                                    "Oi! Estou ouvindo ♡ Pode falar!"
                                }
                                wakeOverlayState = WakeOverlayState(
                                    visible = true,
                                    statusLabel = "${currentSheet.name} ouvindo seu comando...",
                                    heardText = "Ei Mina",
                                    replyText = greeting,
                                    isListeningCommand = true
                                )
                                if (currentProf.voiceEnabled) {
                                    wakeManagerRef[0]?.pause()
                                    wakeSpeechEngine.updateVoiceConfig(currentSheet.voicePitch, currentSheet.voiceSpeed, currentSheet.voiceName)
                                    wakeSpeechEngine.speak(greeting) {
                                        wakeManagerRef[0]?.listenForFollowUpCommand()
                                    }
                                } else {
                                    wakeManagerRef[0]?.listenForFollowUpCommand()
                                }
                            } else {
                                wakeOverlayState = WakeOverlayState(
                                    visible = true,
                                    statusLabel = "${currentSheet.name} processando comando...",
                                    heardText = trailingCommand,
                                    replyText = "",
                                    isListeningCommand = false
                                )
                                wakeManagerRef[0]?.pause()
                                viewModel.sendMessage(
                                    rawText = trailingCommand,
                                    context = context,
                                    screenKey = MinaScreenKey.VOICE,
                                    onAiReplyComplete = { reply ->
                                        val cleanReply = reply.removePrefix("[Manu] ").trimStart()
                                        val replySheet = if (reply.startsWith("[Manu] ")) {
                                            viewModel.assistantSheets.value["manu"] ?: AssistantDefaults.defaultManuSheet()
                                        } else {
                                            viewModel.assistantSheets.value["mina"] ?: AssistantDefaults.defaultMinaSheet()
                                        }
                                        wakeOverlayState = WakeOverlayState(
                                            visible = true,
                                            statusLabel = "${replySheet.name} respondeu ♡",
                                            heardText = trailingCommand,
                                            replyText = cleanReply,
                                            isListeningCommand = false
                                        )
                                        if (viewModel.profileState.value.let { (it as? UiState.Success)?.data?.voiceEnabled == true }) {
                                            wakeSpeechEngine.updateVoiceConfig(replySheet.voicePitch, replySheet.voiceSpeed, replySheet.voiceName)
                                            wakeSpeechEngine.speak(cleanReply) {
                                                if (viewModel.wakeWordEnabled.value && isForeground && !isVoiceRouteActive) {
                                                    wakeManagerRef[0]?.resume()
                                                }
                                            }
                                        } else if (viewModel.wakeWordEnabled.value && isForeground && !isVoiceRouteActive) {
                                            wakeManagerRef[0]?.resume()
                                        }
                                    }
                                )
                            }
                        },
                        onModeChanged = { mode ->
                            if (mode == WakeListenerMode.LISTENING_COMMAND && wakeOverlayState.visible) {
                                wakeOverlayState = wakeOverlayState.copy(
                                    statusLabel = "Ouvindo seu comando...",
                                    isListeningCommand = true
                                )
                            }
                        },
                        onPartialTranscript = { partial ->
                            if (wakeOverlayState.visible) {
                                wakeOverlayState = wakeOverlayState.copy(heardText = partial)
                            }
                        },
                        onUnavailable = { err ->
                            viewModel.setWakeWordEnabled(false, announce = false)
                            viewModel.showBannerMessage(err)
                        }
                    ).also { wakeManagerRef[0] = it }
                }

                DisposableEffect(lifecycleOwner, wakeManager) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> isForeground = true
                            Lifecycle.Event.ON_PAUSE -> isForeground = false
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        wakeManager.destroy()
                    }
                }

                val wakePermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        viewModel.setWakeWordEnabled(true)
                    } else {
                        viewModel.setWakeWordEnabled(false, announce = false)
                        viewModel.showBannerMessage("Permissão de microfone necessária para ativar o \"Ei Mina\".")
                    }
                }

                val handleToggleWakeWord: (Boolean) -> Unit = { enable ->
                    if (!enable) {
                        viewModel.setWakeWordEnabled(false)
                        wakeOverlayState = WakeOverlayState(visible = false)
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            viewModel.setWakeWordEnabled(true)
                        } else {
                            wakePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }

                LaunchedEffect(wakeWordEnabled, isForeground, isVoiceRouteActive) {
                    val micGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (wakeWordEnabled && isForeground && !isVoiceRouteActive && micGranted) {
                        wakeManager.start()
                    } else if (wakeWordEnabled && (!isForeground || isVoiceRouteActive)) {
                        wakeManager.pause()
                    } else {
                        wakeManager.stop()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    messages = activeMessages,
                                    customOutfits = customOutfits,
                                    assistantSheets = assistantSheets,
                                    onSelectAssistantMode = { assistant, dual ->
                                        viewModel.setAssistantMode(assistant, dual)
                                    },
                                    onStartChat = { navController.navigate(ChatRoute) },
                                    onOpenVoiceChat = { navController.navigate(VoiceChatRoute) },
                                    onOpenCharacter = { navController.navigate(CharacterRoute) },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onOpenPersonality = { navController.navigate(PersonalityRoute) },
                                    onOpenMemories = { navController.navigate(MemoriesRoute) },
                                    onOpenAiModels = { navController.navigate(AiModelsRoute) },
                                    onOpenSettings = { navController.navigate(SettingsRoute) },
                                    onOpenRoom = { navController.navigate(VirtualRoomRoute) },
                                    onOpenManual = { navController.navigate(ManualRoute) },
                                    onOpenAlbum = { navController.navigate(AlbumRoute) },
                                    onOpenDevStudio = { navController.navigate(DevStudioRoute) },
                                    onOpenManu = { navController.navigate(ManuRoute) },
                                    wakeWordEnabled = wakeWordEnabled,
                                    onToggleWakeWord = handleToggleWakeWord,
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() },
                                    onShareScreenToChat = { capture ->
                                        viewModel.sendMessage(
                                            rawText = "Mina, olha a minha tela agora e me diz o que você está vendo! Dá a sua opinião sincera sobre o visual/wallpaper ♡",
                                            attachedImage = capture.bitmap,
                                            attachedImagePath = capture.path,
                                            context = context,
                                            screenKey = MinaScreenKey.SCREEN_VISION
                                        )
                                        navController.navigate(ChatRoute)
                                    },
                                    onScreenCaptureError = { msg -> viewModel.showBannerMessage(msg) }
                                )
                            }

                            composable<ChatRoute> {
                                val chatContext = LocalContext.current
                                ChatScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    messages = activeMessages,
                                    chatImagePaths = chatImagePaths,
                                    streamState = chatStreamState,
                                    savedDocuments = savedDocuments,
                                    devServerUrl = devServerStatus.takeIf { it.isRunning }?.let {
                                        it.primaryLanUrl.ifBlank { it.url }
                                    }.orEmpty(),
                                    assistantSheets = assistantSheets,
                                    nextTurnSpeaker = viewModel.resolveNextResponder(activeProfile, activeMessages),
                                    onSelectAssistantMode = { assistant, dual ->
                                        viewModel.setAssistantMode(assistant, dual)
                                    },
                                    onOpenManu = { navController.navigate(ManuRoute) },
                                    onOpenDevStudio = { navController.navigate(DevStudioRoute) },
                                    onDeleteSavedDocument = { id -> viewModel.deleteSavedDocument(id) },
                                    onSendMessage = { text, bmp, path, docs ->
                                        viewModel.sendMessage(
                                            rawText = text,
                                            attachedImage = bmp,
                                            attachedImagePath = path,
                                            context = chatContext,
                                            screenKey = MinaScreenKey.CHAT,
                                            attachedDocuments = docs
                                        )
                                    },
                                    onOpenVoiceChat = { navController.navigate(VoiceChatRoute) },
                                    onOpenRoom = { navController.navigate(VirtualRoomRoute) },
                                    onClearChat = { viewModel.clearChatHistory() },
                                    onDismissError = { viewModel.clearChatError() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<VoiceChatRoute> {
                                val voiceContext = LocalContext.current
                                VoiceChatScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    streamState = chatStreamState,
                                    assistantSheets = assistantSheets,
                                    handsFreeEnabled = handsFreeEnabled,
                                    onToggleHandsFree = { enabled -> viewModel.setHandsFreeEnabled(enabled, announce = false) },
                                    onSelectAssistantMode = { assistant, dual ->
                                        viewModel.setAssistantMode(assistant, dual)
                                    },
                                    onSaveVoiceSettings = { enabled, pitch, speed, preset, voiceName ->
                                        viewModel.saveVoiceSettings(enabled, pitch, speed, preset, voiceName)
                                        if (!activeProfile.dualModeEnabled && activeProfile.activeAssistant == "manu") {
                                            val manu = assistantSheets["manu"] ?: AssistantDefaults.defaultManuSheet()
                                            viewModel.saveAssistantSheet(
                                                manu.copy(
                                                    voicePitch = pitch,
                                                    voiceSpeed = speed,
                                                    voicePreset = preset,
                                                    voiceName = voiceName
                                                )
                                            )
                                        }
                                    },
                                    onSendVoiceMessage = { spoken, bmp, onReply ->
                                        viewModel.sendMessage(
                                            rawText = spoken,
                                            attachedImage = bmp,
                                            context = voiceContext,
                                            screenKey = MinaScreenKey.VOICE,
                                            onAiReplyComplete = onReply
                                        )
                                    },
                                    onHangUp = { navController.popBackStack() }
                                )
                            }

                            composable<CharacterRoute> {
                                CharacterScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    customOutfits = customOutfits,
                                    onApplyAppearance = { outfitId, occasion, expression ->
                                        viewModel.saveAppearance(outfitId, occasion, expression)
                                    },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<ManuRoute> {
                                ManuScreen(
                                    activeAssistant = activeProfile.activeAssistant,
                                    onSelectAssistant = { assistant -> viewModel.setActiveAssistant(assistant) },
                                    dualModeEnabled = activeProfile.dualModeEnabled,
                                    onToggleDualMode = { enabled -> viewModel.setDualModeEnabled(enabled) },
                                    assistantSheets = assistantSheets,
                                    onSaveSheet = { sheet -> viewModel.saveAssistantSheet(sheet) },
                                    onResetSheet = { id -> viewModel.resetAssistantSheet(id) },
                                    onPickSheetAvatar = { id, uri -> viewModel.updateAssistantSheetAvatar(context, id, uri) },
                                    onClearSheetAvatar = { id ->
                                        val current = assistantSheets[id]
                                        if (current != null) {
                                            viewModel.saveAssistantSheet(current.copy(avatarPath = null))
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<WardrobeRoute> {
                                WardrobeScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    customOutfits = customOutfits,
                                    selectedScenarioId = selectedScenarioId,
                                    onSelectOutfit = { outfit ->
                                        viewModel.saveAppearance(
                                            outfitId = outfit.id,
                                            occasion = outfit.occasion,
                                            expression = activeProfile.selectedExpression
                                        )
                                        navController.popBackStack()
                                    },
                                    onUploadCustomOutfit = { uri ->
                                        viewModel.uploadCustomOutfit(context, uri)
                                    },
                                    onAddCustomOutfitModel = { uri, name, desc, cat, occ, isScenario, style ->
                                        viewModel.addCustomOutfitModel(
                                            context = context,
                                            uri = uri,
                                            name = name,
                                            description = desc,
                                            category = cat,
                                            occasion = occ,
                                            isScenario = isScenario,
                                            styleLevel = style
                                        )
                                    },
                                    onDeleteCustomOutfit = { id ->
                                        viewModel.deleteCustomOutfitModel(id)
                                    },
                                    onSelectCustomScenario = { id ->
                                        viewModel.selectCustomScenario(id)
                                    },
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() },
                                    onOpenAlbum = { navController.navigate(AlbumRoute) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<AlbumRoute> {
                                AlbumScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    customOutfits = customOutfits,
                                    selectedScenarioId = selectedScenarioId,
                                    onApplyOutfit = { outfitId, occasion, expression ->
                                        viewModel.saveAppearance(
                                            outfitId = outfitId,
                                            occasion = occasion,
                                            expression = expression
                                        )
                                    },
                                    onSelectScenario = { id ->
                                        viewModel.selectCustomScenario(id)
                                    },
                                    onAddCustomOutfitModel = { uri, name, desc, cat, occ, isScenario, style ->
                                        viewModel.addCustomOutfitModel(
                                            context = context,
                                            uri = uri,
                                            name = name,
                                            description = desc,
                                            category = cat,
                                            occasion = occ,
                                            isScenario = isScenario,
                                            styleLevel = style
                                        )
                                    },
                                    onUpdateCustomOutfitModel = { recordId, name, desc, cat, occ, isScenario, style ->
                                        viewModel.updateCustomOutfitModel(
                                            recordId = recordId,
                                            name = name,
                                            description = desc,
                                            category = cat,
                                            occasion = occ,
                                            isScenario = isScenario,
                                            styleLevel = style
                                        )
                                    },
                                    onDeleteCustomOutfitModel = { id ->
                                        viewModel.deleteCustomOutfitModel(id)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<MemoriesRoute> {
                                MemoriesScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    memories = activeMemories,
                                    onUpdateProfileLikes = { nick, likes ->
                                        viewModel.saveProfileLikes(nick, likes)
                                    },
                                    onAddMemory = { title, icon ->
                                        viewModel.addMemory(title, icon)
                                    },
                                    onDeleteMemory = { id ->
                                        viewModel.deleteMemory(id)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<PersonalityRoute> {
                                PersonalityScreen(
                                    profile = activeProfile,
                                    onSavePersonality = { aff, play, shy, init, style, moreAff, jokes ->
                                        viewModel.savePersonality(
                                            aff, play, shy, init, style, moreAff, jokes
                                        )
                                        navController.popBackStack()
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<AiModelsRoute> {
                                AiModelsScreen(
                                    profile = activeProfile,
                                    providerSettings = providerSettings,
                                    onTestProvider = { cfg -> viewModel.testProviderConnection(cfg) },
                                    onSaveAiModel = { modelId, economic, thinkingMode, updatedProviders ->
                                        viewModel.saveAiAndProviderSettings(
                                            modelId = modelId,
                                            economicMode = economic,
                                            thinkingMode = thinkingMode,
                                            settings = updatedProviders
                                        )
                                        navController.popBackStack()
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<SettingsRoute> {
                                SettingsScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    uploadedImages = uploadedImages,
                                    clonedRepoName = clonedRepoName,
                                    clonedAtLabel = clonedAtLabel,
                                    clonedArtifacts = clonedArtifacts,
                                    cloneState = cloneState,
                                    isSignedIn = userId != null,
                                    userEmail = userEmail,
                                    onSaveSettings = { theme, voice, lang, notif, anim ->
                                        viewModel.saveSettings(theme, voice, lang, notif, anim)
                                    },
                                    onSaveVoiceSettings = { voice, pitch, speed, preset, voiceName ->
                                        viewModel.saveVoiceSettings(voice, pitch, speed, preset, voiceName)
                                    },
                                    onOpenPersonality = { navController.navigate(PersonalityRoute) },
                                    onOpenAiModels = { navController.navigate(AiModelsRoute) },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onOpenAlbum = { navController.navigate(AlbumRoute) },
                                    onOpenManual = { navController.navigate(ManualRoute) },
                                    onOpenDevStudio = { navController.navigate(DevStudioRoute) },
                                    onOpenCharacter = { navController.navigate(CharacterRoute) },
                                    onOpenManu = { navController.navigate(ManuRoute) },
                                    onOpenMemories = { navController.navigate(MemoriesRoute) },
                                    onOpenRoom = { navController.navigate(VirtualRoomRoute) },
                                    onOpenChat = { navController.navigate(ChatRoute) },
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() },
                                    wakeWordEnabled = wakeWordEnabled,
                                    onToggleWakeWord = handleToggleWakeWord,
                                    locationSharingEnabled = locationSharingEnabled,
                                    lastLocationSummary = lastLocationSummary,
                                    onToggleLocationSharing = { enabled -> viewModel.setLocationSharingEnabled(enabled) },
                                    onRefreshLocation = { viewModel.refreshAndSaveLocation(context) },
                                    onUploadDeviceFile = { uri -> viewModel.saveDeviceFileToGallery(context, uri) },
                                    onUploadImage = { uri -> viewModel.uploadGalleryImage(context, uri) },
                                    onUseImageAsMina = { path -> viewModel.useGalleryImageAsMina(path) },
                                    onSendImageToChat = { path ->
                                        viewModel.sendGalleryImageToChat(path, context)
                                        navController.navigate(ChatRoute)
                                    },
                                    onRemoveImage = { path -> viewModel.removeGalleryImage(path) },
                                    onCloneRepository = { repo, token ->
                                        viewModel.cloneGitHubRepository(context, repo, token)
                                    },
                                    onClearCloneError = { viewModel.clearCloneError() },
                                    onSendArtifactToChat = { artifact ->
                                        viewModel.sendArtifactToChat(artifact)
                                        navController.navigate(ChatRoute)
                                    },
                                    onSignOut = { signOut(credentialManager, scope) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<VirtualRoomRoute> {
                                VirtualRoomScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
                                    customOutfits = customOutfits,
                                    assistantSheets = assistantSheets,
                                    roomState = roomState,
                                    onSelectAssistantMode = { assistant, dual ->
                                        viewModel.setAssistantMode(assistant, dual)
                                    },
                                    onAction = { action -> viewModel.triggerRoomAction(action) },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onOpenChat = { navController.navigate(ChatRoute) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<ManualRoute> {
                                ManualScreen(
                                    profile = activeProfile,
                                    wakeWordEnabled = wakeWordEnabled,
                                    onToggleWakeWord = handleToggleWakeWord,
                                    onRunCommand = { cmd ->
                                        val cleaned = cmd.trim()
                                        if (cleaned.equals("Ei Mina", ignoreCase = true)) {
                                            handleToggleWakeWord(true)
                                        } else {
                                            viewModel.sendMessage(
                                                rawText = cleaned,
                                                context = context,
                                                screenKey = MinaScreenKey.CHAT
                                            )
                                            navController.navigate(ChatRoute)
                                        }
                                    },
                                    onAskInChat = { question ->
                                        viewModel.sendMessage(
                                            rawText = question,
                                            context = context,
                                            screenKey = MinaScreenKey.CHAT
                                        )
                                        navController.navigate(ChatRoute)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<DevStudioRoute> {
                                DevStudioScreen(
                                    profile = activeProfile,
                                    devProjects = devProjects,
                                    serverStatus = devServerStatus,
                                    lastTermuxResult = lastTermuxResult,
                                    onCreateProject = { name, stack, port, autoStart ->
                                        viewModel.createDevProject(
                                            context = context,
                                            name = name,
                                            stack = stack,
                                            port = port,
                                            autoStartServer = autoStart
                                        )
                                    },
                                    onCreateAndStartWebChat = {
                                        viewModel.createAndStartWebChatServer(context)
                                    },
                                    onSaveProjectFile = { projectId, relPath, content ->
                                        viewModel.saveDevProjectFile(projectId, relPath, content)
                                    },
                                    onDeleteProject = { projectId ->
                                        viewModel.deleteDevProject(projectId)
                                    },
                                    onStartLocalServer = { projectId ->
                                        viewModel.startLocalDevServer(projectId)
                                    },
                                    onStopLocalServer = {
                                        viewModel.stopLocalDevServer()
                                    },
                                    onRefreshLanUrl = {
                                        viewModel.refreshDevServerLanUrls()
                                    },
                                    onRunTermuxCommand = { cmd ->
                                        viewModel.runTermuxCommand(context, cmd)
                                    },
                                    onSyncAndRunInTermux = { projectId ->
                                        viewModel.syncAndRunProjectInTermux(context, projectId)
                                    },
                                    onClearTermuxResult = {
                                        viewModel.clearTermuxResult()
                                    },
                                    onShowBanner = { msg ->
                                        viewModel.showBannerMessage(msg)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    MinaWakeOverlay(
                        state = wakeOverlayState,
                        onOpenChat = {
                            wakeOverlayState = WakeOverlayState(visible = false)
                            navController.navigate(ChatRoute)
                        },
                        onDismiss = {
                            wakeSpeechEngine.stopSpeaking()
                            wakeOverlayState = WakeOverlayState(visible = false)
                            if (wakeWordEnabled && isForeground && !isVoiceRouteActive) {
                                wakeManager.resume()
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = statusBarTop + 62.dp)
                    )
                }
                }
            }
        }
    }
}
