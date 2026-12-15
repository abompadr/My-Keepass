package com.example.keepassapp.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class LastDatabaseStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lastUriKey = stringPreferencesKey("last_database_uri")

    val lastUri: Flow<Uri?> = context.dataStore.data
        .map { prefs -> prefs[lastUriKey]?.let { Uri.parse(it) } }

    suspend fun save(uri: Uri) {
        context.dataStore.edit { it[lastUriKey] = uri.toString() }
    }
}
