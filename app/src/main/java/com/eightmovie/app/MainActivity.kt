package com.eightmovie.app

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.eightmovie.app.data.repository.EightMovieRepository
import com.eightmovie.app.ui.screens.BookmarkScreen
import com.eightmovie.app.ui.screens.CategoriesHubScreen
import com.eightmovie.app.ui.screens.CategoryScreen
import com.eightmovie.app.ui.screens.DetailScreen
import com.eightmovie.app.ui.screens.HomeScreen
import com.eightmovie.app.ui.screens.MemberScreen
import com.eightmovie.app.ui.screens.PlayerScreen
import com.eightmovie.app.ui.screens.SearchScreen
import com.eightmovie.app.ui.screens.TagsScreen
import com.eightmovie.app.ui.theme.EightMovieTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EightMovieTheme {
                EightMovieNavHost()
            }
        }
    }
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val BottomNavItems = listOf(
    BottomNavItem("home", "首頁", Icons.Default.Home),
    BottomNavItem("categories", "分類", Icons.Default.Category),
    BottomNavItem("rank", "排行", Icons.Default.Leaderboard),
    BottomNavItem("bookmarks", "追劇", Icons.Default.Bookmark),
    BottomNavItem("member", "會員", Icons.Default.Person)
)

@Composable
private fun EightMovieNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val repository = remember(context) { EightMovieRepository(context) }

    val crashPrefs = remember(context) {
        context.getSharedPreferences("eightmovie_crash", Context.MODE_PRIVATE)
    }
    var lastCrash by remember { mutableStateOf(crashPrefs.getString("last_crash", null)) }
    if (lastCrash != null) {
        AlertDialog(
            onDismissRequest = {
                crashPrefs.edit().remove("last_crash").apply()
                lastCrash = null
            },
            title = { Text("上次發生異常記錄") },
            text = {
                Text(
                    text = lastCrash.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    crashPrefs.edit().remove("last_crash").apply()
                    lastCrash = null
                }) {
                    Text("關閉")
                }
            }
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in BottomNavItems.map { it.route }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openCategory(title: String, path: String) {
        val encodedTitle = Uri.encode(title)
        val encodedPath = Uri.encode(path)
        navController.navigate("category?title=$encodedTitle&path=$encodedPath")
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    BottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(item.route) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        repository = repository,
                        onOpenSearch = { navController.navigate("search") },
                        onOpenCategory = ::openCategory,
                        onOpenCategoriesHub = { navigateToTab("categories") },
                        onOpenTags = { navController.navigate("tags") },
                        onOpenBookmarks = { navigateToTab("bookmarks") },
                        onOpenMember = { navigateToTab("member") },
                        onOpenDrama = { id -> navController.navigate("detail/$id") },
                        onPlayDrama = { id -> navController.navigate("player/$id") }
                    )
                }

                composable("categories") {
                    CategoriesHubScreen(
                        onBack = null,
                        onOpenCategory = ::openCategory
                    )
                }

                composable("rank") {
                    CategoryScreen(
                        title = "熱門排行",
                        path = "/movies/rank/",
                        repository = repository,
                        onBack = null,
                        onOpenDrama = { id -> navController.navigate("detail/$id") }
                    )
                }

                composable("tags") {
                    TagsScreen(
                        repository = repository,
                        onBack = { navController.popBackStack() },
                        onOpenTag = ::openCategory
                    )
                }

                composable("bookmarks") {
                    BookmarkScreen(
                        repository = repository,
                        onBack = null,
                        onOpenDrama = { id -> navController.navigate("detail/$id") }
                    )
                }

                composable("member") {
                    MemberScreen(
                        repository = repository,
                        onBack = null,
                        onOpenBookmarks = { navigateToTab("bookmarks") }
                    )
                }

                composable(
                    route = "category?title={title}&path={path}",
                    arguments = listOf(
                        navArgument("title") { type = NavType.StringType; defaultValue = "分類" },
                        navArgument("path") { type = NavType.StringType; defaultValue = "/movies/update/" }
                    )
                ) { entry ->
                    val title = entry.arguments?.getString("title").orEmpty()
                    val path = entry.arguments?.getString("path").orEmpty()
                    CategoryScreen(
                        title = title,
                        path = path,
                        repository = repository,
                        onBack = { navController.popBackStack() },
                        onOpenDrama = { id -> navController.navigate("detail/$id") }
                    )
                }

                composable("search") {
                    SearchScreen(
                        repository = repository,
                        onBack = { navController.popBackStack() },
                        onOpenDrama = { id -> navController.navigate("detail/$id") }
                    )
                }

                composable(
                    route = "detail/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    DetailScreen(
                        dramaId = id,
                        repository = repository,
                        onBack = { navController.popBackStack() },
                        onPlay = { playId -> navController.navigate("player/$playId") },
                        onOpenDrama = { nextId -> navController.navigate("detail/$nextId") }
                    )
                }

                composable(
                    route = "player/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    PlayerScreen(
                        dramaId = id,
                        repository = repository,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
