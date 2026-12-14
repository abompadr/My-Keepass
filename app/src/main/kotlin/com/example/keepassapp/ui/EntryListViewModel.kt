package com.example.keepassapp.ui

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
class EntryListViewModel @Inject constructor(
    private val repository: KeePassRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _entries = MutableStateFlow<List<KeePassEntry>>(emptyList())
    val entries: StateFlow<List<KeePassEntry>> = _entries

    init {
        loadEntries()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        _entries.value = repository.searchEntries(query)
    }

    fun loadEntries() {
        _entries.value = repository.getAllEntries()
    }

    fun deleteEntry(uuid: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.deleteEntry(uuid)
            if (result.isSuccess) {
                loadEntries()
            } else {
                onError(result.exceptionOrNull()?.message ?: "Delete failed")
            }
        }
    }
}
