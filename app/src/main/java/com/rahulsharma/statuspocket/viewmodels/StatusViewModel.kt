package com.rahulsharma.statuspocket.viewmodels

import android.app.Application
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.data.StatusRepository
import com.rahulsharma.statuspocket.models.Status
import com.rahulsharma.statuspocket.models.StatusSource
import com.rahulsharma.statuspocket.models.StatusType
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which list a grid or the full-screen viewer shows. */
enum class StatusList { IMAGES, VIDEOS, SAVED }

data class StatusUiState(
    val source: StatusSource = StatusSource.WHATSAPP,
    val folderUri: Uri? = null,
    val isLoading: Boolean = false,
    val statuses: List<Status> = emptyList(),
    val saved: List<Status> = emptyList(),
    val savedNames: Set<String> = emptySet(),
    val savingNames: Set<String> = emptySet()
) {
    val hasFolder: Boolean get() = folderUri != null
    val images: List<Status> get() = statuses.filter { it.type == StatusType.IMAGE }
    val videos: List<Status> get() = statuses.filter { it.type == StatusType.VIDEO }
    val savedSizeBytes: Long get() = saved.sumOf { it.size }

    fun list(which: StatusList): List<Status> = when (which) {
        StatusList.IMAGES -> images
        StatusList.VIDEOS -> videos
        StatusList.SAVED -> saved
    }

    fun isSaved(status: Status): Boolean = StatusRepository.savedNameFor(status.name) in savedNames
    fun isSaving(status: Status): Boolean = status.name in savingNames
}

/** A short message for the user; [arg] fills a %1$d placeholder when present. */
data class UiMessage(@StringRes val text: Int, val arg: Int? = null)

class StatusViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StatusRepository(application)
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(StatusUiState())
    val uiState: StateFlow<StatusUiState> = _uiState.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    init {
        migrateOldPreference()
        val source = prefs.getString(KEY_SOURCE, null)
            ?.let { runCatching { StatusSource.valueOf(it) }.getOrNull() }
            ?: StatusSource.WHATSAPP
        _uiState.update { it.copy(source = source, folderUri = validFolderFor(source)) }
        refresh(showLoader = true)
    }

    // ---------------------------------------------------------------------
    // Folder and source
    // ---------------------------------------------------------------------

    fun selectSource(source: StatusSource) {
        if (source == _uiState.value.source) return
        prefs.edit { putString(KEY_SOURCE, source.name) }
        _uiState.update {
            it.copy(source = source, folderUri = validFolderFor(source), statuses = emptyList())
        }
        refresh(showLoader = true)
    }

    fun initialFolderUri(): Uri = StatusRepository.initialFolderUri(_uiState.value.source)

    /** Called with the folder the user picked. Only a ".Statuses" folder is accepted. */
    fun onFolderPicked(uri: Uri) {
        if (!StatusRepository.isStatusesFolder(uri)) {
            send(UiMessage(R.string.msg_wrong_folder))
            return
        }
        try {
            repository.takeAccess(uri)
        } catch (e: SecurityException) {
            send(UiMessage(R.string.msg_folder_access_failed))
            return
        }
        val source = _uiState.value.source
        prefs.edit { putString(keyFor(source), uri.toString()) }
        _uiState.update { it.copy(folderUri = uri) }
        refresh(showLoader = true)
    }

    /** Forget the folder for the current source, so the user can pick it again. */
    fun forgetFolder() {
        val state = _uiState.value
        state.folderUri?.let { repository.releaseAccess(it) }
        prefs.edit { remove(keyFor(state.source)) }
        _uiState.update { it.copy(folderUri = null, statuses = emptyList()) }
    }

    private fun validFolderFor(source: StatusSource): Uri? {
        val uri = prefs.getString(keyFor(source), null)?.let(Uri::parse) ?: return null
        return if (repository.hasAccess(uri)) {
            uri
        } else {
            // Permission is gone (app reinstalled, restored on a new phone, or revoked).
            prefs.edit { remove(keyFor(source)) }
            null
        }
    }

    // ---------------------------------------------------------------------
    // Loading
    // ---------------------------------------------------------------------

    fun refresh(showLoader: Boolean = false) {
        viewModelScope.launch {
            val folder = _uiState.value.folderUri
            if (showLoader && folder != null) _uiState.update { it.copy(isLoading = true) }

            val statuses = if (folder == null) {
                emptyList()
            } else {
                try {
                    repository.listStatuses(folder)
                } catch (e: SecurityException) {
                    forgetFolder()
                    send(UiMessage(R.string.msg_folder_access_lost))
                    emptyList()
                } catch (e: Exception) {
                    send(UiMessage(R.string.msg_load_failed))
                    _uiState.value.statuses
                }
            }
            val saved = repository.listSaved()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statuses = statuses,
                    saved = saved,
                    savedNames = saved.mapTo(HashSet()) { s -> s.name }
                )
            }
        }
    }

    private fun refreshSaved() {
        viewModelScope.launch {
            val saved = repository.listSaved()
            _uiState.update { it.copy(saved = saved, savedNames = saved.mapTo(HashSet()) { s -> s.name }) }
        }
    }

    // ---------------------------------------------------------------------
    // Save and delete
    // ---------------------------------------------------------------------

    /** Saves a status to the gallery. [onSaved] runs on the main thread after a successful save. */
    fun save(status: Status, onSaved: (() -> Unit)? = null) {
        val state = _uiState.value
        if (state.isSaving(status)) return
        if (state.isSaved(status)) {
            send(UiMessage(R.string.msg_already_saved))
            return
        }
        _uiState.update { it.copy(savingNames = it.savingNames + status.name) }
        viewModelScope.launch {
            val ok = repository.saveStatus(status)
            _uiState.update { it.copy(savingNames = it.savingNames - status.name) }
            send(UiMessage(if (ok) R.string.msg_saved else R.string.msg_save_failed))
            if (ok) {
                refreshSaved()
                onSaved?.invoke()
            }
        }
    }

    /**
     * Starts deleting saved items. Returns a system confirmation dialog to launch on Android 11+;
     * otherwise deletes right away and returns null.
     */
    fun requestDelete(items: List<Status>): IntentSender? {
        val uris = items.map { it.uri }
        if (uris.isEmpty()) return null
        val request = try {
            repository.deleteRequest(uris)
        } catch (e: Exception) {
            null
        }
        if (request != null) return request
        viewModelScope.launch {
            val deleted = repository.deleteDirect(uris)
            send(UiMessage(R.string.msg_deleted, deleted))
            refreshSaved()
        }
        return null
    }

    /** Called after the Android 11+ delete dialog closes. */
    fun onDeleteConfirmed(confirmed: Boolean) {
        if (confirmed) send(UiMessage(R.string.msg_deleted_confirmed))
        refreshSaved()
    }

    private fun send(message: UiMessage) {
        _messages.trySend(message)
    }

    private fun migrateOldPreference() {
        val old = prefs.getString(OLD_KEY_TREE_URI, null) ?: return
        prefs.edit {
            putString(keyFor(StatusSource.WHATSAPP), old)
            remove(OLD_KEY_TREE_URI)
        }
    }

    private fun keyFor(source: StatusSource) = "tree_uri_${source.name}"

    private companion object {
        const val PREFS_NAME = "status_pocket_prefs"
        const val KEY_SOURCE = "selected_source"
        const val OLD_KEY_TREE_URI = "whatsapp_tree_uri"
    }
}
