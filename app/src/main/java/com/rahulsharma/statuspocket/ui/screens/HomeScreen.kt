package com.rahulsharma.statuspocket.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.ads.AdsManager
import com.rahulsharma.statuspocket.ads.NativeAdPool
import com.rahulsharma.statuspocket.ads.NativeAdRow
import com.rahulsharma.statuspocket.ads.findActivity
import com.rahulsharma.statuspocket.models.Status
import com.rahulsharma.statuspocket.models.StatusSource
import com.rahulsharma.statuspocket.models.StatusType
import com.rahulsharma.statuspocket.ui.components.EmptyState
import com.rahulsharma.statuspocket.ui.components.rememberSaveWithPermission
import com.rahulsharma.statuspocket.viewmodels.StatusList
import com.rahulsharma.statuspocket.viewmodels.StatusUiState
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: StatusViewModel,
    onOpen: (list: StatusList, index: Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = StatusList.entries

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(viewModel::onFolderPicked)
    }
    val saveWithPermission = rememberSaveWithPermission()
    val activity = LocalContext.current.findActivity()

    // Reload when the user comes back from WhatsApp with new statuses.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var first = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (first) first = false else viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh(showLoader = true) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SourceSelector(selected = state.source, onSelect = viewModel::selectSource)

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, list ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            val count = state.list(list).size
                            Text(
                                text = stringResource(list.titleRes()) + if (count > 0) " ($count)" else "",
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            val list = tabs[selectedTab]
            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { viewModel.refresh(showLoader = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    list != StatusList.SAVED && !state.hasFolder -> FolderSetup(
                        source = state.source,
                        onChooseFolder = { folderPicker.launch(viewModel.initialFolderUri()) }
                    )
                    state.list(list).isEmpty() && !state.isLoading -> EmptyListState(list)
                    else -> StatusGrid(
                        state = state,
                        list = list,
                        onOpen = { index -> onOpen(list, index) },
                        onSave = { status ->
                            saveWithPermission {
                                viewModel.save(status) { activity?.let(AdsManager::onStatusSaved) }
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSelector(selected: StatusSource, onSelect: (StatusSource) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusSource.entries.forEach { source ->
            FilterChip(
                selected = source == selected,
                onClick = { onSelect(source) },
                label = {
                    Text(
                        stringResource(
                            if (source == StatusSource.WHATSAPP) R.string.source_whatsapp else R.string.source_business
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun StatusGrid(
    state: StatusUiState,
    list: StatusList,
    onOpen: (Int) -> Unit,
    onSave: (Status) -> Unit
) {
    val items = state.list(list)
    val showAds by AdsManager.canRequestAds.collectAsStateWithLifecycle()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { index, status ->
            item(key = status.uri.toString()) {
                StatusCard(
                    status = status,
                    showSave = list != StatusList.SAVED,
                    isSaved = state.isSaved(status),
                    isSaving = state.isSaving(status),
                    onClick = { onOpen(index) },
                    onSave = { onSave(status) }
                )
            }
            // A full-width native ad after every 12 statuses (not after the last one).
            val slot = (index + 1) / ADS_EVERY - 1
            if (showAds && (index + 1) % ADS_EVERY == 0 && index < items.lastIndex && slot < NativeAdPool.MAX_SLOTS) {
                item(key = "ad_${list.name}_$slot", span = { GridItemSpan(maxLineSpan) }) {
                    NativeAdRow(slot = slot)
                }
            }
        }
    }
}

private const val ADS_EVERY = 12

@Composable
private fun StatusCard(
    status: Status,
    showSave: Boolean,
    isSaved: Boolean,
    isSaving: Boolean,
    onClick: () -> Unit,
    onSave: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.75f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = status.uri,
            contentDescription = status.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        if (status.type == StatusType.VIDEO) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.label_video),
                    tint = Color.White,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        if (showSave) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                when {
                    isSaving -> Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    }
                    isSaved -> Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.label_saved),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    else -> FilledIconButton(
                        onClick = onSave,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = stringResource(R.string.action_save),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderSetup(source: StatusSource, onChooseFolder: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        EmptyState(
            icon = Icons.Outlined.FolderOpen,
            title = stringResource(R.string.setup_title),
            message = stringResource(
                R.string.setup_message,
                stringResource(if (source == StatusSource.WHATSAPP) R.string.source_whatsapp else R.string.source_business)
            ),
            action = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.setup_step_1), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.setup_step_2), style = MaterialTheme.typography.bodyMedium)
                            Text(stringResource(R.string.setup_step_3), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onChooseFolder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(stringResource(R.string.setup_button), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.setup_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
private fun EmptyListState(list: StatusList) {
    // Inside PullToRefreshBox the content must scroll for the pull gesture to work.
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            val modifier = Modifier.fillParentMaxSize()
            when (list) {
                StatusList.IMAGES -> EmptyState(
                    icon = Icons.Outlined.Image,
                    title = stringResource(R.string.empty_images_title),
                    message = stringResource(R.string.empty_statuses_message),
                    modifier = modifier
                )
                StatusList.VIDEOS -> EmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = stringResource(R.string.empty_videos_title),
                    message = stringResource(R.string.empty_statuses_message),
                    modifier = modifier
                )
                StatusList.SAVED -> EmptyState(
                    icon = Icons.Outlined.Collections,
                    title = stringResource(R.string.empty_saved_title),
                    message = stringResource(R.string.empty_saved_message),
                    modifier = modifier
                )
            }
        }
    }
}

private fun StatusList.titleRes(): Int = when (this) {
    StatusList.IMAGES -> R.string.tab_images
    StatusList.VIDEOS -> R.string.tab_videos
    StatusList.SAVED -> R.string.tab_saved
}
