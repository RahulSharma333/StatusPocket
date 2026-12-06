package com.rahulsharma.statuspocket.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rahulsharma.statuspocket.viewmodels.StatusViewModel
import com.rahulsharma.statuspocket.ui.theme.WhatsAppGreen

@Composable
fun ToolsScreen(viewModel: StatusViewModel) {
    var showDirectChat by remember { mutableStateOf(false) }
    var showCleaner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Smart Tools",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp, start = 8.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ToolCard(
                    title = "Direct Chat",
                    description = "Message a number without saving it",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    color = WhatsAppGreen,
                    onClick = { showDirectChat = true }
                )
            }
            item {
                ToolCard(
                    title = "Cleaner",
                    description = "Free up space used by saved statuses",
                    icon = Icons.Default.CleaningServices,
                    color = Color(0xFFE91E63),
                    onClick = { showCleaner = true }
                )
            }
        }
    }

    if (showDirectChat) DirectChatDialog(onDismiss = { showDirectChat = false })
    if (showCleaner) CleanerDialog(viewModel, onDismiss = { showCleaner = false })
}

@Composable
fun ToolCard(title: String, description: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().height(140.dp).clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
            Surface(modifier = Modifier.size(40.dp), shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.1f)) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.padding(8.dp), tint = color)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        title = { Text("Direct Chat") },
        text = {
            Column {
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Phone number with country code") },
                    placeholder = { Text("+91 98765 43210") },
                    isError = phoneNumber.isNotEmpty() && !isValid,
                    supportingText = {
                        if (phoneNumber.isNotEmpty() && !isValid) Text("Enter 8 to 15 digits, including country code")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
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
                        Toast.makeText(context, "No app found to open this chat", Toast.LENGTH_SHORT).show()
                    }
                }
            ) { Text("Open chat") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cleaner") },
        text = {
            Column {
                Text("Space used by $count saved statuses:")
                Text(
                    text = "${"%.2f".format(state.savedSizeBytes / (1024.0 * 1024.0))} MB",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE91E63)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "This deletes every status you saved with Status Pocket from your phone. It cannot be undone.",
                    style = MaterialTheme.typography.bodySmall
                )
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
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63))
            ) { Text("Delete all") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
