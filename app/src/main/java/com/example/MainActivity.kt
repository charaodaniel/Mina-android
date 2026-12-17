package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.util.configureAppCheck
import com.example.viewmodel.MinaViewModel

class MainActivity : ComponentActivity() {
    private val minaViewModel: MinaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                viewModel = minaViewModel,
                                onNavigateChat = { navController.navigate("chat") },
                                onNavigateStudio = { tab -> navController.navigate("studio/$tab") },
                                onNavigateModels = { navController.navigate("models") },
                                onNavigateMemory = { navController.navigate("memory") },
                                onNavigateConfig = { navController.navigate("config") },
                                onNavigateWardrobe = { navController.navigate("wardrobe") }
                            )
                        }
                        composable("chat") {
                            ChatScreen(
                                viewModel = minaViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenStudio = { navController.navigate("studio/0") }
                            )
                        }
                        composable(
                            route = "studio/{tab}",
                            arguments = listOf(navArgument("tab") { type = NavType.IntType })
                        ) { backStackEntry ->
                            val tab = backStackEntry.arguments?.getInt("tab") ?: 0
                            StudioScreen(
                                viewModel = minaViewModel,
                                initialTab = tab,
                                onBack = { navController.popBackStack() },
                                onNavigateChat = { navController.navigate("chat") }
                            )
                        }
                        composable("models") {
                            ModelManagerScreen(
                                viewModel = minaViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("memory") {
                            MemoryScreen(
                                viewModel = minaViewModel,
                                onBack = { navController.popBackStack() },
                                onNavigateHome = { navController.navigate("home") { popUpTo("home") { inclusive = true } } },
                                onNavigateChat = { navController.navigate("chat") },
                                onNavigateConfig = { navController.navigate("config") }
                            )
                        }
                        composable("config") {
                            ConfigScreen(
                                viewModel = minaViewModel,
                                onBack = { navController.popBackStack() },
                                onNavigateHome = { navController.navigate("home") { popUpTo("home") { inclusive = true } } },
                                onNavigateChat = { navController.navigate("chat") },
                                onNavigateMemory = { navController.navigate("memory") }
                            )
                        }
                        composable("personagem") {
                            PersonagemScreen(
                                viewModel = minaViewModel,
                                initialSubScreen = 0,
                                onBack = { navController.popBackStack() },
                                onNavigateHome = { navController.navigate("home") { popUpTo("home") { inclusive = true } } },
                                onNavigateChat = { navController.navigate("chat") },
                                onNavigateMemory = { navController.navigate("memory") },
                                onNavigateConfig = { navController.navigate("config") }
                            )
                        }
                        composable("wardrobe") {
                            PersonagemScreen(
                                viewModel = minaViewModel,
                                initialSubScreen = 1,
                                onBack = { navController.popBackStack() },
                                onNavigateHome = { navController.navigate("home") { popUpTo("home") { inclusive = true } } },
                                onNavigateChat = { navController.navigate("chat") },
                                onNavigateMemory = { navController.navigate("memory") },
                                onNavigateConfig = { navController.navigate("config") }
                            )
                        }
                        composable("tools") {
                            ToolsScreen(
                                viewModel = minaViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
