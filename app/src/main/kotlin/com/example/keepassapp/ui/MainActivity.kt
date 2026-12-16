package com.example.keepassapp.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.keepassapp.data.model.KeePassEntry
import com.example.keepassapp.data.repository.DatabaseState
import com.example.keepassapp.ui.screens.CreateDatabaseScreen
import com.example.keepassapp.ui.screens.EntryDetailScreen
import com.example.keepassapp.ui.screens.EntryEditScreen
import com.example.keepassapp.ui.screens.EntryListScreen
import com.example.keepassapp.ui.screens.UnlockScreen
import com.example.keepassapp.ui.theme.KeePassTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KeePassApp() }
    }
}

@Composable
fun KeePassApp() {
    KeePassTheme {
        val navController = rememberNavController()
        val unlockViewModel: UnlockViewModel = hiltViewModel()
        val dbState by unlockViewModel.databaseState.collectAsState()
        val lastDatabaseUri by unlockViewModel.lastDatabaseUri.collectAsState()

        var errorMessage by remember { mutableStateOf<String?>(null) }
        var selectedEntry by remember { mutableStateOf<KeePassEntry?>(null) }
        var showCreateDatabase by remember { mutableStateOf(false) }

        LaunchedEffect(dbState) {
            if (dbState is DatabaseState.Unlocked) showCreateDatabase = false
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(dbState) {
                    if (dbState is DatabaseState.Unlocked) {
                        awaitEachGesture {
                            awaitPointerEvent(PointerEventPass.Initial)
                            unlockViewModel.resetInactivityTimer()
                        }
                    }
                },
        ) {
            when (dbState) {
                is DatabaseState.Locked, is DatabaseState.Error -> {
                    if (showCreateDatabase) {
                        CreateDatabaseScreen(
                            onCreate = { uri, password ->
                                errorMessage = null
                                unlockViewModel.createDatabase(uri, password) { msg ->
                                    errorMessage = msg
                                }
                            },
                            onBack = {
                                showCreateDatabase = false
                                errorMessage = null
                            },
                            errorMessage = errorMessage,
                        )
                    } else {
                        UnlockScreen(
                            onUnlock = { uri, password ->
                                errorMessage = null
                                unlockViewModel.unlock(uri, password) { msg -> errorMessage = msg }
                            },
                            onCreateNew = {
                                errorMessage = null
                                showCreateDatabase = true
                            },
                            errorMessage = errorMessage,
                            initialUri = lastDatabaseUri,
                        )
                    }
                }

                is DatabaseState.Unlocked -> {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()

                    NavHost(navController = navController, startDestination = "entries") {
                        composable("entries") {
                            val entryListViewModel: EntryListViewModel = hiltViewModel()

                            LaunchedEffect(navBackStackEntry) {
                                if (navBackStackEntry?.destination?.route == "entries") {
                                    entryListViewModel.loadEntries()
                                }
                            }

                            EntryListScreen(
                                onEntryClick = { entry ->
                                    selectedEntry = entry
                                    navController.navigate("detail")
                                },
                                onLock = { unlockViewModel.lock() },
                                onChangeDatabase = {
                                    unlockViewModel.lock()
                                    errorMessage = null
                                },
                                onCreateEntry = { navController.navigate("create") },
                                viewModel = entryListViewModel,
                            )
                        }
                        composable("detail") {
                            selectedEntry?.let { entry ->
                                val entriesBackStackEntry = remember(navController) {
                                    navController.getBackStackEntry("entries")
                                }
                                val entryListViewModel: EntryListViewModel = hiltViewModel(entriesBackStackEntry)
                                EntryDetailScreen(
                                    entry = entry,
                                    onBack = { navController.popBackStack() },
                                    onEdit = { navController.navigate("edit/${entry.uuid}") },
                                    onDelete = {
                                        entryListViewModel.deleteEntry(entry.uuid) { /* errors shown by VM */ }
                                        navController.popBackStack("entries", inclusive = false)
                                    },
                                )
                            }
                        }
                        composable(
                            "edit/{uuid}",
                            arguments = listOf(navArgument("uuid") { type = NavType.StringType }),
                        ) {
                            EntryEditScreen(
                                initialEntry = selectedEntry,
                                onBack = { navController.popBackStack() },
                                onSaved = { savedEntry ->
                                    selectedEntry = savedEntry
                                    navController.popBackStack()
                                },
                            )
                        }
                        composable("create") {
                            EntryEditScreen(
                                initialEntry = null,
                                onBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
