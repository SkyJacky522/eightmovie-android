package com.eightmovie.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class CategoryEntry(val title: String, val subtitle: String, val path: String)

private val AllCategories = listOf(
    CategoryEntry("最新更新", "每日同步最新上架短劇", "/movies/update/"),
    CategoryEntry("熱門排行", "全站人氣熱播短劇榜單", "/movies/rank/"),
    CategoryEntry("穿越古代", "宮廷權謀、穿越重生古風劇", "/movies/1/"),
    CategoryEntry("都市情愛", "甜寵虐戀、豪門總裁現代劇", "/movies/4/"),
    CategoryEntry("復仇爽劇", "逆襲打臉、強勢歸來爽劇", "/movies/5/"),
    CategoryEntry("玄幻武俠", "修仙神話、江湖熱血武俠", "/movies/2/"),
    CategoryEntry("奇幻懸疑", "腦洞反轉、燒腦懸疑短劇", "/movies/3/"),
    CategoryEntry("其他短劇", "海外精品與多元題材短劇", "/movies/6/")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesHubScreen(
    onBack: (() -> Unit)? = null,
    onOpenCategory: (title: String, path: String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("短劇分類") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(AllCategories, key = { it.path }) { cat ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategory(cat.title, cat.path) }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = cat.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = cat.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
