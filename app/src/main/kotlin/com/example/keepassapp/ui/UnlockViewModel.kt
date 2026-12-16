package com.example.keepassapp.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepassapp.data.LastDatabaseStore
import com.example.keepassapp.data.repository.DatabaseState
import com.example.keepassapp.data.repository.KeePassRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

private val INACTIVITY_TIMEOUT = 3.minutes

@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val repository: KeePassRepository,
    lastDatabaseStore: LastDatabaseStore,
) : ViewModel() {

    val databaseState: StateFlow<DatabaseState> = repository.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, DatabaseState.Locked)

    val lastDatabaseUri: StateFlow<Uri?> = lastDatabaseStore.lastUri
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var inactivityJob: Job? = null

    init {
        viewModelScope.launch {
            databaseState.collect { state ->
                if (state is DatabaseState.Unlocked) {
                    resetInactivityTimer()
                } else {
                    inactivityJob?.cancel()
                    inactivityJob = null
                }
            }
        }
    }

    fun resetInactivityTimer() {
        inactivityJob?.cancel()
        inactivityJob = viewModelScope.launch {
            delay(INACTIVITY_TIMEOUT)
            repository.lock()
        }
    }

    fun unlock(uri: Uri, password: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            repository.openDatabase(uri, password)
                .onFailure { onError(it.message ?: "Failed to open database") }
        }
    }

    fun createDatabase(uri: Uri, password: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            repository.createDatabase(uri, password)
                .onFailure { onError(it.message ?: "Failed to create database") }
        }
    }

    fun lock() {
        inactivityJob?.cancel()
        inactivityJob = null
        repository.lock()
    }
}
