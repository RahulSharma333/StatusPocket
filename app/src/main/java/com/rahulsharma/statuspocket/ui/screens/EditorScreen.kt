package com.rahulsharma.statuspocket.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.ui.components.EmptyState
import com.rahulsharma.statuspocket.ui.components.MessageToasts
import com.rahulsharma.statuspocket.ui.components.rememberSaveWithPermission
import com.rahulsharma.statuspocket.utils.ImageEditorUtils
import com.rahulsharma.statuspocket.viewmodels.EditorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(viewModel: EditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saveWithPermission = rememberSaveWithPermission()
    var showResizeDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }

    MessageToasts(viewModel.messages)

    // The system photo picker needs no storage permission.
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::load)
    }
    val pickPhoto = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.editor_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (state.hasImage) {
                        IconButton(onClick = viewModel::clear) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                        }
                    }
                },
                actions = {
                    if (state.hasImage) {
                        TextButton(onClick = pickPhoto, enabled = !state.isBusy) {
                            Text(stringResource(R.string.editor_change_photo))
                        }
                        Button(
                            onClick = { saveWithPermission { viewModel.save() } },
                            enabled = !state.isBusy,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            )
        }
    ) { padding ->
        val bitmap = state.bitmap
        if (bitmap == null) {
            EmptyState(
                icon = Icons.Outlined.AddPhotoAlternate,
                title = stringResource(R.string.editor_empty_title),
                message = stringResource(R.string.editor_empty_message),
                modifier = Modifier.padding(padding),
                action = {
                    Button(onClick = pickPhoto, enabled = !state.isBusy, shape = RoundedCornerShape(16.dp)) {
                        Text(stringResource(R.string.editor_select_photo))
                    }
                }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                    if (state.isBusy) CircularProgressIndicator()
                }
                Text(
                    text = stringResource(R.string.editor_size, bitmap.width, bitmap.height),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp)
                )

                Surface(
                    tonalElevation = 3.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val enabled = !state.isBusy
                        EditorToolItem(Icons.Default.Crop, stringResource(R.string.editor_tool_crop), enabled, viewModel::cropToStatus)
                        EditorToolItem(Icons.Default.AspectRatio, stringResource(R.string.editor_tool_resize), enabled) { showResizeDialog = true }
                        EditorToolItem(Icons.Default.Compress, stringResource(R.string.editor_tool_compress), enabled) { showCompressDialog = true }
                        EditorToolItem(Icons.AutoMirrored.Filled.RotateRight, stringResource(R.string.editor_tool_rotate), enabled, viewModel::rotate)
                        EditorToolItem(Icons.Default.Face, stringResource(R.string.editor_tool_bg_remove), enabled, viewModel::removeBackground)
                    }
                }
            }
        }
    }

    val bitmap = state.bitmap
    if (showResizeDialog && bitmap != null) {
        ResizeDialog(
            currentWidth = bitmap.width,
            currentHeight = bitmap.height,
            onDismiss = { showResizeDialog = false },
            onConfirm = { w, h ->
                viewModel.resize(w, h)
                showResizeDialog = false
            }
        )
    }
    if (showCompressDialog) {
        CompressDialog(
            onDismiss = { showCompressDialog = false },
            onConfirm = { kb ->
                viewModel.compress(kb)
                showCompressDialog = false
            }
        )
    }
}

@Composable
private fun EditorToolItem(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ResizeDialog(currentWidth: Int, currentHeight: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    var width by remember { mutableStateOf(currentWidth.toString()) }
    var height by remember { mutableStateOf(currentHeight.toString()) }
    var keepRatio by remember { mutableStateOf(true) }
    val ratio = currentHeight.toFloat() / currentWidth.toFloat()
    val max = ImageEditorUtils.MAX_RESIZE

    val w = width.toIntOrNull()
    val h = height.toIntOrNull()
    val wValid = w != null && w in 1..max
    val hValid = h != null && h in 1..max

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_resize_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = width,
                    onValueChange = { value ->
                        width = value.filter { it.isDigit() }.take(5)
                        if (keepRatio) width.toIntOrNull()?.let { height = (it * ratio).toInt().coerceAtLeast(1).toString() }
                    },
                    label = { Text(stringResource(R.string.editor_width)) },
                    isError = !wValid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { value ->
                        height = value.filter { it.isDigit() }.take(5)
                        if (keepRatio) height.toIntOrNull()?.let { width = (it / ratio).toInt().coerceAtLeast(1).toString() }
                    },
                    label = { Text(stringResource(R.string.editor_height)) },
                    isError = !hValid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = keepRatio, onCheckedChange = { keepRatio = it })
                    Text(stringResource(R.string.editor_keep_ratio))
                }
                Text(
                    stringResource(R.string.editor_resize_limit, max),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(enabled = wValid && hValid, onClick = { onConfirm(w!!, h!!) }) {
                Text(stringResource(R.string.action_apply))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun CompressDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var targetKB by remember { mutableStateOf("100") }
    val kb = targetKB.toIntOrNull()
    val valid = kb != null && kb in 10..10_000

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.editor_compress_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = targetKB,
                    onValueChange = { value -> targetKB = value.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.editor_target_kb)) },
                    isError = !valid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text(
                    stringResource(R.string.editor_compress_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = { onConfirm(kb!!) }) { Text(stringResource(R.string.editor_tool_compress)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
