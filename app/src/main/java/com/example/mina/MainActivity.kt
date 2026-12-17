package com.example.mina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.mina.data.LocalMinaStore
import com.example.mina.data.MinaAiService
import com.example.mina.data.MinaRepository
import com.example.mina.data.UserProfile
import com.example.mina.firebase.configureAppCheck
import com.example.mina.ui.MinaViewModel
import com.example.mina.ui.UiState
import com.example.mina.ui.screens.AiModelsScreen
import com.example.mina.ui.screens.CharacterScreen
import com.example.mina.ui.screens.ChatScreen
import com.example.mina.ui.screens.HomeScreen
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
@Serializable data object WardrobeRoute
@Serializable data object PersonalityRoute
@Serializable data object AiModelsRoute
@Serializable data object VirtualRoomRoute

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
                                currentUserId = currentUser?.uid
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
    val chatImagePaths by viewModel.chatImagePaths.collectAsStateWithLifecycle()
    val uploadedImages by viewModel.uploadedImages.collectAsStateWithLifecycle()
    val clonedRepoName by viewModel.clonedRepoName.collectAsStateWithLifecycle()
    val clonedAtLabel by viewModel.clonedAtLabel.collectAsStateWithLifecycle()
    val clonedArtifacts by viewModel.clonedArtifacts.collectAsStateWithLifecycle()
    val cloneState by viewModel.cloneState.collectAsStateWithLifecycle()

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
                                    onStartChat = { navController.navigate(ChatRoute) },
                                    onOpenVoiceChat = { navController.navigate(VoiceChatRoute) },
                                    onOpenCharacter = { navController.navigate(CharacterRoute) },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onOpenPersonality = { navController.navigate(PersonalityRoute) },
                                    onOpenMemories = { navController.navigate(MemoriesRoute) },
                                    onOpenAiModels = { navController.navigate(AiModelsRoute) },
                                    onOpenSettings = { navController.navigate(SettingsRoute) },
                                    onOpenRoom = { navController.navigate(VirtualRoomRoute) },
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() }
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
                                    onSendMessage = { text, bmp, path ->
                                        viewModel.sendMessage(
                                            rawText = text,
                                            attachedImage = bmp,
                                            attachedImagePath = path,
                                            context = chatContext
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
                                    onSendVoiceMessage = { spoken, bmp, onReply ->
                                        viewModel.sendMessage(
                                            rawText = spoken,
                                            attachedImage = bmp,
                                            context = voiceContext,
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
                                    onApplyAppearance = { outfitId, occasion, expression ->
                                        viewModel.saveAppearance(outfitId, occasion, expression)
                                    },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<WardrobeRoute> {
                                WardrobeScreen(
                                    profile = activeProfile,
                                    customOutfitPath = customOutfitPath,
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
                                    onMinaAutonomousChoose = { viewModel.minaAutonomousChooseAppearance() },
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
                                    onSaveAiModel = { modelId, economic ->
                                        viewModel.saveAiModel(modelId, economic)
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
                                    onOpenPersonality = { navController.navigate(PersonalityRoute) },
                                    onOpenAiModels = { navController.navigate(AiModelsRoute) },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onUploadImage = { uri -> viewModel.uploadGalleryImage(context, uri) },
                                    onUseImageAsMina = { path -> viewModel.useGalleryImageAsMina(path) },
                                    onSendImageToChat = { path ->
                                        viewModel.sendGalleryImageToChat(path)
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
                                    roomState = roomState,
                                    onAction = { action -> viewModel.triggerRoomAction(action) },
                                    onOpenWardrobe = { navController.navigate(WardrobeRoute) },
                                    onOpenChat = { navController.navigate(ChatRoute) },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
