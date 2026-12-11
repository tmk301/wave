/*
 * Copyright (C) 2026 Wave Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens.wave

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.wave.WaveApiClient
import `in`.melo.data.wave.movies.WaveMovieRepository
import `in`.melo.data.wave.whisper.ActiveSubtitleCue
import `in`.melo.data.wave.whisper.MovieSubtitleMode
import `in`.melo.data.wave.whisper.WaveAudioChunkExtractor
import `in`.melo.data.wave.whisper.WaveSubtitleStore
import `in`.melo.data.wave.whisper.WaveWhisperClient
import `in`.melo.data.wave.whisper.WhisperLrcFormatter
import `in`.melo.data.wave.whisper.WhisperResult
import `in`.melo.data.wave.whisper.WhisperSegment
import `in`.melo.data.wave.whisper.whisperErrorMessageRes
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.delay
import java.io.File

private val PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Isolated Media3 video player for Wave open movies (never touches MeloMediaSourceFactory).
 * Automatically pauses background music on launch, prefers downloaded offline file, and saves
 * resume position periodically and on exit.
 */
@OptIn(UnstableApi::class)
@Composable
fun MoviePlayerScreen(
    model: MeloModel,
    navController: NavHostController,
    movieId: String,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val repo = remember(context) { WaveMovieRepository.get(context) }
    val movies by repo.movies.collectAsStateWithLifecycle()
    val downloadsMap by repo.downloads.collectAsStateWithLifecycle()
    val movie = remember(movies, movieId) { movies.firstOrNull { it.id == movieId } ?: repo.findById(movieId) }

    if (movie == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Button(onClick = { navController.popBackStack() }) {
                Text(stringResource(R.string.wave_back))
            }
        }
        return
    }

    var playbackError by remember { mutableStateOf<String?>(null) }
    var isBuffering by remember { mutableStateOf(true) }
    var controllerVisible by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(1) } // 1.0x
    var showSubtitleSheet by remember { mutableStateOf(false) }
    val settings by SettingsStore.get(context).settings.collectAsStateWithLifecycle()
    val subtitleMode = remember(settings.aiMovieSubtitleMode) {
        MovieSubtitleMode.fromStorageKey(settings.aiMovieSubtitleMode)
    }
    val subtitleStore = remember(context) { WaveSubtitleStore.get(context) }
    var subtitleChunks by remember(movieId) {
        mutableStateOf(subtitleStore.readAllChunks(movieId))
    }
    var currentChunkIndex by remember(movieId) { mutableIntStateOf(0) }
    var activeSubtitleCue by remember(movieId) { mutableStateOf<ActiveSubtitleCue?>(null) }
    var subtitleLoading by remember(movieId) { mutableStateOf(false) }
    var subtitleError by remember(movieId) { mutableStateOf<String?>(null) }
    val subtitleRateLimitMsg = stringResource(R.string.wave_whisper_error_rate_limit)
    val subtitleOfflineMsg = stringResource(R.string.wave_whisper_error_offline)
    val subtitleGenericErrorMsg = stringResource(R.string.wave_whisper_error_generic)
    val localFile = remember(movieId, downloadsMap) { repo.completedFileFor(movieId) }
    val savedProgress = remember(movieId) { repo.store.getProgress(movieId) }

    // Pause background music so movie audio owns the focus cleanly.
    LaunchedEffect(Unit) {
        model.player.pause()
    }

    val exoPlayer = remember(context, movieId, localFile) {
        val okHttpFactory = OkHttpDataSource.Factory(WaveApiClient.movieStreamHttp)
            .setUserAgent("WaveApp/${`in`.melo.BuildConfig.VERSION_NAME}")
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build().apply {
                val uri = if (localFile != null) Uri.fromFile(localFile) else Uri.parse(movie.streamUrl)
                setMediaItem(MediaItem.fromUri(uri))
                if (savedProgress != null && savedProgress.isResumable) {
                    seekTo(savedProgress.positionMs)
                }
                prepare()
                playWhenReady = true
            }
    }

    fun persistProgress() {
        val duration = exoPlayer.duration.takeIf { it > 0L } ?: (movie.durationSec * 1000L)
        val position = exoPlayer.currentPosition.coerceAtLeast(0L)
        if (duration > 0L) {
            repo.saveProgress(movie.id, position, duration)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "error"
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                } else if (playbackState == Player.STATE_ENDED) {
                    persistProgress()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            persistProgress()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        persistProgress()
        exoPlayer.pause()
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(5_000L)
            if (exoPlayer.isPlaying) persistProgress()
        }
    }

    LaunchedEffect(isFullscreen) {
        activity?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(speedIndex) {
        exoPlayer.playbackParameters = PlaybackParameters(PLAYBACK_SPEEDS[speedIndex])
    }

    // Sync active Whisper subtitle cue with ExoPlayer playback position without rebuilding MediaItem.
    LaunchedEffect(exoPlayer, subtitleMode, subtitleChunks) {
        if (subtitleMode == MovieSubtitleMode.OFF) {
            activeSubtitleCue = null
            subtitleLoading = false
            subtitleError = null
            return@LaunchedEffect
        }
        while (true) {
            val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val idx = (posMs / WhisperLrcFormatter.MOVIE_CHUNK_DURATION_MS).toInt()
            if (idx != currentChunkIndex) currentChunkIndex = idx
            val candidateSegments = (subtitleChunks[idx].orEmpty() + subtitleChunks[idx - 1].orEmpty())
            activeSubtitleCue = WhisperLrcFormatter.findActiveCue(candidateSegments, posMs, subtitleMode)
            delay(150L)
        }
    }

    // Rolling 45s audio-only chunk transcription: prioritize current chunk N, then prefetch chunk N + 1.
    LaunchedEffect(movie.id, localFile, subtitleMode, currentChunkIndex) {
        if (subtitleMode == MovieSubtitleMode.OFF) return@LaunchedEffect
        val sourcePathOrUrl = localFile?.absolutePath ?: movie.streamUrl
        val needVi = subtitleMode.needsVietnameseTranslation
        val durationMs = exoPlayer.duration.takeIf { it > 0L } ?: (movie.durationSec * 1000L)
        val maxChunk = if (durationMs > 0L) {
            ((durationMs - 1L) / WhisperLrcFormatter.MOVIE_CHUNK_DURATION_MS).toInt().coerceAtLeast(0)
        } else {
            currentChunkIndex + 1
        }

        suspend fun ensureChunk(idx: Int, showSpinner: Boolean): Boolean {
            if (idx < 0 || idx > maxChunk) return true
            if (subtitleStore.hasChunkSatisfying(movie.id, idx, needVi)) {
                subtitleChunks = subtitleStore.readAllChunks(movie.id)
                return true
            }
            if (showSpinner) {
                subtitleLoading = true
                subtitleError = null
            }
            val tmpFile = File(context.cacheDir, "whisper/movie_${movie.id}_${idx}_${System.nanoTime()}.m4a")
            return try {
                val startMs = idx * WhisperLrcFormatter.MOVIE_CHUNK_DURATION_MS
                val extracted = WaveAudioChunkExtractor.extractMovieAudioChunk(
                    sourceUrlOrPath = sourcePathOrUrl,
                    startMs = startMs,
                    durationMs = WhisperLrcFormatter.MOVIE_CHUNK_DURATION_MS,
                    outFile = tmpFile,
                )
                if (!extracted) {
                    // A streamed movie cannot be read without a network either: say so rather than a generic error.
                    if (showSpinner) {
                        subtitleError = if (NetworkMonitor.online.value) subtitleGenericErrorMsg else subtitleOfflineMsg
                    }
                    false
                } else {
                    when (
                        val res = WaveWhisperClient.transcribeAudioChunk(
                            context = context,
                            mediaId = "movie_${movie.id}",
                            chunkIndex = idx,
                            chunkOffsetSec = startMs / 1000.0,
                            audioFile = tmpFile,
                            mode = "subtitle",
                            translateTo = if (needVi) "vi" else null,
                        )
                    ) {
                        is WhisperResult.Success -> {
                            subtitleChunks = subtitleStore.saveChunk(
                                movieId = movie.id,
                                chunkIndex = idx,
                                segments = res.data.segments,
                                language = res.data.language,
                            )
                            if (showSpinner) subtitleError = null
                            true
                        }
                        is WhisperResult.Failure -> {
                            if (showSpinner) {
                                subtitleError = when (whisperErrorMessageRes(res.code)) {
                                    R.string.wave_whisper_error_offline -> subtitleOfflineMsg
                                    R.string.wave_whisper_error_rate_limit -> subtitleRateLimitMsg
                                    else -> subtitleGenericErrorMsg
                                }
                            }
                            false
                        }
                    }
                }
            } finally {
                tmpFile.delete()
                if (showSpinner) subtitleLoading = false
            }
        }

        val currentReady = ensureChunk(currentChunkIndex, showSpinner = true)
        if (currentReady && currentChunkIndex + 1 <= maxChunk) {
            ensureChunk(currentChunkIndex + 1, showSpinner = false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    keepScreenOn = true
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { visibility ->
                            controllerVisible = visibility == View.VISIBLE
                        }
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        if (subtitleMode != MovieSubtitleMode.OFF && playbackError == null) {
            MovieSubtitleOverlay(
                cue = activeSubtitleCue,
                isGenerating = subtitleLoading,
                errorMessage = subtitleError,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controllerVisible) 96.dp else 28.dp),
            )
        }

        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Top overlay bar: back, movie title, speed, fullscreen toggle
        if (controllerVisible || isBuffering || playbackError != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        persistProgress()
                        navController.popBackStack()
                    },
                    modifier = Modifier.size(MeloLayout.ControlSize),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.wave_back),
                        tint = Color.White,
                    )
                }
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (localFile != null) {
                    Surface(shape = MeloLayout.PillShape, color = MaterialTheme.colorScheme.tertiary) {
                        Text(
                            text = stringResource(R.string.wave_movies_offline_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.padding(horizontal = MeloLayout.Space2, vertical = MeloLayout.Space1),
                        )
                    }
                    Spacer(Modifier.width(MeloLayout.Space1))
                }
                IconButton(
                    onClick = { showSubtitleSheet = true },
                    modifier = Modifier.size(MeloLayout.ControlSize),
                ) {
                    Icon(
                        imageVector = if (subtitleMode != MovieSubtitleMode.OFF) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                        contentDescription = stringResource(R.string.wave_whisper_subtitles_title),
                        tint = if (subtitleMode != MovieSubtitleMode.OFF) MaterialTheme.colorScheme.tertiary else Color.White,
                    )
                }
                IconButton(
                    onClick = { speedIndex = (speedIndex + 1) % PLAYBACK_SPEEDS.size },
                    modifier = Modifier.size(MeloLayout.ControlSize),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = stringResource(R.string.wave_movies_speed, "${PLAYBACK_SPEEDS[speedIndex]}x"),
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = { isFullscreen = !isFullscreen },
                    modifier = Modifier.size(MeloLayout.ControlSize),
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = stringResource(
                            if (isFullscreen) R.string.wave_movies_exit_fullscreen else R.string.wave_movies_fullscreen
                        ),
                        tint = Color.White,
                    )
                }
            }
        }

        if (playbackError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = MeloLayout.PanelShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(MeloLayout.Space6),
                ) {
                    Column(
                        modifier = Modifier.padding(MeloLayout.Space5),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3),
                    ) {
                        Text(
                            text = stringResource(R.string.wave_movies_player_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = {
                                playbackError = null
                                isBuffering = true
                                val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                val uri = if (localFile != null) Uri.fromFile(localFile) else Uri.parse(movie.streamUrl)
                                exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                                if (resumePos > 0L) exoPlayer.seekTo(resumePos)
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            },
                            shape = MeloLayout.PillShape,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(MeloLayout.Space1))
                            Text(stringResource(R.string.wave_retry))
                        }
                    }
                }
            }
        }

        if (showSubtitleSheet) {
            MovieSubtitleModeSheet(
                currentMode = subtitleMode,
                onSelect = { selected ->
                    SettingsStore.get(context).update { it.copy(aiMovieSubtitleMode = selected.storageKey) }
                },
                onDismiss = { showSubtitleSheet = false },
            )
        }
    }
}
