package com.eightmovie.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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

@Composable
private fun EightMovieNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val repository = remember(context) { EightMovieRepository(context) }

    fun openCategory(title: String, path: String) {
        val encodedTitle = Uri.encode(title)
        val encodedPath = Uri.encode(path)
        navController.navigate("category?title=$encodedTitle&path=$encodedPath")
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                repository = repository,
                onOpenSearch = { navController.navigate("search") },
                onOpenCategory = ::openCategory,
                onOpenCategoriesHub = { navController.navigate("categories") },
                onOpenTags = { navController.navigate("tags") },
                onOpenBookmarks = { navController.navigate("bookmarks") },
                onOpenMember = { navController.navigate("member") },
                onOpenDrama = { id -> navController.navigate("detail/$id") },
                onPlayDrama = { id -> navController.navigate("player/$id") }
            )
        }

        composable("categories") {
            CategoriesHubScreen(
                onBack = { navController.popBackStack() },
                onOpenCategory = ::openCategory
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
                onBack = { navController.popBackStack() },
                onOpenDrama = { id -> navController.navigate("detail/$id") }
            )
        }

        composable("member") {
            MemberScreen(
                repository = repository,
                onBack = { navController.popBackStack() },
                onOpenBookmarks = { navController.navigate("bookmarks") }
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
