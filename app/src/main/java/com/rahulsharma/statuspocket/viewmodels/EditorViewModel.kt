package com.rahulsharma.statuspocket.viewmodels

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.data.StatusRepository
import com.rahulsharma.statuspocket.utils.ImageEditorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val bitmap: Bitmap? = null,
    val isBusy: Boolean = false,
    /** Set after Compress: these exact bytes are what Save writes, so the file keeps the chosen size. */
    val compressedBytes: ByteArray? = null
) {
    val hasImage: Boolean get() = bitmap != null
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StatusRepository(application)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    fun load(uri: Uri) = work {
        val bitmap = withContext(Dispatchers.IO) {
            ImageEditorUtils.loadScaledBitmap(getApplication<Application>(), uri)
        }
        if (bitmap == null) {
            send(UiMessage(R.string.msg_open_photo_failed))
        } else {
            _uiState.update { it.copy(bitmap = bitmap, compressedBytes = null) }
        }
    }

    fun clear() {
        _uiState.value = EditorUiState()
    }

    fun cropToStatus() = edit { ImageEditorUtils.cropToStatusRatio(it) }

    fun rotate() = edit { ImageEditorUtils.rotate90(it) }

    fun resize(width: Int, height: Int) = edit { ImageEditorUtils.resizeBitmap(it, width, height) }

    fun removeBackground() {
        val current = _uiState.value.bitmap ?: return
        work {
            try {
                val result = withContext(Dispatchers.Default) { ImageEditorUtils.removeBackground(current) }
                _uiState.update { it.copy(bitmap = result, compressedBytes = null) }
            } catch (e: Exception) {
                send(UiMessage(R.string.msg_bg_remove_failed))
            }
        }
    }

    fun compress(targetKB: Int) {
        val current = _uiState.value.bitmap ?: return
        work {
            val bytes = withContext(Dispatchers.Default) { ImageEditorUtils.compressToTargetSize(current, targetKB) }
            val preview = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
            _uiState.update { it.copy(bitmap = preview ?: current, compressedBytes = bytes) }
            send(UiMessage(R.string.msg_compressed_kb, bytes.size / 1024))
        }
    }

    fun save() {
        val state = _uiState.value
        val bitmap = state.bitmap ?: return
        work {
            val compressed = state.compressedBytes
            val ok = if (compressed != null) {
                repository.saveImage(compressed, "image/jpeg")
            } else {
                // Keep transparency (after background removal) by saving PNG.
                val png = bitmap.hasAlpha()
                val bytes = withContext(Dispatchers.Default) { ImageEditorUtils.encode(bitmap, png) }
                repository.saveImage(bytes, if (png) "image/png" else "image/jpeg")
            }
            send(UiMessage(if (ok) R.string.msg_saved else R.string.msg_save_failed))
        }
    }

    /** Applies a quick edit off the main thread. Any edit makes earlier compressed bytes out of date. */
    private fun edit(transform: (Bitmap) -> Bitmap) {
        val current = _uiState.value.bitmap ?: return
        work {
            try {
                val result = withContext(Dispatchers.Default) { transform(current) }
                _uiState.update { it.copy(bitmap = result, compressedBytes = null) }
            } catch (e: Exception) {
                send(UiMessage(R.string.msg_edit_failed))
            } catch (e: OutOfMemoryError) {
                send(UiMessage(R.string.msg_edit_failed))
            }
        }
    }

    private fun work(block: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                block()
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun send(message: UiMessage) {
        _messages.trySend(message)
    }
}
