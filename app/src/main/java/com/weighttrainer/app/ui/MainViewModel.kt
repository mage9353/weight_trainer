package com.weighttrainer.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.weighttrainer.app.data.BodyPartCategory
import com.weighttrainer.app.data.BrowseMode
import com.weighttrainer.app.data.DirectoryEntry
import com.weighttrainer.app.data.ExerciseGroup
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
    data object Home : AppScreen
    data class VideoList(val mode: BrowseMode, val groupName: String) : AppScreen
    data class Player(val mode: BrowseMode, val groupName: String, val videoPath: String) : AppScreen
}

data class MainUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val snapshot: LibrarySnapshot? = null,
    val browseMode: BrowseMode = BrowseMode.BY_BODY_PART,
    val screen: AppScreen = AppScreen.Home,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val currentGroupVideos: List<VideoItem>?
        get() {
            val (mode, groupName) = when (val s = screen) {
                is AppScreen.VideoList -> s.mode to s.groupName
                is AppScreen.Player -> s.mode to s.groupName
                AppScreen.Home -> return null
            }
            val snap = snapshot ?: return null
            return when (mode) {
                BrowseMode.BY_BODY_PART ->
                    snap.categories.firstOrNull { it.name == groupName }?.videos
                BrowseMode.BY_EXERCISE ->
                    snap.exerciseGroups.firstOrNull { it.name == groupName }?.videos
            }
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

    // Preserved scroll positions across screen transitions and browse modes
    private val homeScrollPositions = HashMap<BrowseMode, Pair<Int, Int>>()
    private val videoListScrollPositions = HashMap<Pair<BrowseMode, String>, Pair<Int, Int>>()

    fun getStorageRootDir(): File = repository.getStorageRootDir()

    fun getDcimDir(): File = repository.getDcimDir()

    fun getCurrentRootDir(): File = repository.getRootDir()

    fun listChildDirectories(dir: File): List<DirectoryEntry> = repository.listChildDirectories(dir)

    fun inspectDirectory(dir: File): DirectoryEntry = repository.inspectDirectory(dir)

    fun getHomeScroll(mode: BrowseMode): Pair<Int, Int> =
        homeScrollPositions[mode] ?: (0 to 0)

    fun saveHomeScroll(mode: BrowseMode, index: Int, offset: Int) {
        homeScrollPositions[mode] = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun getVideoListScroll(mode: BrowseMode, groupName: String): Pair<Int, Int> =
        videoListScrollPositions[mode to groupName] ?: (0 to 0)

    fun saveVideoListScroll(mode: BrowseMode, groupName: String, index: Int, offset: Int) {
        videoListScrollPositions[mode to groupName] =
            index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun setBrowseMode(mode: BrowseMode) {
        _uiState.update { it.copy(browseMode = mode) }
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
        homeScrollPositions.clear()
        videoListScrollPositions.clear()
        _uiState.update {
            it.copy(
                screen = AppScreen.Home,
                statusMessage = "폴더 설정됨: ${dir.name}"
            )
        }
        if (_uiState.value.hasPermission) {
            refreshLibrary()
        }
    }

    fun renameExerciseGroup(group: ExerciseGroup, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == group.name) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.renameExerciseGroup(group.videos, trimmed)
                repository.loadLibrary()
            }.onSuccess { updatedSnapshot ->
                _uiState.update { state ->
                    state.copy(
                        snapshot = updatedSnapshot,
                        statusMessage = "운동 분류명이 '$trimmed'(으)로 변경되었습니다."
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        statusMessage = "분류명 수정 실패: ${err.localizedMessage ?: "알 수 없는 오류"}"
                    )
                }
            }
        }
    }

    fun renameVideoAndExercise(
        video: VideoItem,
        newDisplayName: String,
        newExerciseName: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.renameVideoAndExercise(
                    video = video,
                    newDisplayName = newDisplayName,
                    newExerciseName = newExerciseName
                )
                repository.loadLibrary()
            }.onSuccess { updatedSnapshot ->
                _uiState.update { state ->
                    val nextScreen = when (val cur = state.screen) {
                        is AppScreen.VideoList -> {
                            val stillExists = when (cur.mode) {
                                BrowseMode.BY_BODY_PART ->
                                    updatedSnapshot.categories.any { it.name == cur.groupName && it.videos.isNotEmpty() }
                                BrowseMode.BY_EXERCISE ->
                                    updatedSnapshot.exerciseGroups.any { it.name == cur.groupName && it.videos.isNotEmpty() }
                            }
                            if (stillExists) cur else AppScreen.Home
                        }
                        else -> cur
                    }
                    state.copy(
                        snapshot = updatedSnapshot,
                        screen = nextScreen,
                        statusMessage = "영상 이름과 운동명이 저장되었습니다."
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        statusMessage = "수정 실패: ${err.localizedMessage ?: "알 수 없는 오류"}"
                    )
                }
            }
        }
    }

    fun updateExerciseInfo(
        video: VideoItem,
        newDisplayName: String,
        newExerciseName: String,
        targetMuscles: String,
        method: String,
        postureCorrections: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val finalFile = repository.updateVideoAllFields(
                    video = video,
                    newDisplayName = newDisplayName,
                    newExerciseName = newExerciseName,
                    targetMuscles = targetMuscles,
                    method = method,
                    postureCorrections = postureCorrections
                )
                val updatedSnapshot = repository.loadLibrary()
                finalFile to updatedSnapshot
            }.onSuccess { (finalFile, updatedSnapshot) ->
                _uiState.update { state ->
                    val updatedVideo = updatedSnapshot.categories
                        .asSequence()
                        .flatMap { it.videos.asSequence() }
                        .firstOrNull { it.file.absolutePath == finalFile.absolutePath }

                    val nextScreen = when (val cur = state.screen) {
                        is AppScreen.Player -> {
                            if (cur.videoPath == video.file.absolutePath) {
                                val nextGroup = when (cur.mode) {
                                    BrowseMode.BY_EXERCISE ->
                                        updatedVideo?.normalizedExerciseName ?: cur.groupName
                                    BrowseMode.BY_BODY_PART -> {
                                        if (updatedVideo?.bodyParts?.contains(cur.groupName) == true) {
                                            cur.groupName
                                        } else {
                                            updatedVideo?.bodyParts?.firstOrNull() ?: cur.groupName
                                        }
                                    }
                                }
                                AppScreen.Player(cur.mode, nextGroup, finalFile.absolutePath)
                            } else {
                                cur
                            }
                        }
                        else -> cur
                    }

                    state.copy(
                        snapshot = updatedSnapshot,
                        screen = nextScreen,
                        statusMessage = "수정된 내용이 저장되었습니다."
                    )
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        statusMessage = "저장 실패: ${err.localizedMessage ?: "알 수 없는 오류"}"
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
                    fun hasRemainingVideos(mode: BrowseMode, groupName: String): Boolean {
                        return when (mode) {
                            BrowseMode.BY_BODY_PART ->
                                updatedSnapshot.categories.any { it.name == groupName && it.videos.isNotEmpty() }
                            BrowseMode.BY_EXERCISE ->
                                updatedSnapshot.exerciseGroups.any { it.name == groupName && it.videos.isNotEmpty() }
                        }
                    }

                    val nextScreen = when (val cur = state.screen) {
                        is AppScreen.Player -> {
                            if (cur.videoPath == video.file.absolutePath) {
                                if (hasRemainingVideos(cur.mode, cur.groupName)) {
                                    AppScreen.VideoList(cur.mode, cur.groupName)
                                } else {
                                    AppScreen.Home
                                }
                            } else {
                                cur
                            }
                        }
                        is AppScreen.VideoList -> {
                            if (!hasRemainingVideos(cur.mode, cur.groupName)) {
                                AppScreen.Home
                            } else {
                                cur
                            }
                        }
                        AppScreen.Home -> AppScreen.Home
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
        _uiState.update {
            it.copy(
                browseMode = BrowseMode.BY_BODY_PART,
                screen = AppScreen.VideoList(BrowseMode.BY_BODY_PART, category.name)
            )
        }
    }

    fun openExerciseGroup(group: ExerciseGroup) {
        _uiState.update {
            it.copy(
                browseMode = BrowseMode.BY_EXERCISE,
                screen = AppScreen.VideoList(BrowseMode.BY_EXERCISE, group.name)
            )
        }
    }

    fun openVideo(mode: BrowseMode, groupName: String, video: VideoItem) {
        _uiState.update {
            it.copy(screen = AppScreen.Player(mode, groupName, video.file.absolutePath))
        }
    }

    fun navigateBack(): Boolean {
        return when (val current = _uiState.value.screen) {
            is AppScreen.Player -> {
                _uiState.update {
                    it.copy(screen = AppScreen.VideoList(current.mode, current.groupName))
                }
                true
            }
            is AppScreen.VideoList -> {
                _uiState.update { it.copy(screen = AppScreen.Home) }
                true
            }
            AppScreen.Home -> false
        }
    }
}
