package com.torbox.manager.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.FileInputStream

/**
 * Exports a clipped range of a (remote) video to an MP4 in Downloads using
 * Media3 Transformer 1.5.1.
 *
 * Clipping API note for 1.5.1: [MediaItem.ClippingConfiguration] is attached
 * to the [MediaItem] itself (the old EditedMediaItem.ClippingConfiguration
 * location was moved), and [EditedMediaItem] wraps that clipped item.
 *
 * The export first lands in a cache file, then is copied into the public
 * Downloads collection via MediaStore (API 29+, no storage permission), or
 * into the app-specific external Downloads folder on API 26–28.
 *
 * All public methods must be called on the main thread (Transformer requires
 * a Looper); callbacks are delivered on the main thread.
 */
@UnstableApi
class ClipExporter(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var transformer: Transformer? = null
    private var cacheFile: File? = null
    private var finished = true
    private var cancelled = false
    private var completed = false

    private var progressRunnable: Runnable? = null

    val isExporting: Boolean get() = !finished

    /**
     * Starts an export. [onProgress] receives 0–100. Exactly one of
     * [onSuccess] (with a human-readable destination, e.g. "Downloads/x.mp4"
     * or an absolute path on old Android) or [onError] (with the real error
     * message) is called, unless [cancel] is invoked first, in which case
     * neither fires.
     */
    fun export(
        url: String,
        title: String,
        startMs: Long,
        endMs: Long,
        onProgress: (Int) -> Unit,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        cancelInternal()
        finished = false
        cancelled = false
        completed = false

        val outDir = File(appContext.cacheDir, "clips").apply { mkdirs() }
        val outFile = File(outDir, "clip_${System.currentTimeMillis()}.mp4")
        cacheFile = outFile
        val fileName = clipFileName(title, startMs, endMs)

        fun fail(message: String) {
            if (finished) return
            finished = true
            stopPolling()
            transformer = null
            outFile.delete()
            if (!cancelled) mainHandler.post { onError(message) }
        }

        try {
            val mediaItem = MediaItem.Builder()
                .setUri(url)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs)
                        .setEndPositionMs(endMs)
                        .build()
                )
                .build()
            val editedMediaItem = EditedMediaItem.Builder(mediaItem).build()

            val built = Transformer.Builder(appContext)
                // AAC audio improves MP4 compatibility (e.g. DTS sources);
                // video keeps the default (transmux when possible).
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(
                        composition: Composition,
                        exportResult: ExportResult
                    ) {
                        if (finished || completed) return
                        completed = true
                        stopPolling()
                        transformer = null
                        // Copy cache -> Downloads off the main thread.
                        Thread {
                            try {
                                val destination = saveToDownloads(outFile, fileName)
                                outFile.delete()
                                if (!cancelled) {
                                    finished = true
                                    mainHandler.post { onSuccess(destination) }
                                }
                            } catch (e: Exception) {
                                outFile.delete()
                                if (!cancelled) {
                                    finished = true
                                    mainHandler.post {
                                        onError(e.message ?: e.javaClass.simpleName)
                                    }
                                }
                            }
                        }.start()
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        fail(
                            exportException.message
                                ?: "Export failed (${exportException.errorCodeName})"
                        )
                    }
                })
                .build()
            transformer = built
            built.start(editedMediaItem, outFile.absolutePath)
        } catch (e: Exception) {
            // Includes ExportException / unsupported codec surfaced synchronously.
            fail(e.message ?: e.javaClass.simpleName)
            return
        }

        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (finished) return
                val current = transformer ?: return
                try {
                    val state = current.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress.coerceIn(0, 100))
                    }
                } catch (_: Exception) {
                    // Progress is best-effort; completion/error still arrive.
                }
                if (!finished) mainHandler.postDelayed(this, 500)
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    /** Cancels any running export; no success/error callback fires after this. */
    fun cancel() = cancelInternal()

    private fun cancelInternal() {
        if (finished) return
        cancelled = true
        finished = true
        stopPolling()
        try {
            transformer?.cancel()
        } catch (_: Exception) {
        }
        transformer = null
        cacheFile?.delete()
        cacheFile = null
    }

    private fun stopPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    /**
     * Copies [source] into Downloads and returns where it landed:
     * "Downloads/<name>" on API 29+, the absolute path on API 26–28.
     * Throws on failure with the underlying message.
     */
    // MediaStore.Downloads branch is guarded by SDK_INT >= Q at runtime.
    @SuppressLint("NewApi")
    private fun saveToDownloads(source: File, fileName: String): String {
        if (!source.exists() || source.length() == 0L) {
            throw IllegalStateException("Export produced an empty file")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create Downloads entry")
            try {
                val output = resolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Could not open Downloads entry")
                output.use { out ->
                    FileInputStream(source).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            return "Downloads/$fileName"
        }
        // API 26–28: no scoped-storage Downloads access without permission,
        // so use the app-specific external Downloads directory.
        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(appContext.filesDir, Environment.DIRECTORY_DOWNLOADS)
        dir.mkdirs()
        val dest = File(dir, fileName)
        FileInputStream(source).use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        }
        return dest.absolutePath
    }

    companion object {
        /** "<sanitized title>_<start>-<end>.mp4", e.g. "My_Movie_01m23s-01m33s.mp4". */
        fun clipFileName(title: String, startMs: Long, endMs: Long): String {
            val base = title
                .replace(Regex("(?i)\\.(mp4|mkv|webm|mov|m4v|ts|avi)$"), "")
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                .replace(Regex("\\s+"), "_")
                .trim('_', '.', ' ')
                .take(80)
                .ifBlank { "clip" }
            return "${base}_${fileTime(startMs)}-${fileTime(endMs)}.mp4"
        }

        private fun fileTime(ms: Long): String {
            val totalSeconds = (ms / 1000).coerceAtLeast(0)
            return "%02dm%02ds".format(totalSeconds / 60, totalSeconds % 60)
        }
    }
}
