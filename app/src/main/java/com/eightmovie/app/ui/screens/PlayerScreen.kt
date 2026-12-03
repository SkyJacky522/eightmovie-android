package com.eightmovie.app.ui.screens

import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.eightmovie.app.R
import com.eightmovie.app.data.model.EpisodeItem
import com.eightmovie.app.data.model.PlayData
import com.eightmovie.app.data.network.EightMovieClient
import com.eightmovie.app.data.repository.EightMovieRepository
import com.eightmovie.app.ui.components.ErrorView
import com.eightmovie.app.ui.components.LoadingView
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    dramaId: String,
    repository: EightMovieRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var playData by remember(dramaId) { mutableStateOf<PlayData?>(null) }
    var currentIndex by remember(dramaId) { mutableIntStateOf(0) }
    var isLoading by remember(dramaId) { mutableStateOf(true) }
    var errorMessage by remember(dramaId) { mutableStateOf<String?>(null) }
    var showEpisodeSheet by remember { mutableStateOf(false) }
    var isPlayerReleased by remember(dramaId) { mutableStateOf(false) }
    var attachedPlayerView by remember { mutableStateOf<PlayerView?>(null) }

    fun load() {
        scope.launch {
            isLoading = true
            errorMessage = null
            runCatching { repository.getPlayData(dramaId) }
                .onSuccess { playData = it }
                .onFailure { errorMessage = it.localizedMessage ?: "載入播放清單失敗" }
            isLoading = false
        }
    }

    LaunchedEffect(dramaId) { load() }

    val exoPlayer = remember(dramaId) {
        val okHttpFactory = OkHttpDataSource.Factory(EightMovieClient.httpClient)
        ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(okHttpFactory))
            .build()
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val playerListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !isPlayerReleased) {
                    val total = playData?.episodes?.size ?: 0
                    if (currentIndex + 1 < total) {
                        currentIndex++
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorMessage = "播放錯誤：${error.errorCodeName}"
            }
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (!isPlayerReleased && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)) {
                exoPlayer.pause()
            }
        }

        exoPlayer.addListener(playerListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            isPlayerReleased = true
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(playerListener)
            attachedPlayerView?.player = null
            attachedPlayerView = null
            runCatching {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                exoPlayer.release()
            }
        }
    }

    val episodes = playData?.episodes.orEmpty()
    val currentEpisode: EpisodeItem? = episodes.getOrNull(currentIndex)

    LaunchedEffect(currentEpisode, isPlayerReleased) {
        if (isPlayerReleased) return@LaunchedEffect
        val ep = currentEpisode ?: return@LaunchedEffect
        runCatching {
            val subtitleConfigs = ep.subtitles.map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.src))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(sub.lang.ifBlank { "zh" })
                    .setLabel(sub.label)
                    .setSelectionFlags(if (sub.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
            val mediaItem = MediaItem.Builder()
                .setUri(ep.videoUrl)
                .setSubtitleConfigurations(subtitleConfigs)
                .build()
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }.onFailure {
            errorMessage = it.localizedMessage ?: "無法準備影片播放"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            isLoading -> LoadingView()
            errorMessage != null -> ErrorView(
                message = errorMessage.orEmpty(),
                onRetry = ::load
            )
            episodes.isEmpty() -> ErrorView(
                message = "此短劇暫無可播放的集數",
                onRetry = ::load
            )
            else -> {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(
                            R.layout.view_player_texture,
                            null,
                            false
                        ) as PlayerView).apply {
                            keepScreenOn = true
                            player = exoPlayer
                            attachedPlayerView = this
                        }
                    },
                    update = { view ->
                        if (!isPlayerReleased && view.player !== exoPlayer) {
                            view.player = exoPlayer
                            attachedPlayerView = view
                        }
                    },
                    onReset = { view ->
                        view.player = null
                    },
                    onRelease = { view ->
                        view.keepScreenOn = false
                        view.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Top overlay bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = {
                    attachedPlayerView?.player = null
                    runCatching { exoPlayer.pause() }
                    onBack()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White
                    )
                }
                Column {
                    Text(
                        text = playData?.name.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (currentEpisode != null) {
                        Text(
                            text = "第 ${currentEpisode.episodeNumber} 集 / 共 ${episodes.size} 集",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (episodes.isNotEmpty()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clickable { showEpisodeSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = "選集",
                            tint = Color.White
                        )
                        Text(
                            text = "選集",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (showEpisodeSheet) {
            ModalBottomSheet(
                onDismissRequest = { showEpisodeSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "選擇集數（共 ${episodes.size} 集）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(episodes) { index, ep ->
                            val selected = index == currentIndex
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable {
                                    currentIndex = index
                                    showEpisodeSheet = false
                                }
                            ) {
                                Text(
                                    text = ep.title,
                                    textAlign = TextAlign.Center,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
