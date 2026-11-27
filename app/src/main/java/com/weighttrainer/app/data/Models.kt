package com.weighttrainer.app.data

import java.io.File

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
    val exerciseInfo: ExerciseInfo?
)

data class BodyPartCategory(
    val name: String,
    val folder: File,
    val videos: List<VideoItem>
)

data class LibrarySnapshot(
    val rootDir: File,
    val rootExists: Boolean,
    val csvFileName: String?,
    val categories: List<BodyPartCategory>,
    val totalVideos: Int
)
