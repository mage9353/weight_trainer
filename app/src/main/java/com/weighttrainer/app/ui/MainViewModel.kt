package com.weighttrainer.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.weighttrainer.app.data.BodyPartCategory
import com.weighttrainer.app.data.LibrarySnapshot
import com.weighttrainer.app.data.VideoItem
import com.weighttrainer.app.data.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Categories : AppScreen
    data class VideoList(val categoryName: String) : AppScreen
    data class Player(val categoryName: String, val videoPath: String) : AppScreen
}

data class MainUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val snapshot: LibrarySnapshot? = null,
    val screen: AppScreen = AppScreen.Categories,
    val errorMessage: String? = null
) {
    val currentCategory: BodyPartCategory?
        get() {
            val name = when (val s = screen) {
                is AppScreen.VideoList -> s.categoryName
                is AppScreen.Player -> s.categoryName
                else -> null
            } ?: return null
            return snapshot?.categories?.firstOrNull { it.name == name }
        }

    val currentVideo: VideoItem?
        get() {
            val s = screen as? AppScreen.Player ?: return null
            return snapshot?.categories
                ?.asSequence()
                ?.flatMap { it.videos.asSequence() }
                ?.firstOrNull { it.file.absolutePath == s.videoPath }
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VideoRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun getDefaultRootPath(): String = repository.getDefaultRootDir().absolutePath

    fun getCurrentRootPath(): String = repository.getRootDir().absolutePath

    fun onPermissionStatusChanged(granted: Boolean) {
        val prev = _uiState.value.hasPermission
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted && (!prev || _uiState.value.snapshot == null)) {
            refreshLibrary()
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.loadLibrary()
            }.onSuccess { snapshot ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        snapshot = snapshot,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "폴더를 불러오지 못했습니다."
                    )
                }
            }
        }
    }

    fun updateRootPath(newPath: String?) {
        repository.setCustomRootPath(newPath)
        _uiState.update { it.copy(screen = AppScreen.Categories) }
        if (_uiState.value.hasPermission) {
            refreshLibrary()
        }
    }

    fun openCategory(category: BodyPartCategory) {
        _uiState.update { it.copy(screen = AppScreen.VideoList(category.name)) }
    }

    fun openVideo(video: VideoItem) {
        _uiState.update {
            it.copy(screen = AppScreen.Player(video.categoryName, video.file.absolutePath))
        }
    }

    fun navigateBack(): Boolean {
        return when (val current = _uiState.value.screen) {
            is AppScreen.Player -> {
                _uiState.update { it.copy(screen = AppScreen.VideoList(current.categoryName)) }
                true
            }
            is AppScreen.VideoList -> {
                _uiState.update { it.copy(screen = AppScreen.Categories) }
                true
            }
            AppScreen.Categories -> false
        }
    }
}
