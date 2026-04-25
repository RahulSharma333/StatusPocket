package com.rahulsharma.statuspocket.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rahulsharma.statuspocket.data.StatusRepository
import com.rahulsharma.statuspocket.models.StatusType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class InstagramViewModel(private val repository: StatusRepository) : ViewModel() {
    private val _url = MutableStateFlow("")
    val url: StateFlow<String> = _url

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading

    fun updateUrl(newUrl: String) {
        _url.value = newUrl
    }

    fun downloadReel() {
        if (_url.value.isBlank()) return
        
        viewModelScope.launch {
            _isDownloading.value = true
            // In a real app, you'd fetch the media URL from an API here.
            // For now, we simulate the logic or use a direct URL if provided.
            
            // repository.downloadFromUrl(_url.value, "insta_reel_${System.currentTimeMillis()}.mp4", StatusType.VIDEO)
            
            _isDownloading.value = false
            _url.value = ""
        }
    }
}
