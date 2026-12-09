package com.rahulsharma.statuspocket.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.models.StatusType
import com.rahulsharma.statuspocket.ui.components.ZoomableImage
import com.rahulsharma.statuspocket.ui.components.rememberSaveWithPermission
import com.rahulsharma.statuspocket.ui.components.shareStatus
import com.rahulsharma.statuspocket.viewmodels.StatusList
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel
import kotlinx.coroutines.delay

/** Full-screen viewer. Swipe left and right through the list the user opened it from. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusDetailScreen(
    list: StatusList,
    startIndex: Int,
    viewModel: StatusViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items = state.list(list)
    val saveWithPermission = rememberSaveWithPermission()
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onDeleteConfirmed(it.resultCode == Activity.RESULT_OK)
    }

    if (items.isEmpty()) {
        // Everything was deleted or the folder changed.
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { items.size }
    val current = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    var barsVisible by remember { mutableStateOf(true) }
    // While a photo is zoomed in, one-finger drags move the photo instead of changing page.
    var isZoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) { isZoomed = false }

    // Hide the bar a few seconds after it appears on photos; videos keep it for their controls.
    LaunchedEffect(barsVisible, current.uri) {
        if (barsVisible && current.type == StatusType.IMAGE) {
            delay(3500)
            barsVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !isZoomed,
            key = { items.getOrNull(it)?.uri?.toString() ?: it }
        ) { page ->
            val status = items.getOrNull(page) ?: return@HorizontalPager
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { barsVisible = !barsVisible }
            ) {
                if (status.type == StatusType.VIDEO && page == pagerState.currentPage) {
                    VideoPlayer(uri = status.uri)
                } else if (status.type == StatusType.IMAGE) {
                    ZoomableImage(
                        uri = status.uri,
                        contentDescription = status.name,
                        isCurrentPage = page == pagerState.currentPage,
                        onZoomChanged = { zoomed -> if (page == pagerState.currentPage) isZoomed = zoomed },
                        onTap = { barsVisible = !barsVisible }
                    )
                } else {
                    AsyncImage(
                        model = status.uri,
                        contentDescription = status.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    if (status.type == StatusType.VIDEO) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(56.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = barsVisible || current.type == StatusType.VIDEO,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            TopAppBar(
                title = { Text("${pagerState.currentPage + 1} / ${items.size}", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { shareStatus(context, current) }) {
                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share), tint = Color.White)
                    }
                    if (list == StatusList.SAVED) {
                        IconButton(onClick = {
                            viewModel.requestDelete(listOf(current))?.let {
                                deleteLauncher.launch(IntentSenderRequest.Builder(it).build())
                            }
                        }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete), tint = Color.White)
                        }
                    } else {
                        when {
                            state.isSaving(current) -> CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            state.isSaved(current) -> IconButton(onClick = { viewModel.save(current) }) {
                                Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.label_saved), tint = Color.White)
                            }
                            else -> IconButton(onClick = { saveWithPermission { viewModel.save(current) } }) {
                                Icon(Icons.Default.Download, contentDescription = stringResource(R.string.action_save), tint = Color.White)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black.copy(alpha = 0.45f))
            )
        }
    }
}

/** Plays one video on loop; pauses when the app goes to the background and is released when it leaves the screen. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(uri: Uri) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                setBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize()
    )
}
