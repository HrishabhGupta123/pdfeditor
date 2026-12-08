package com.propdf.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.propdf.editor.ui.home.HomeScreen
import com.propdf.editor.ui.organizer.PageOrganizerScreen
import com.propdf.editor.ui.settings.SettingsScreen
import com.propdf.editor.ui.theme.ProPdfTheme
import com.propdf.editor.ui.tools.ToolsScreen
import com.propdf.editor.ui.viewer.PdfViewerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#1A1A1A"))
        )
        val container = (application as ProPdfApp).container
        val incomingUri: Uri? = if (intent?.action == Intent.ACTION_VIEW) intent.data else null

        setContent {
            val themeMode by container.settingsStore.themeMode.collectAsState()
            val navController = rememberNavController()
            var handledInitialUri by remember { mutableStateOf(false) }

            LaunchedEffect(incomingUri) {
                if (incomingUri != null && !handledInitialUri) {
                    handledInitialUri = true
                    container.fileRepository.importUriToWorkspace(incomingUri)
                        .onSuccess { entity ->
                            navController.navigate("viewer/${Uri.encode(entity.filePath)}")
                        }
                }
            }

            ProPdfTheme(themeMode = themeMode) {
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            fileRepository = container.fileRepository,
                            onOpenPdf = { path ->
                                navController.navigate("viewer/${Uri.encode(path)}")
                            },
                            onOpenTools = { tab ->
                                val route = if (tab != null) "tools?tab=$tab" else "tools"
                                navController.navigate(route)
                            },
                            onOpenSettings = {
                                navController.navigate("settings")
                            }
                        )
                    }

                    composable(
                        route = "viewer/{filePath}",
                        arguments = listOf(navArgument("filePath") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val path = Uri.decode(backStackEntry.arguments?.getString("filePath").orEmpty())
                        PdfViewerScreen(
                            filePath = path,
                            fileRepository = container.fileRepository,
                            onBack = { navController.popBackStack() },
                            onOpenOrganizer = { p ->
                                navController.navigate("organizer/${Uri.encode(p)}")
                            }
                        )
                    }

                    composable(
                        route = "organizer/{filePath}",
                        arguments = listOf(navArgument("filePath") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val path = Uri.decode(backStackEntry.arguments?.getString("filePath").orEmpty())
                        PageOrganizerScreen(
                            filePath = path,
                            pdfEngine = container.pdfEngine,
                            fileRepository = container.fileRepository,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = "tools?tab={tab}",
                        arguments = listOf(navArgument("tab") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        })
                    ) { backStackEntry ->
                        val initialTab = backStackEntry.arguments?.getString("tab")
                        ToolsScreen(
                            initialSection = initialTab,
                            container = container,
                            onOpenPdf = { path ->
                                navController.navigate("viewer/${Uri.encode(path)}")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            settingsStore = container.settingsStore,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
