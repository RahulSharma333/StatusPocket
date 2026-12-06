package com.rahulsharma.statuspocket.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rahulsharma.statuspocket.data.StatusRepository
import com.rahulsharma.statuspocket.ui.theme.WhatsAppGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen() {
    val context = LocalContext.current
    val repository = remember { StatusRepository(context) }
    var showDirectChat by remember { mutableStateOf(false) }
    var showCleaner by remember { mutableStateOf(false) }
    var showWhatsAppWeb by remember { mutableStateOf(false) }
    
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
                    title = "WhatsApp Web",
                    description = "Dual account mode",
                    icon = Icons.Default.Public,
                    color = Color(0xFF007AFF),
                    onClick = { showWhatsAppWeb = true }
                )
            }
            item {
                ToolCard(
                    title = "Direct Chat",
                    description = "Chat without saving",
                    icon = Icons.Default.Chat,
                    color = WhatsAppGreen,
                    onClick = { showDirectChat = true }
                )
            }
            item {
                ToolCard(
                    title = "Video Splitter",
                    description = "30s Status clips",
                    icon = Icons.Default.ContentCut,
                    color = Color(0xFFFF9500),
                    onClick = { 
                        val intent = Intent(Intent.ACTION_PICK).apply {
                            type = "video/*"
                        }
                        context.startActivity(intent)
                        Toast.makeText(context, "Choose video to cut for status", Toast.LENGTH_LONG).show()
                    }
                )
            }
            item {
                ToolCard(
                    title = "Deep Cleaner",
                    description = "Free up storage",
                    icon = Icons.Default.CleaningServices,
                    color = Color(0xFFE91E63),
                    onClick = { showCleaner = true }
                )
            }
        }
    }
    
    if (showDirectChat) DirectChatDialog(onDismiss = { showDirectChat = false })
    if (showCleaner) CleanerDialog(repository, onDismiss = { showCleaner = false })
    if (showWhatsAppWeb) WhatsAppWebDialog(onDismiss = { showWhatsAppWeb = false })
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

@Composable
fun WhatsAppWebDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        title = { 
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("WhatsApp Web", modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
        },
        text = {
            Box(modifier = Modifier.fillMaxSize()) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Safari/537.36"
                            webViewClient = android.webkit.WebViewClient()
                            loadUrl("https://web.whatsapp.com/")
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        },
        confirmButton = {}
    )
}

@Composable
fun DirectChatDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var phoneNumber by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Direct Chat") },
        text = {
            Column {
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Phone Number (+91...)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (phoneNumber.isNotBlank()) {
                    val url = "https://api.whatsapp.com/send?phone=$phoneNumber&text=${Uri.encode(message)}"
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    onDismiss()
                }
            }) { Text("Open WhatsApp") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CleanerDialog(repository: StatusRepository, onDismiss: () -> Unit) {
    var size by remember { mutableStateOf(repository.getSavedStatusesSize()) }
    val context = LocalContext.current
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Deep Cleaner") },
        text = {
            Column {
                Text("Total storage used by saved statuses:")
                Text(
                    text = "${"%.2f".format(size / (1024.0 * 1024.0))} MB",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE91E63)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("This will delete all your SAVED statuses from the StatusPocket gallery.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (repository.clearSavedStatuses()) {
                        size = 0
                        Toast.makeText(context, "Storage Cleaned!", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63))
            ) { Text("Clean Now") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
