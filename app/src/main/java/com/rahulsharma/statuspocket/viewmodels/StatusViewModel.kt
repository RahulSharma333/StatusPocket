package com.rahulsharma.statuspocket.viewmodels

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rahulsharma.statuspocket.data.StatusRepository
import com.rahulsharma.statuspocket.models.Status
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StatusViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StatusRepository(application)
    private val sharedPrefs = application.getSharedPreferences("status_pocket_prefs", Context.MODE_PRIVATE)

    private val _whatsappStatuses = MutableStateFlow<List<Status>>(emptyList())
    val whatsappStatuses: StateFlow<List<Status>> = _whatsappStatuses.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _treeUri = MutableStateFlow<Uri?>(getSavedTreeUri())
    val treeUri: StateFlow<Uri?> = _treeUri.asStateFlow()

    init {
        // Initial load if URI is already saved
        if (_treeUri.value != null) {
            loadWhatsAppStatuses(showLoader = false)
        }
    }

    fun updateTreeUri(uri: Uri) {
        _treeUri.value = uri
        saveTreeUri(uri)
        loadWhatsAppStatuses(showLoader = true)
    }

    /**
     * Loads statuses.
     * @param showLoader If true, shows the full-screen progress bar. 
     *                   Set to false for background updates to avoid UI flicker.
     */
    fun loadWhatsAppStatuses(showLoader: Boolean = false) {
        val currentUri = _treeUri.value ?: return
        viewModelScope.launch {
            if (showLoader && _whatsappStatuses.value.isEmpty()) {
                _isLoading.value = true
            }
            
            val newStatuses = repository.getStatusesFromTree(currentUri)
            
            // Only update if the content actually changed to prevent UI ripples
            if (newStatuses != _whatsappStatuses.value) {
                _whatsappStatuses.value = newStatuses
            }
            
            _isLoading.value = false
        }
    }

    private fun getSavedTreeUri(): Uri? {
        val uriString = sharedPrefs.getString("whatsapp_tree_uri", null)
        return if (uriString != null) Uri.parse(uriString) else null
    }

    private fun saveTreeUri(uri: Uri) {
        sharedPrefs.edit().putString("whatsapp_tree_uri", uri.toString()).apply()
        // Persist permission
        val contentResolver = getApplication<Application>().contentResolver
        try {
            val takeFlags: Int = (android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or 
                                  android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, takeFlags)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun downloadStatus(status: Status): Boolean {
        return repository.saveStatus(status)
    }
}
