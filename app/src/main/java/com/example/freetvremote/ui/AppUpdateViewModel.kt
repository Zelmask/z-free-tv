package com.example.freetvremote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.freetvremote.data.AppUpdateRepository
import com.example.freetvremote.model.AppUpdateSnapshot
import com.example.freetvremote.update.AppUpdateScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

data class AppUpdateUiState(
    val snapshot: AppUpdateSnapshot = AppUpdateSnapshot(),
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val actionFailed: Boolean = false
)

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppUpdateRepository(application)
    private val isChecking = MutableStateFlow(false)
    private val isDownloading = MutableStateFlow(false)
    private val actionFailed = MutableStateFlow(false)

    val uiState: StateFlow<AppUpdateUiState> = combine(
        repository.snapshotFlow,
        isChecking,
        isDownloading,
        actionFailed
    ) { snapshot, checking, downloading, failed ->
        AppUpdateUiState(snapshot, checking, downloading, failed)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppUpdateUiState()
    )

    init {
        viewModelScope.launch {
            repository.snapshotFlow
                .map { it.autoCheckEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    AppUpdateScheduler.setEnabled(getApplication(), enabled)
                }
        }
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoCheckEnabled(enabled) }
    }

    fun checkNow() {
        if (isChecking.value) return
        viewModelScope.launch {
            isChecking.value = true
            actionFailed.value = false
            try {
                repository.checkForUpdates()
            } catch (_: IOException) {
                actionFailed.value = true
            } finally {
                isChecking.value = false
            }
        }
    }

    fun downloadAndInstall(onApkReady: (File) -> Unit) {
        if (isDownloading.value) return
        viewModelScope.launch {
            isDownloading.value = true
            actionFailed.value = false
            try {
                onApkReady(repository.downloadLatestApk())
            } catch (_: IOException) {
                actionFailed.value = true
            } finally {
                isDownloading.value = false
            }
        }
    }
}
