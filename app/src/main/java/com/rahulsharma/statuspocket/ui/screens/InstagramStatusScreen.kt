package com.rahulsharma.statuspocket.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rahulsharma.statuspocket.ui.theme.InstaPink
import com.rahulsharma.statuspocket.viewmodels.InstagramViewModel
import com.rahulsharma.statuspocket.data.StatusRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramStatusScreen() {
    val context = LocalContext.current
    val repository = remember { StatusRepository(context) }
    val viewModel: InstagramViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return InstagramViewModel(repository) as T
        }
    })
    
    val url by viewModel.url.collectAsState()
    val isDownloading by viewModel.isDownloading.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Instagram Downloader",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = InstaPink
        )
        
        Text(
            text = "Download Reels & Photos easily",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(modifier = Modifier.height(48.dp))
        
        OutlinedTextField(
            value = url,
            onValueChange = { viewModel.updateUrl(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Paste Instagram Link Here") },
            placeholder = { Text("https://www.instagram.com/reel/...") },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = {
                if (url.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateUrl("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                } else {
                    IconButton(onClick = {
                        val clipboardText = clipboardManager.getText()?.text
                        if (clipboardText != null) {
                            viewModel.updateUrl(clipboardText)
                            Toast.makeText(context, "Pasted from clipboard", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                    }
                }
            },
            colors = TextFieldDefaults.outlinedTextFieldColors(
                focusedBorderColor = InstaPink,
                focusedLabelColor = InstaPink
            )
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = { 
                if (url.contains("instagram.com")) {
                    viewModel.downloadReel()
                    Toast.makeText(context, "Download Started...", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Please enter a valid Instagram link", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = InstaPink),
            enabled = url.isNotEmpty() && !isDownloading
        ) {
            if (isDownloading) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Download Now", style = MaterialTheme.typography.titleMedium)
            }
        }
        
        Spacer(modifier = Modifier.height(48.dp))
        
        // Help Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "How to use:",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                StepItem(1, "Open Instagram and find a Reel or Photo")
                StepItem(2, "Click on 'Share' and 'Copy Link'")
                StepItem(3, "Come back here and paste the link")
                StepItem(4, "Click 'Download Now'")
            }
        }
    }
}

@Composable
fun StepItem(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Surface(
            modifier = Modifier.size(20.dp),
            shape = RoundedCornerShape(4.dp),
            color = InstaPink
        ) {
            Text(
                text = number.toString(),
                color = Color.White,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}
