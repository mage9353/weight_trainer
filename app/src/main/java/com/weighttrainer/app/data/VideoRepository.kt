package com.weighttrainer.app.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import java.io.File

data class DirectoryEntry(
    val file: File,
    val subFolderCount: Int,
    val directVideoCount: Int,
    val hasCsv: Boolean
)

object NaturalOrderComparator : Comparator<String> {
    private val chunkRegex = Regex("(\\d+|\\D+)")

    override fun compare(a: String, b: String): Int {
        val chunksA = chunkRegex.findAll(a).map { it.value }.toList()
        val chunksB = chunkRegex.findAll(b).map { it.value }.toList()
        val count = minOf(chunksA.size, chunksB.size)
        for (i in 0 until count) {
            val partA = chunksA[i]
            val partB = chunksB[i]
            val numA = partA.toBigIntegerOrNull()
            val numB = partB.toBigIntegerOrNull()
            val cmp = if (numA != null && numB != null) {
                numA.compareTo(numB)
            } else {
                partA.compareTo(partB, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return chunksA.size.compareTo(chunksB.size)
    }
}

class VideoRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getStorageRootDir(): File = Environment.getExternalStorageDirectory()

    fun getDcimDir(): File =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)

    fun getDefaultRootDir(): File {
        val dcim = getDcimDir()
        val candidates = listOf(
            File(dcim, "PT 영상 분석"),
            File(dcim, "PT 영상분류"),
            File(dcim, "PT 영상")
        )
        candidates.firstOrNull { it.exists() && it.isDirectory }?.let { return it }

        // Auto-detect any DCIM subfolder containing a sorted_report CSV
        val detected = dcim.listFiles()
            ?.firstOrNull { dir ->
                dir.isDirectory && !dir.name.startsWith(".") && findCsvFile(dir) != null
            }
        return detected ?: candidates.first()
    }

    fun getRootDir(): File {
        val saved = prefs.getString(KEY_ROOT_PATH, null)?.trim()
        return if (!saved.isNullOrEmpty()) File(saved) else getDefaultRootDir()
    }

    fun setCustomRootPath(path: String?) {
        val trimmed = path?.trim()
        if (trimmed.isNullOrEmpty()) {
            prefs.edit().remove(KEY_ROOT_PATH).apply()
        } else {
            prefs.edit().putString(KEY_ROOT_PATH, trimmed).apply()
        }
    }

    fun inspectDirectory(dir: File): DirectoryEntry {
        val children = dir.listFiles().orEmpty()
        val subDirs = children.count { it.isDirectory && !it.name.startsWith(".") }
        val videos = children.count { isVideoFile(it) }
        val hasCsv = children.any { it.isFile && it.extension.equals("csv", ignoreCase = true) }
        return DirectoryEntry(
            file = dir,
            subFolderCount = subDirs,
            directVideoCount = videos,
            hasCsv = hasCsv
        )
    }

    fun listChildDirectories(dir: File): List<DirectoryEntry> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
            ?.map { inspectDirectory(it) }
            .orEmpty()
    }

    fun findCsvFile(rootDir: File): File? {
        if (!rootDir.exists() || !rootDir.isDirectory) return null
        val preferred = File(rootDir, PREFERRED_CSV_NAME)
        if (preferred.exists() && preferred.isFile) return preferred

        val files = rootDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("csv", ignoreCase = true) }
            .orEmpty()
        if (files.isEmpty()) return null

        val sortedReports = files.filter { it.name.startsWith("sorted_report_", ignoreCase = true) }
        if (sortedReports.isNotEmpty()) {
            return sortedReports.maxByOrNull { it.name }
        }
        return files.maxByOrNull { it.lastModified() }
    }

    fun loadLibrary(rootDir: File = getRootDir()): LibrarySnapshot {
        if (!rootDir.exists() || !rootDir.isDirectory) {
            return LibrarySnapshot(
                rootDir = rootDir,
                rootExists = false,
                csvFileName = null,
                categories = emptyList(),
                exerciseGroups = emptyList(),
                totalVideos = 0
            )
        }

        val csvFile = findCsvFile(rootDir)
        val csvIndex = if (csvFile != null) {
            runCatching { CsvParser.parseFile(csvFile) }.getOrDefault(CsvExerciseIndex.EMPTY)
        } else {
            CsvExerciseIndex.EMPTY
        }

        val subDirs = rootDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
            .orEmpty()

        val allVideos = mutableListOf<VideoItem>()
        for (dir in subDirs) {
            val videoFiles = dir.listFiles()
                ?.filter { isVideoFile(it) }
                ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
                .orEmpty()

            for (file in videoFiles) {
                allVideos += VideoItem(
                    file = file,
                    categoryName = dir.name,
                    displayName = file.nameWithoutExtension,
                    exerciseInfo = csvIndex.find(dir.name, file.name)
                )
            }
        }

        val rootVideos = rootDir.listFiles()
            ?.filter { isVideoFile(it) }
            ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
            .orEmpty()

        for (file in rootVideos) {
            allVideos += VideoItem(
                file = file,
                categoryName = "기타",
                displayName = file.nameWithoutExtension,
                exerciseInfo = csvIndex.find("", file.name)
            )
        }

        // Group videos by CSV main target body parts (a video can appear in multiple body parts)
        val byBodyPartMap = LinkedHashMap<String, MutableList<VideoItem>>()
        for (video in allVideos) {
            for (part in video.bodyParts) {
                byBodyPartMap.getOrPut(part) { mutableListOf() }.add(video)
            }
        }

        val categories = byBodyPartMap.entries
            .sortedWith(
                compareBy<Map.Entry<String, MutableList<VideoItem>>> {
                    BodyPartClassifier.sortOrderKey(it.key)
                }.thenBy(NaturalOrderComparator) { it.key }
            )
            .map { (partName, partVideos) ->
                val sortedVideos = partVideos.sortedWith(
                    compareBy<VideoItem> { it.categoryName != partName }
                        .thenBy(NaturalOrderComparator) { it.displayName }
                )
                BodyPartCategory(
                    name = partName,
                    videos = sortedVideos
                )
            }

        val exerciseGroups = allVideos
            .groupBy { it.normalizedExerciseName }
            .entries
            .sortedWith(compareBy(NaturalOrderComparator) { it.key })
            .map { (exerciseName, groupVideos) ->
                val sortedVideos = groupVideos.sortedWith(
                    compareBy<VideoItem, String>(NaturalOrderComparator) {
                        it.bodyParts.firstOrNull().orEmpty()
                    }.thenBy(NaturalOrderComparator) { it.displayName }
                )
                val bodyParts = sortedVideos
                    .flatMap { it.bodyParts }
                    .distinct()
                    .sortedWith(
                        compareBy<String> { BodyPartClassifier.sortOrderKey(it) }
                            .thenBy(NaturalOrderComparator) { it }
                    )
                ExerciseGroup(
                    name = exerciseName,
                    bodyParts = bodyParts,
                    videos = sortedVideos
                )
            }

        return LibrarySnapshot(
            rootDir = rootDir,
            rootExists = true,
            csvFileName = csvFile?.name,
            categories = categories,
            exerciseGroups = exerciseGroups,
            totalVideos = allVideos.size
        )
    }

    fun renameExerciseGroup(videos: List<VideoItem>, newGroupName: String) {
        val cleanName = newGroupName.trim()
        require(cleanName.isNotEmpty()) { "운동 분류명을 입력해 주세요." }
        val rootDir = getRootDir()
        val csvFile = findCsvFile(rootDir) ?: File(rootDir, PREFERRED_CSV_NAME)
        val targets = videos.map { it.categoryName to it.file.name }
        CsvParser.renameExerciseGroup(
            csvFile = csvFile,
            targets = targets,
            newGroupName = cleanName
        )
    }

    fun renameVideoAndExercise(
        video: VideoItem,
        newDisplayName: String,
        newExerciseName: String
    ): File {
        return updateVideoAllFields(
            video = video,
            newDisplayName = newDisplayName,
            newExerciseName = newExerciseName,
            targetMuscles = null,
            method = null,
            postureCorrections = null
        )
    }

    fun updateVideoAllFields(
        video: VideoItem,
        newDisplayName: String,
        newExerciseName: String?,
        targetMuscles: String?,
        method: String?,
        postureCorrections: String?
    ): File {
        val finalFile = renameVideoFileIfNeeded(video, newDisplayName)
        val cleanExercise = newExerciseName?.trim()
        val exerciseChanged = !cleanExercise.isNullOrEmpty() &&
            cleanExercise != video.normalizedExerciseName
        val rootDir = getRootDir()
        val csvFile = findCsvFile(rootDir) ?: File(rootDir, PREFERRED_CSV_NAME)

        CsvParser.updateVideoMetadata(
            csvFile = csvFile,
            folderName = video.categoryName,
            oldFileName = video.file.name,
            newFileName = finalFile.name,
            exerciseName = if (exerciseChanged) cleanExercise else null,
            customGroupName = if (exerciseChanged) cleanExercise else null,
            targetMuscles = targetMuscles,
            method = method,
            postureCorrections = postureCorrections
        )
        return finalFile
    }

    private fun renameVideoFileIfNeeded(video: VideoItem, rawNewDisplayName: String): File {
        val ext = video.file.extension
        var base = rawNewDisplayName.trim()
        if (ext.isNotEmpty() && base.endsWith(".$ext", ignoreCase = true)) {
            base = base.dropLast(ext.length + 1).trim()
        }
        require(base.isNotEmpty()) { "영상 이름을 입력해 주세요." }
        require(base.none { it in INVALID_FILENAME_CHARS }) {
            "파일 이름에 사용할 수 없는 문자가 포함되어 있습니다 (/ \\ : * ? \" < > |)"
        }

        val newFileName = if (ext.isNotEmpty()) "$base.$ext" else base
        if (newFileName == video.file.name) {
            return video.file
        }

        val parentDir = video.file.parentFile
            ?: throw IllegalStateException("영상 폴더를 찾을 수 없습니다.")
        val targetFile = File(parentDir, newFileName)

        if (targetFile.exists() && !targetFile.absolutePath.equals(video.file.absolutePath, ignoreCase = true)) {
            throw IllegalStateException("같은 이름의 영상 파일이 이미 존재합니다: $newFileName")
        }

        val oldPath = video.file.absolutePath
        val renamed = video.file.renameTo(targetFile)
        if (!renamed) {
            throw IllegalStateException("영상 파일 이름을 변경하지 못했습니다: $newFileName")
        }

        VideoThumbnailCache.evict(video.file)
        runCatching {
            MediaScannerConnection.scanFile(
                appContext,
                arrayOf(oldPath, targetFile.absolutePath),
                null,
                null
            )
        }
        return targetFile
    }

    fun deleteVideoAndCsvRow(video: VideoItem): Boolean {
        val fileDeleted = if (video.file.exists()) {
            video.file.delete()
        } else {
            true
        }
        if (!fileDeleted && video.file.exists()) {
            throw IllegalStateException("영상 파일을 삭제할 수 없습니다: ${video.file.name}")
        }

        VideoThumbnailCache.evict(video.file)
        runCatching {
            MediaScannerConnection.scanFile(
                appContext,
                arrayOf(video.file.absolutePath),
                null,
                null
            )
        }

        val rootDir = getRootDir()
        val csvFile = findCsvFile(rootDir)
        return if (csvFile != null) {
            CsvParser.deleteExerciseRow(csvFile, video.categoryName, video.file.name)
        } else {
            false
        }
    }

    private fun isVideoFile(file: File): Boolean {
        if (!file.isFile || file.name.startsWith(".")) return false
        return file.extension.lowercase() in VIDEO_EXTENSIONS
    }

    companion object {
        private const val PREFS_NAME = "weight_trainer_prefs"
        private const val KEY_ROOT_PATH = "custom_root_path"
        const val PREFERRED_CSV_NAME = "sorted_report_20261127_174408.csv"
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "webm", "3gp", "m4v", "avi")
        private val INVALID_FILENAME_CHARS = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')
    }
}
