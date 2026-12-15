package com.example.keepassapp.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepassapp.data.LastDatabaseStore
import com.example.keepassapp.data.repository.DatabaseState
import com.example.keepassapp.data.repository.KeePassRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val repository: KeePassRepository,
    lastDatabaseStore: LastDatabaseStore,
) : ViewModel() {

    val databaseState: StateFlow<DatabaseState> = repository.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, DatabaseState.Locked)

    val lastDatabaseUri: StateFlow<Uri?> = lastDatabaseStore.lastUri
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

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

    fun lock() = repository.lock()
}
