package com.weighttrainer.app.data

import android.content.Context
import android.os.Environment
import java.io.File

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

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDefaultRootDir(): File {
        val dcim = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        return File(dcim, DEFAULT_SUBFOLDER)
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

    fun findCsvFile(rootDir: File): File? {
        if (!rootDir.exists() || !rootDir.isDirectory) return null
        val preferred = File(rootDir, PREFERRED_CSV_NAME)
        if (preferred.exists() && preferred.isFile) return preferred

        val files = rootDir.listFiles()?.filter { it.isFile && it.extension.equals("csv", ignoreCase = true) }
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

        val categories = mutableListOf<BodyPartCategory>()
        for (dir in subDirs) {
            val videoFiles = dir.listFiles()
                ?.filter { isVideoFile(it) }
                ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
                .orEmpty()

            if (videoFiles.isEmpty()) continue

            val items = videoFiles.map { file ->
                VideoItem(
                    file = file,
                    categoryName = dir.name,
                    displayName = file.nameWithoutExtension,
                    exerciseInfo = csvIndex.find(dir.name, file.name)
                )
            }
            categories += BodyPartCategory(
                name = dir.name,
                folder = dir,
                videos = items
            )
        }

        // Also surface videos directly inside rootDir if any exist
        val rootVideos = rootDir.listFiles()
            ?.filter { isVideoFile(it) }
            ?.sortedWith(compareBy(NaturalOrderComparator) { it.name })
            .orEmpty()

        if (rootVideos.isNotEmpty()) {
            val items = rootVideos.map { file ->
                VideoItem(
                    file = file,
                    categoryName = "기타",
                    displayName = file.nameWithoutExtension,
                    exerciseInfo = csvIndex.find("", file.name)
                )
            }
            categories += BodyPartCategory(
                name = "기타",
                folder = rootDir,
                videos = items
            )
        }

        return LibrarySnapshot(
            rootDir = rootDir,
            rootExists = true,
            csvFileName = csvFile?.name,
            categories = categories,
            totalVideos = categories.sumOf { it.videos.size }
        )
    }

    private fun isVideoFile(file: File): Boolean {
        if (!file.isFile || file.name.startsWith(".")) return false
        return file.extension.lowercase() in VIDEO_EXTENSIONS
    }

    companion object {
        private const val PREFS_NAME = "weight_trainer_prefs"
        private const val KEY_ROOT_PATH = "custom_root_path"
        const val DEFAULT_SUBFOLDER = "PT 영상분류"
        const val PREFERRED_CSV_NAME = "sorted_report_20261127_174408.csv"
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "webm", "3gp", "m4v", "avi")
    }
}
