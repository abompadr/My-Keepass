package com.example.keepassapp.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepassapp.data.model.KeePassEntry
import com.example.keepassapp.data.repository.KeePassRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EntryEditViewModel @Inject constructor(
    private val repository: KeePassRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val entryUuid: String? = savedStateHandle["uuid"]

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    private val _saveResult = MutableStateFlow<Result<KeePassEntry>?>(null)
    val saveResult: StateFlow<Result<KeePassEntry>?> = _saveResult

    fun save(entry: KeePassEntry) {
        viewModelScope.launch {
            _isSaving.value = true
            val savedEntry = entry.copy(uuid = entryUuid ?: entry.uuid)
            _saveResult.value = if (entryUuid != null) {
                repository.updateEntry(savedEntry).map { savedEntry }
            } else {
                repository.createEntry(entry).map { savedEntry }
            }
            _isSaving.value = false
        }
    }

    fun consumeSaveResult() {
        _saveResult.value = null
    }
}
