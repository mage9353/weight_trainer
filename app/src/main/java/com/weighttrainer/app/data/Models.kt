package com.weighttrainer.app.data

import java.io.File

enum class BrowseMode {
    BY_BODY_PART,
    BY_EXERCISE
}

data class ExerciseInfo(
    val folder: String,
    val fileName: String,
    val originalFileName: String = "",
    val equipment: String = "",
    val exerciseName: String = "",
    val targetMuscles: String = "",
    val method: String = "",
    val postureCorrections: String = ""
)

data class VideoItem(
    val file: File,
    val categoryName: String,
    val displayName: String,
    val exerciseInfo: ExerciseInfo?,
    val normalizedExerciseName: String = ExerciseNameNormalizer.normalize(
        exerciseInfo?.exerciseName,
        displayName
    )
)

data class BodyPartCategory(
    val name: String,
    val folder: File,
    val videos: List<VideoItem>
)

data class ExerciseGroup(
    val name: String,
    val bodyParts: List<String>,
    val videos: List<VideoItem>
)

data class LibrarySnapshot(
    val rootDir: File,
    val rootExists: Boolean,
    val csvFileName: String?,
    val categories: List<BodyPartCategory>,
    val exerciseGroups: List<ExerciseGroup>,
    val totalVideos: Int
)
