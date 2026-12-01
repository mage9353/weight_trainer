package com.weighttrainer.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.weighttrainer.app.data.BodyPartCategory
import com.weighttrainer.app.data.DirectoryEntry
import com.weighttrainer.app.data.LibrarySnapshot
import com.weighttrainer.app.data.VideoItem
import com.weighttrainer.app.data.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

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
    val errorMessage: String? = null,
    val statusMessage: String? = null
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

    // Preserved scroll positions across screen transitions
    private var categoryScrollPosition: Pair<Int, Int> = 0 to 0
    private val videoListScrollPositions = HashMap<String, Pair<Int, Int>>()

    fun getStorageRootDir(): File = repository.getStorageRootDir()

    fun getDcimDir(): File = repository.getDcimDir()

    fun getCurrentRootDir(): File = repository.getRootDir()

    fun listChildDirectories(dir: File): List<DirectoryEntry> = repository.listChildDirectories(dir)

    fun inspectDirectory(dir: File): DirectoryEntry = repository.inspectDirectory(dir)

    fun getCategoryScroll(): Pair<Int, Int> = categoryScrollPosition

    fun saveCategoryScroll(index: Int, offset: Int) {
        categoryScrollPosition = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun getVideoListScroll(categoryName: String): Pair<Int, Int> =
        videoListScrollPositions[categoryName] ?: (0 to 0)

    fun saveVideoListScroll(categoryName: String, index: Int, offset: Int) {
        videoListScrollPositions[categoryName] = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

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

    fun updateRootFolder(dir: File) {
        repository.setCustomRootPath(dir.absolutePath)
        categoryScrollPosition = 0 to 0
        videoListScrollPositions.clear()
        _uiState.update {
            it.copy(
                screen = AppScreen.Categories,
                statusMessage = "폴더 설정됨: ${dir.name}"
            )
        }
        if (_uiState.value.hasPermission) {
            refreshLibrary()
        }
    }

    fun updateExerciseInfo(
        video: VideoItem,
        targetMuscles: String,
        method: String,
        postureCorrections: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.updateVideoInfo(
                    video = video,
                    targetMuscles = targetMuscles,
                    method = method,
                    postureCorrections = postureCorrections
                )
                repository.loadLibrary()
            }.onSuccess { updatedSnapshot ->
                _uiState.update { state ->
                    state.copy(
                        snapshot = updatedSnapshot,
                        statusMessage = "수정된 내용이 CSV에 저장되었습니다."
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        statusMessage = "CSV 저장 실패: ${err.localizedMessage ?: "알 수 없는 오류"}"
                    )
                }
            }
        }
    }

    fun deleteVideo(video: VideoItem) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val csvUpdated = repository.deleteVideoAndCsvRow(video)
                val updatedSnapshot = repository.loadLibrary()
                updatedSnapshot to csvUpdated
            }.onSuccess { (updatedSnapshot, csvUpdated) ->
                _uiState.update { state ->
                    val remainingCategory = updatedSnapshot.categories.firstOrNull {
                        it.name == video.categoryName
                    }
                    val nextScreen = when (val cur = state.screen) {
                        is AppScreen.Player -> {
                            if (cur.videoPath == video.file.absolutePath) {
                                if (remainingCategory != null) {
                                    AppScreen.VideoList(video.categoryName)
                                } else {
                                    AppScreen.Categories
                                }
                            } else {
                                cur
                            }
                        }
                        is AppScreen.VideoList -> {
                            if (cur.categoryName == video.categoryName && remainingCategory == null) {
                                AppScreen.Categories
                            } else {
                                cur
                            }
                        }
                        AppScreen.Categories -> AppScreen.Categories
                    }
                    val msg = if (csvUpdated) {
                        "영상과 CSV 항목이 삭제되었습니다."
                    } else {
                        "영상 파일이 삭제되었습니다."
                    }
                    state.copy(
                        snapshot = updatedSnapshot,
                        screen = nextScreen,
                        statusMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        statusMessage = "삭제 실패: ${err.localizedMessage ?: "알 수 없는 오류"}"
                    )
                }
            }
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
