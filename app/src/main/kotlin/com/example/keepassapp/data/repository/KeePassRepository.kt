package com.example.keepassapp.data.repository

import android.content.Context
import android.net.Uri
import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.decode
import app.keemobile.kotpass.database.getEntries
import app.keemobile.kotpass.models.Entry
import com.example.keepassapp.data.model.KeePassEntry
import com.example.keepassapp.data.model.KeePassGroup
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed class DatabaseState {
    object Locked : DatabaseState()
    object Unlocked : DatabaseState()
    data class Error(val message: String) : DatabaseState()
}

@Singleton
class KeePassRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var database: KeePassDatabase? = null
    private var databaseUri: Uri? = null

    private val _state = MutableStateFlow<DatabaseState>(DatabaseState.Locked)
    val state: StateFlow<DatabaseState> = _state

    suspend fun openDatabase(uri: Uri, masterPassword: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("Cannot open file")
                val credentials = Credentials.from(EncryptedValue.fromString(masterPassword))
                database = KeePassDatabase.decode(stream, credentials)
                databaseUri = uri
                _state.value = DatabaseState.Unlocked
            }
        }

    fun lock() {
        database = null
        _state.value = DatabaseState.Locked
    }

    fun getAllEntries(): List<KeePassEntry> {
        val db = database ?: return emptyList()
        return db.getEntries { true }
            .flatMap { (group, entries) ->
                entries.map { it.toModel(group.name) }
            }
    }

    fun searchEntries(query: String): List<KeePassEntry> {
        if (query.isBlank()) return getAllEntries()
        val lower = query.lowercase()
        return getAllEntries().filter { entry ->
            entry.title.lowercase().contains(lower) ||
                entry.username.lowercase().contains(lower) ||
                entry.url.lowercase().contains(lower)
        }
    }

    fun findEntriesForPackage(packageName: String): List<KeePassEntry> {
        return getAllEntries().filter { entry ->
            entry.url.contains(packageName, ignoreCase = true) ||
                entry.title.contains(packageName.substringAfterLast('.'), ignoreCase = true)
        }
    }

    fun findEntriesForDomain(domain: String): List<KeePassEntry> {
        return getAllEntries().filter { entry ->
            entry.url.contains(domain, ignoreCase = true)
        }
    }

    private fun Entry.toModel(groupName: String): KeePassEntry =
        KeePassEntry(
            uuid = uuid.toString(),
            title = fields.title?.content ?: "",
            username = fields.userName?.content ?: "",
            password = fields.password?.content ?: "",
            url = fields.url?.content ?: fields["URL"]?.content ?: "",
            notes = fields.notes?.content ?: "",
            groupName = groupName,
        )
}
