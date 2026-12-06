package com.rahulsharma.statuspocket.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rahulsharma.statuspocket.ui.theme.WhatsAppGreen
import com.rahulsharma.statuspocket.utils.ImageEditorUtils
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    
    // Editor States
    var showResizeDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            currentBitmap = loadBitmap(context, it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Photo Editor", fontWeight = FontWeight.Bold) },
                actions = {
                    if (currentBitmap != null) {
                        TextButton(onClick = {
                            currentBitmap?.let {
                                saveBitmapToGallery(context, it)
                                Toast.makeText(context, "Saved to Gallery", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Text("SAVE", color = WhatsAppGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            if (currentBitmap == null) {
                // Empty State
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(100.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Optimize your photos for status",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { launcher.launch("image/*") },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                        ) {
                            Text("Select Photo")
                        }
                    }
                }
            } else {
                // Editor Interface
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = WhatsAppGreen)
                    } else {
                        Card(
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Image(
                                bitmap = currentBitmap!!.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.wrapContentSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }

                // Toolbar
                Surface(
                    tonalElevation = 3.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        EditorToolItem(
                            icon = Icons.Default.Crop,
                            label = "Status Crop",
                            onClick = {
                                currentBitmap?.let {
                                    currentBitmap = cropToStatusRatio(it)
                                }
                            }
                        )
                        EditorToolItem(
                            icon = Icons.Default.AspectRatio,
                            label = "Resize",
                            onClick = { showResizeDialog = true }
                        )
                        EditorToolItem(
                            icon = Icons.Default.Compress,
                            label = "Compress",
                            onClick = { showCompressDialog = true }
                        )
                        EditorToolItem(
                            icon = Icons.Default.RotateRight,
                            label = "Rotate",
                            onClick = {
                                currentBitmap?.let {
                                    val matrix = android.graphics.Matrix().apply { postRotate(90f) }
                                    currentBitmap = Bitmap.createBitmap(it, 0, 0, it.width, it.height, matrix, true)
                                }
                            }
                        )
                        EditorToolItem(
                            icon = Icons.Default.Face,
                            label = "BG Remove",
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    val result = ImageEditorUtils.removeBackground(context, currentBitmap!!)
                                    if (result != null) {
                                        currentBitmap = result
                                    } else {
                                        Toast.makeText(context, "Background removal failed", Toast.LENGTH_SHORT).show()
                                    }
                                    isLoading = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Dialogs
    if (showResizeDialog) {
        ResizeDialog(
            currentWidth = currentBitmap?.width ?: 0,
            currentHeight = currentBitmap?.height ?: 0,
            onDismiss = { showResizeDialog = false },
            onConfirm = { w, h ->
                currentBitmap?.let {
                    currentBitmap = ImageEditorUtils.resizeBitmap(it, w, h)
                }
                showResizeDialog = false
            }
        )
    }

    if (showCompressDialog) {
        CompressDialog(
            onDismiss = { showCompressDialog = false },
            onConfirm = { targetKB ->
                currentBitmap?.let {
                    val bytes = ImageEditorUtils.compressToTargetSize(it, targetKB)
                    // Update bitmap from compressed bytes for preview (though JPEG compression is lossy)
                    currentBitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    Toast.makeText(context, "Compressed to ~${bytes.size / 1024} KB", Toast.LENGTH_SHORT).show()
                }
                showCompressDialog = false
            }
        )
    }
}

@Composable
fun EditorToolItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(8.dp)
    ) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = WhatsAppGreen.copy(alpha = 0.1f),
            tonalElevation = 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = WhatsAppGreen,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ResizeDialog(currentWidth: Int, currentHeight: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    var width by remember { mutableStateOf(currentWidth.toString()) }
    var height by remember { mutableStateOf(currentHeight.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resize Image") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = width,
                    onValueChange = { width = it },
                    label = { Text("Width") }
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { height = it },
                    label = { Text("Height") }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val w = width.toIntOrNull() ?: currentWidth
                val h = height.toIntOrNull() ?: currentHeight
                onConfirm(w, h)
            }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CompressDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var targetKB by remember { mutableStateOf("40") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compress Image") },
        text = {
            OutlinedTextField(
                value = targetKB,
                onValueChange = { targetKB = it },
                label = { Text("Target Size (KB)") }
            )
        },
        confirmButton = {
            Button(onClick = {
                val kb = targetKB.toIntOrNull() ?: 40
                onConfirm(kb)
            }) { Text("Compress") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri).copy(Bitmap.Config.ARGB_8888, true)
        }
    } catch (e: Exception) {
        null
    }
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap) {
    val filename = "StatusPocket_${System.currentTimeMillis()}.jpg"
    val contentValues = android.content.ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

    uri?.let {
        resolver.openOutputStream(it).use { outputStream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream!!)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
    }
}

private fun cropToStatusRatio(bitmap: Bitmap): Bitmap {
    val width = bitmap.width
    val height = bitmap.height
    
    val targetRatio = 9f / 16f
    val currentRatio = width.toFloat() / height.toFloat()
    
    return if (currentRatio > targetRatio) {
        // Too wide, crop sides
        val newWidth = (height * targetRatio).toInt()
        val offset = (width - newWidth) / 2
        Bitmap.createBitmap(bitmap, offset, 0, newWidth, height)
    } else {
        // Too tall, crop top/bottom
        val newHeight = (width / targetRatio).toInt()
        val offset = (height - newHeight) / 2
        Bitmap.createBitmap(bitmap, 0, offset, width, newHeight)
    }
}
