package com.example.manoj

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.manoj.ui.screens.*
import com.example.manoj.ui.theme.*
import com.example.manoj.viewmodel.LibraryViewModel

/**
 * The main activity and entry point of the Manoj Library application.
 *
 * This activity initializes the UI using Jetpack Compose, enables edge-to-edge display,
 * and sets the content to the [MainApp] composable within the [ManojTheme].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ManojTheme(dynamicColor = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainApp()
                }
            }
        }
    }
}

/**
 * Sealed class representing the different navigation destinations (screens) in the application.
 *
 * Each [Screen] contains a navigation route, a string resource for its label,
 * an icon for the navigation bar, and a theme-specific color.
 *
 * @property route The string identifier used for navigation.
 * @property labelResId The resource ID for the screen's title string.
 * @property icon The [ImageVector] displayed in the navigation bar.
 * @property color The primary color associated with the screen's theme.
 */
sealed class Screen(val route: String, val labelResId: Int, val icon: ImageVector, val color: Color) {
    object Home : Screen("home", R.string.nav_books, Icons.Default.Home, IconHome)
    object Scan : Screen("scan", R.string.nav_scan, Icons.Default.QrCodeScanner, IconScan)
    object History : Screen("history", R.string.nav_history, Icons.Default.DateRange, IconHistory)
    object Students : Screen("students", R.string.nav_students, Icons.Default.Person, IconStudents)
    object Leaderboard : Screen("leaderboard", R.string.nav_ranking, Icons.AutoMirrored.Filled.List, IconLeaderboard)
}

/**
 * The root Composable function that defines the main UI structure and navigation of the app.
 *
 * It manages the navigation controller, a [LibraryViewModel], and handles the overall layout
 * using a [Scaffold] with a conditional [NavigationBar].
 */
@Composable
fun MainApp() {
    val navController = rememberNavController()
    val viewModel: LibraryViewModel = viewModel()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val items = listOf(
        Screen.Home,
        Screen.Scan,
        Screen.History,
        Screen.Students,
        Screen.Leaderboard
    )

    // Hide bottom bar on auth, add_book, and book_detail screens
    val showBottomBar = items.any { it.route == currentDestination?.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    tonalElevation = 0.dp,
                    containerColor = Color.Transparent
                ) {
                    items.forEach { screen ->
                        val isSelected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                        NavigationBarItem(
                            icon = { 
                                val iconColor = if (isSelected) Color.White else screen.color
                                Box(
                                    modifier = Modifier
                                        .size(if (isSelected) 40.dp else 24.dp)
                                        .background(
                                            color = if (isSelected) screen.color else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = screen.icon, 
                                        contentDescription = null,
                                        tint = iconColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            },
                            label = { 
                                Text(
                                    stringResource(screen.labelResId),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) screen.color else screen.color.copy(alpha = 0.7f),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                ) 
                            },
                            selected = isSelected,
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = screen.color,
                                indicatorColor = Color.Transparent, // We use our custom Box background
                                unselectedIconColor = screen.color,
                                unselectedTextColor = screen.color.copy(alpha = 0.7f)
                            ),
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "auth",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("auth") { AuthScreen(viewModel, navController) }
            composable("welcome") { WelcomeScreen(navController) }
            composable(Screen.Home.route) { HomeScreen(viewModel, navController) }
            composable(Screen.Scan.route) { ScannerScreen(viewModel, navController) }
            composable(Screen.History.route) { HistoryScreen(viewModel) }
            composable(Screen.Students.route) { StudentScreen(viewModel) }
            composable(Screen.Leaderboard.route) { LeaderboardScreen(viewModel) }
            composable("add_book") { AddBookScreen(viewModel, navController) }
            composable(
                route = "book_detail/{bookId}",
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { backStackEntry ->
                val bookId = backStackEntry.arguments?.getLong("bookId") ?: 0L
                BookDetailScreen(bookId, viewModel, navController)
            }
        }
    }
}
