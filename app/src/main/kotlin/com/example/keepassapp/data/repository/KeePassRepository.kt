package com.example.keepassapp.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import app.keemobile.kotpass.constants.BasicField
import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.decode
import app.keemobile.kotpass.database.encode
import app.keemobile.kotpass.models.Meta
import app.keemobile.kotpass.database.getEntries
import app.keemobile.kotpass.database.modifiers.modifyEntry
import app.keemobile.kotpass.database.modifiers.modifyGroup
import app.keemobile.kotpass.database.modifiers.removeEntry
import app.keemobile.kotpass.models.Entry
import app.keemobile.kotpass.models.EntryFields
import app.keemobile.kotpass.models.EntryValue
import app.keemobile.kotpass.models.TimeData
import com.example.keepassapp.data.LastDatabaseStore
import com.example.keepassapp.data.model.KeePassEntry
import com.example.keepassapp.data.model.KeePassGroup
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.UUID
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
    private val lastDatabaseStore: LastDatabaseStore,
) {
    private var database: KeePassDatabase? = null
    private var databaseUri: Uri? = null

    private val _state = MutableStateFlow<DatabaseState>(DatabaseState.Locked)
    val state: StateFlow<DatabaseState> = _state

    suspend fun openDatabase(uri: Uri, masterPassword: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                val stream = context.contentResolver.openInputStream(uri)
                    ?: error("Cannot open file")
                val credentials = Credentials.from(EncryptedValue.fromString(masterPassword))
                database = KeePassDatabase.decode(stream, credentials)
                databaseUri = uri
                lastDatabaseStore.save(uri)
                _state.value = DatabaseState.Unlocked
            }
        }

    suspend fun createDatabase(uri: Uri, masterPassword: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                val credentials = Credentials.from(EncryptedValue.fromString(masterPassword))
                database = KeePassDatabase.Ver4x.create(
                    rootName = "Root",
                    meta = Meta(),
                    credentials = credentials,
                )
                databaseUri = uri
                context.contentResolver.openOutputStream(uri, "wt")
                    ?.use { database!!.encode(it) }
                    ?: error("Cannot open output stream")
                lastDatabaseStore.save(uri)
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
            .sortedBy { it.title.lowercase() }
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

    suspend fun updateEntry(entry: KeePassEntry): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uuid = UUID.fromString(entry.uuid)
                database = database!!.modifyEntry(uuid) {
                    copy(fields = entry.toEntryFields())
                }
                saveDatabase()
            }
        }

    suspend fun createEntry(entry: KeePassEntry): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val newEntry = Entry(
                    uuid = UUID.randomUUID(),
                    fields = entry.toEntryFields(),
                    times = TimeData.create(),
                )
                val rootGroupUuid = database!!.content.group.uuid
                database = database!!.modifyGroup(rootGroupUuid) {
                    copy(entries = entries + newEntry)
                }
                saveDatabase()
            }
        }

    suspend fun deleteEntry(uuid: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                database = database!!.removeEntry(UUID.fromString(uuid))
                saveDatabase()
            }
        }

    private suspend fun saveDatabase() {
        val uri = databaseUri ?: error("No database URI")
        context.contentResolver.openOutputStream(uri, "wt")
            ?.use { database!!.encode(it) }
            ?: error("Cannot open output stream for database")
    }

    private fun KeePassEntry.toEntryFields() = EntryFields(
        mapOf(
            BasicField.Title() to EntryValue.Plain(title),
            BasicField.UserName() to EntryValue.Plain(username),
            BasicField.Password() to EntryValue.Encrypted(EncryptedValue.fromString(password)),
            BasicField.Url() to EntryValue.Plain(url),
            BasicField.Notes() to EntryValue.Plain(notes),
        ),
    )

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
