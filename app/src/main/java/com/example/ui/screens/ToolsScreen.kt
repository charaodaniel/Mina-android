package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MinaGlassCard
import com.example.ui.components.MinaSakuraBackdrop
import com.example.ui.components.MinaSectionBanner
import com.example.ui.components.MinaTopBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.MintOnline
import com.example.ui.theme.NightVoid
import com.example.ui.theme.SakuraPink
import com.example.viewmodel.MinaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    viewModel: MinaViewModel,
    onBack: () -> Unit
) {
    val toolOperations by viewModel.toolOperations.collectAsState()
    val characterState by viewModel.characterState.collectAsState()

    MinaSakuraBackdrop(backdropImageRes = R.drawable.mina_hero, imageAlpha = 0.08f) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                MinaTopBar(
                    title = "Ferramentas & Rollback",
                    subtitle = "Automodificações e snapshots do esqueleto",
                    onBack = onBack,
                    backTestTag = "tools_back_btn"
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                item {
                    MinaSectionBanner(
                        title = "Mina Self-Modification Log",
                        description = "Cada ajuste de roupa, expressão ou pivô do meu rig gera um snapshot para você restaurar quando quiser.",
                        characterState = characterState,
                        imageRes = R.drawable.mina_modes,
                        badgeText = "${toolOperations.size} ações"
                    )
                }

                if (toolOperations.isEmpty()) {
                    item {
                        MinaGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "Nenhuma modificação registrada ainda.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(toolOperations, key = { it.id }) { op ->
                        MinaGlassCard(highlighted = !op.isUndone) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Build, contentDescription = null, tint = SakuraPink, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = op.toolName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Badge(
                                        containerColor = if (op.isUndone) LavenderGlow.copy(alpha = 0.4f) else MintOnline
                                    ) {
                                        Text(
                                            text = if (op.isUndone) "Desfeito" else op.status,
                                            color = if (op.isUndone) Color.White else NightVoid,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Args: ${op.argumentsJson}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = op.resultJson,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                if (!op.isUndone && op.beforeSnapshotJson.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.undoOperation(op) },
                                            modifier = Modifier.testTag("undo_op_${op.id}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Restaurar Snapshot")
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
}
