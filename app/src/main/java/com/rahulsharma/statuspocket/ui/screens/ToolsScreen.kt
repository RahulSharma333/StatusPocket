package com.rahulsharma.statuspocket.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel
import java.util.Locale

@Composable
fun ToolsScreen(viewModel: StatusViewModel) {
    var showDirectChat by remember { mutableStateOf(false) }
    var showCleaner by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.tools_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 20.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ToolCard(
                    title = stringResource(R.string.tool_direct_chat_title),
                    description = stringResource(R.string.tool_direct_chat_desc),
                    icon = Icons.AutoMirrored.Filled.Chat,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    onClick = { showDirectChat = true }
                )
            }
            item {
                ToolCard(
                    title = stringResource(R.string.tool_cleaner_title),
                    description = stringResource(R.string.tool_cleaner_desc),
                    icon = Icons.Default.CleaningServices,
                    containerColor = colors.tertiaryContainer,
                    contentColor = colors.onTertiaryContainer,
                    onClick = { showCleaner = true }
                )
            }
        }
    }

    if (showDirectChat) DirectChatDialog(onDismiss = { showDirectChat = false })
    if (showCleaner) CleanerDialog(viewModel, onDismiss = { showCleaner = false })
}

@Composable
private fun ToolCard(
    title: String,
    description: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 150.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = MaterialTheme.shapes.small,
                color = containerColor,
                contentColor = contentColor
            ) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.padding(10.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Keeps digits only, so "+91 98765-43210" becomes "919876543210". */
internal fun cleanPhoneNumber(input: String): String = input.filter { it.isDigit() }

@Composable
fun DirectChatDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var phoneNumber by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val digits = cleanPhoneNumber(phoneNumber)
    val isValid = digits.length in 8..15

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tool_direct_chat_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text(stringResource(R.string.direct_chat_phone_label)) },
                    placeholder = { Text(stringResource(R.string.direct_chat_phone_placeholder)) },
                    isError = phoneNumber.isNotEmpty() && !isValid,
                    supportingText = {
                        if (phoneNumber.isNotEmpty() && !isValid) Text(stringResource(R.string.direct_chat_phone_error))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.direct_chat_message_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    val url = "https://wa.me/$digits" + if (message.isNotBlank()) "?text=${Uri.encode(message)}" else ""
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        onDismiss()
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, R.string.msg_no_chat_app, Toast.LENGTH_SHORT).show()
                    }
                }
            ) { Text(stringResource(R.string.direct_chat_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
fun CleanerDialog(viewModel: StatusViewModel, onDismiss: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onDeleteConfirmed(it.resultCode == Activity.RESULT_OK)
        onDismiss()
    }
    val count = state.saved.size
    val megabytes = String.format(Locale.getDefault(), "%.2f", state.savedSizeBytes / (1024.0 * 1024.0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tool_cleaner_title)) },
        text = {
            Column {
                Text(stringResource(R.string.cleaner_count, count))
                Text(
                    text = stringResource(R.string.cleaner_size_mb, megabytes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.cleaner_warning), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                enabled = count > 0,
                onClick = {
                    val request = viewModel.requestDelete(state.saved)
                    if (request != null) {
                        deleteLauncher.launch(IntentSenderRequest.Builder(request).build())
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) { Text(stringResource(R.string.cleaner_delete_all)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
