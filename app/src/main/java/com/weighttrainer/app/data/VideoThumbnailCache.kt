package com.weighttrainer.app.data

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class VideoThumbMeta(
    val bitmap: Bitmap?,
    val durationMs: Long
)

object VideoThumbnailCache {
    private val cache = object : LruCache<String, VideoThumbMeta>(60) {}

    fun getCached(file: File): VideoThumbMeta? = cache.get(file.absolutePath)

    fun evict(file: File) {
        cache.remove(file.absolutePath)
    }

    suspend fun load(file: File): VideoThumbMeta = withContext(Dispatchers.IO) {
        val key = file.absolutePath
        cache.get(key)?.let { return@withContext it }

        val retriever = MediaMetadataRetriever()
        val result = try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L

            val frameTimeUs = minOf(1_000_000L, (durationMs * 1000L) / 4L).coerceAtLeast(0L)
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    frameTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    320,
                    240
                )
            } else {
                retriever.getFrameAtTime(
                    frameTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            }
            VideoThumbMeta(bitmap = bitmap, durationMs = durationMs)
        } catch (_: Throwable) {
            VideoThumbMeta(bitmap = null, durationMs = 0L)
        } finally {
            runCatching { retriever.release() }
        }

        cache.put(key, result)
        result
    }
}
