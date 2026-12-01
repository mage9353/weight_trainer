package com.weighttrainer.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weighttrainer.app.ui.AppScreen
import com.weighttrainer.app.ui.MainViewModel
import com.weighttrainer.app.ui.screens.CategoryScreen
import com.weighttrainer.app.ui.screens.PermissionScreen
import com.weighttrainer.app.ui.screens.PlayerScreen
import com.weighttrainer.app.ui.screens.VideoListScreen
import com.weighttrainer.app.ui.theme.WeightTrainerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeightTrainerTheme {
                WeightTrainerApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun WeightTrainerApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionStatusChanged(granted || hasAllFilesAccess(context))
    }

    val requestStoragePermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            openAllFilesAccessSettings(context)
        } else {
            legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionStatusChanged(hasAllFilesAccess(context))
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionStatusChanged(hasAllFilesAccess(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!uiState.hasPermission) {
        PermissionScreen(
            folderPath = viewModel.getCurrentRootDir().absolutePath,
            onRequestPermission = requestStoragePermission
        )
        return
    }

    when (val screen = uiState.screen) {
        AppScreen.Categories -> {
            CategoryScreen(
                snapshot = uiState.snapshot,
                isLoading = uiState.isLoading,
                currentRootDir = viewModel.getCurrentRootDir(),
                storageRootDir = viewModel.getStorageRootDir(),
                dcimDir = viewModel.getDcimDir(),
                initialScroll = viewModel.getCategoryScroll(),
                onSaveScroll = viewModel::saveCategoryScroll,
                onListChildDirs = viewModel::listChildDirectories,
                onInspectDir = viewModel::inspectDirectory,
                onSelectCategory = viewModel::openCategory,
                onRefresh = viewModel::refreshLibrary,
                onSelectRootFolder = viewModel::updateRootFolder
            )
        }

        is AppScreen.VideoList -> {
            BackHandler { viewModel.navigateBack() }
            val category = uiState.currentCategory
            if (category != null) {
                VideoListScreen(
                    category = category,
                    initialScroll = viewModel.getVideoListScroll(category.name),
                    onSaveScroll = { idx, offset ->
                        viewModel.saveVideoListScroll(category.name, idx, offset)
                    },
                    onBack = { viewModel.navigateBack() },
                    onSelectVideo = viewModel::openVideo,
                    onDeleteVideo = viewModel::deleteVideo
                )
            } else {
                LaunchedEffect(screen) { viewModel.navigateBack() }
            }
        }

        is AppScreen.Player -> {
            val video = uiState.currentVideo
            if (video != null) {
                PlayerScreen(
                    video = video,
                    onBack = { viewModel.navigateBack() },
                    onSaveExerciseInfo = { muscles, method, posture ->
                        viewModel.updateExerciseInfo(video, muscles, method, posture)
                    },
                    onDeleteVideo = {
                        viewModel.deleteVideo(video)
                    }
                )
            } else {
                LaunchedEffect(screen) { viewModel.navigateBack() }
            }
        }
    }
}

private fun hasAllFilesAccess(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

private fun openAllFilesAccessSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val packageIntent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        runCatching {
            context.startActivity(packageIntent)
        }.onFailure {
            val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            context.startActivity(fallback)
        }
    }
}
