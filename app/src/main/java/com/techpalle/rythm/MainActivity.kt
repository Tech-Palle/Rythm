package com.techpalle.rythm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.techpalle.rythm.ui.library.LibraryEvent
import com.techpalle.rythm.ui.library.LibraryScreen
import com.techpalle.rythm.ui.library.LibraryViewModel
import com.techpalle.rythm.ui.theme.RythmTheme

class MainActivity : ComponentActivity() {

    private val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    private var libraryViewModel: LibraryViewModel? = null

    private val requestStorage = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        libraryViewModel?.onEvent(LibraryEvent.PermissionResult(granted))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as RythmApp).container

        setContent {
            RythmTheme {
                val viewModel: LibraryViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            return LibraryViewModel(
                                repository = container.musicRepository,
                                hasPermission = {
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        storagePermission,
                                    ) == PackageManager.PERMISSION_GRANTED
                                },
                            ) as T
                        }
                    },
                )
                libraryViewModel = viewModel
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            storagePermission,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        requestStorage.launch(storagePermission)
                    }
                }

                LibraryScreen(
                    state = uiState,
                    onEvent = viewModel::onEvent,
                    onSongClick = { /* Wired to MediaController in M2. */ },
                    onOpenSettings = { openAppSettings() },
                )
            }
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        runCatching { startActivity(intent) }
    }
}
