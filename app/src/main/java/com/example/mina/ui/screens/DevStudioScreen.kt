package com.example.mina.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mina.data.DevProjectRecord
import com.example.mina.data.DevServerStatus
import com.example.mina.data.DevStack
import com.example.mina.data.MinaDevWorkspace
import com.example.mina.data.TermuxBridge
import com.example.mina.data.TermuxDispatchResult
import com.example.mina.data.UserProfile
import com.example.mina.ui.components.CreateDevProjectDialog
import com.example.mina.ui.components.DevFileEditorDialog
import com.example.mina.ui.components.LocalWebViewPreviewDialog
import com.example.mina.ui.theme.MinaDangerRed
import com.example.mina.ui.theme.MinaOnlineGreen
import com.example.mina.ui.theme.MinaSakuraPink
import com.example.mina.ui.theme.MinaVioletDeep
import com.example.mina.ui.theme.MinaVioletPrimary

@Composable
fun DevStudioScreen(
    profile: UserProfile,
    devProjects: List<DevProjectRecord>,
    serverStatus: DevServerStatus,
    lastTermuxResult: TermuxDispatchResult?,
    onCreateProject: (name: String, stack: DevStack, port: Int, autoStart: Boolean) -> Unit,
    onCreateAndStartWebChat: () -> Unit,
    onSaveProjectFile: (projectId: String, relativePath: String, content: String) -> Unit,
    onDeleteProject: (projectId: String) -> Unit,
    onStartLocalServer: (projectId: String) -> Unit,
    onStopLocalServer: () -> Unit,
    onRefreshLanUrl: () -> Unit = {},
    onRunTermuxCommand: (String) -> Unit,
    onSyncAndRunInTermux: (projectId: String) -> Unit,
    onClearTermuxResult: () -> Unit,
    onShowBanner: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val termuxInstalled = remember(context) { TermuxBridge.isTermuxInstalled(context) }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var shellCommand by remember { mutableStateOf("python3 --version && node -v") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createDefaultStack by remember { mutableStateOf(DevStack.WEB_STATIC) }
    var showWebViewPreview by remember { mutableStateOf(false) }
    var editingFileTarget by remember { mutableStateOf<Pair<DevProjectRecord, String>?>(null) }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush),
        contentPadding = PaddingValues(
            top = topInset + 8.dp,
            bottom = bottomInset + 28.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("dev_studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column {
                        Text(
                            text = "Estúdio Dev & Termux",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Projetos HTML/CSS/JS, Python, Node & Web Chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MinaSakuraPink
                        )
                    }
                }
            }
        }

        // 1. Termux Connection Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (termuxInstalled) MinaOnlineGreen.copy(alpha = 0.5f) else MinaSakuraPink.copy(alpha = 0.4f),
                        RoundedCornerShape(20.dp)
                    )
                    .testTag("dev_termux_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = if (termuxInstalled) MinaOnlineGreen else MinaSakuraPink,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Conexão com Termux",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (termuxInstalled) MinaOnlineGreen else MinaSakuraPink)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (termuxInstalled) "Termux instalado no aparelho" else "Termux não detectado (use F-Droid ou servidor embutido)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (termuxInstalled) MinaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (termuxInstalled) {
                                    if (!TermuxBridge.openTermuxApp(context)) {
                                        onShowBanner("Não foi possível abrir o Termux.")
                                    }
                                } else {
                                    TermuxBridge.openTermuxInstallPage(context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MinaVioletDeep),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dev_open_termux_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (termuxInstalled) "Abrir Termux" else "Instalar Termux",
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                TermuxBridge.copyToClipboard(
                                    context,
                                    "allow-external-apps",
                                    TermuxBridge.ENABLE_EXTERNAL_APPS_CMD
                                )
                                onShowBanner("Comando 'allow-external-apps' copiado! Cole no Termux uma vez ♡")
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dev_copy_external_apps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Liberar API", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { onRunTermuxCommand(TermuxBridge.INSTALL_TOOLCHAIN_CMD) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dev_install_toolchain_button")
                    ) {
                        Text("Instalar Python, Node.js e Git no Termux")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = shellCommand,
                            onValueChange = { shellCommand = it },
                            singleLine = true,
                            label = { Text("Comando shell para o Termux") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dev_termux_command_input")
                        )
                        Button(
                            onClick = { onRunTermuxCommand(shellCommand) },
                            enabled = shellCommand.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = MinaVioletPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dev_termux_run_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Executar comando no Termux",
                                tint = Color.White
                            )
                        }
                    }

                    if (lastTermuxResult != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = lastTermuxResult.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearTermuxResult) {
                                    Text("OK")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Local Web Server & Web Chat Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (serverStatus.isRunning) MinaOnlineGreen.copy(alpha = 0.65f) else MinaVioletPrimary.copy(alpha = 0.45f),
                        RoundedCornerShape(20.dp)
                    )
                    .testTag("dev_local_server_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = if (serverStatus.isRunning) MinaOnlineGreen else MinaSakuraPink,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Servidor Web Local",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (serverStatus.isRunning) {
                                        "Ativo: ${serverStatus.projectName} • ${serverStatus.url}"
                                    } else {
                                        "Parado • pronto para rodar HTML, JS e Chat Web"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (serverStatus.isRunning) MinaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onCreateAndStartWebChat,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MinaVioletDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dev_start_web_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = null,
                            tint = MinaSakuraPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Criar & Subir Chat Web Local da Mina", color = Color.White)
                    }

                    if (serverStatus.isRunning) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MinaOnlineGreen.copy(alpha = 0.45f),
                                    RoundedCornerShape(14.dp)
                                )
                                .testTag("dev_lan_url_box")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Acesso na Mesma Rede (Wi-Fi / LAN)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MinaOnlineGreen
                                        )
                                        Text(
                                            text = if (serverStatus.primaryLanUrl.isNotBlank()) {
                                                serverStatus.primaryLanUrl
                                            } else {
                                                "Conecte ao Wi-Fi para liberar acesso a outros dispositivos"
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (serverStatus.lanUrls.size > 1) {
                                            Text(
                                                text = "Outros IPs: ${serverStatus.lanUrls.drop(1).joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onRefreshLanUrl,
                                        modifier = Modifier.testTag("dev_refresh_lan_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Atualizar IP da rede",
                                            tint = MinaSakuraPink
                                        )
                                    }
                                }

                                val shareableUrl = serverStatus.primaryLanUrl.ifBlank { serverStatus.url }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            TermuxBridge.copyToClipboard(context, "URL Rede Mina", shareableUrl)
                                            onShowBanner("Link copiado: $shareableUrl ♡")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("dev_copy_lan_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            tint = MinaSakuraPink,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copiar Link", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Acesse o servidor local da Mina (${serverStatus.projectName}) na mesma rede: $shareableUrl"
                                                )
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            runCatching {
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Compartilhar link da rede").apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("dev_share_lan_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = null,
                                            tint = MinaSakuraPink,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Compartilhar", maxLines = 1)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showWebViewPreview = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MinaVioletPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_preview_webview_button")
                            ) {
                                Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abrir Preview", color = Color.White, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(serverStatus.url)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_open_browser_button")
                            ) {
                                Icon(imageVector = Icons.Default.OpenInBrowser, contentDescription = null, tint = MinaSakuraPink, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Navegador", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onStopLocalServer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("dev_stop_server_button")
                            ) {
                                Icon(imageVector = Icons.Default.Stop, contentDescription = "Parar servidor", tint = MinaDangerRed)
                            }
                        }
                    }

                    if (serverStatus.logs.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0D0518),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                serverStatus.logs.takeLast(5).forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = Color(0xFFA8F0C6),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Projects Header & Stack Shortcuts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Projetos Organizados (${devProjects.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Button(
                    onClick = {
                        createDefaultStack = DevStack.WEB_STATIC
                        showCreateDialog = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MinaVioletPrimary),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dev_new_project_button")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Novo Projeto", color = Color.White)
                }
            }
        }

        if (devProjects.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Nenhum projeto criado ainda",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Crie um projeto HTML/CSS/JS, Python, Node.js ou peça no chat: \"Mina, cria um chat web local para mim\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(devProjects, key = { it.id }) { project ->
                val isServingThis = serverStatus.isRunning && serverStatus.projectId == project.id
                DevProjectCard(
                    project = project,
                    isServingThis = isServingThis,
                    onStartLocal = { onStartLocalServer(project.id) },
                    onStopLocal = onStopLocalServer,
                    onSyncTermux = { onSyncAndRunInTermux(project.id) },
                    onDelete = { onDeleteProject(project.id) },
                    onOpenFile = { relPath -> editingFileTarget = project to relPath }
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateDevProjectDialog(
            initialStack = createDefaultStack,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, stack, port, autoStart ->
                showCreateDialog = false
                onCreateProject(name, stack, port, autoStart)
            }
        )
    }

    editingFileTarget?.let { (project, relPath) ->
        val content = remember(project.id, relPath) {
            MinaDevWorkspace.readSingleFile(project, relPath)
        }
        DevFileEditorDialog(
            project = project,
            relativePath = relPath,
            initialContent = content,
            onSave = { updatedContent ->
                onSaveProjectFile(project.id, relPath, updatedContent)
                editingFileTarget = null
            },
            onDismiss = { editingFileTarget = null }
        )
    }

    if (showWebViewPreview && serverStatus.isRunning) {
        LocalWebViewPreviewDialog(
            url = serverStatus.url,
            projectName = serverStatus.projectName,
            onDismiss = { showWebViewPreview = false }
        )
    }
}

@Composable
private fun DevProjectCard(
    project: DevProjectRecord,
    isServingThis: Boolean,
    onStartLocal: () -> Unit,
    onStopLocal: () -> Unit,
    onSyncTermux: () -> Unit,
    onDelete: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isServingThis) MinaOnlineGreen.copy(alpha = 0.6f) else MinaVioletPrimary.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
            .testTag("dev_project_card_${project.slug}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${project.stack.label} • Porta ${project.port} • ${project.createdAtLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isServingThis) MinaOnlineGreen else MinaSakuraPink
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("dev_project_delete_${project.slug}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remover ${project.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Termux: ~/mina-projects/${project.slug}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(project.files, key = { it.relativePath }) { file ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MinaVioletPrimary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .clickable { onOpenFile(file.relativePath) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = MinaSakuraPink,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = file.relativePath,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = if (isServingThis) onStopLocal else onStartLocal,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isServingThis) MinaDangerRed.copy(alpha = 0.85f) else MinaVioletDeep
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dev_project_local_toggle_${project.slug}")
                ) {
                    Icon(
                        imageVector = if (isServingThis) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isServingThis) "Parar Local" else "Subir Local",
                        color = Color.White,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onSyncTermux,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dev_project_termux_${project.slug}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = MinaSakuraPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("No Termux", maxLines = 1)
                }
            }
        }
    }
}
