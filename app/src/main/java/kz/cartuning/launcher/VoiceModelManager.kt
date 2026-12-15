package kz.cartuning.launcher

import android.content.Context
import android.os.Handler
import android.os.StatFs
import org.vosk.Model
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream

internal data class VoiceModelInfo(
    val language: VoiceLanguage,
    val modelDirectoryName: String,
    val downloadUrl: String,
    val estimatedDownloadMb: Int
)

internal object VoiceModelCatalog {
    fun info(language: VoiceLanguage): VoiceModelInfo = when (language) {
        VoiceLanguage.RU -> VoiceModelInfo(
            language,
            "vosk-model-small-ru-0.22",
            "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip",
            45
        )
        VoiceLanguage.KK -> VoiceModelInfo(
            language,
            "vosk-model-small-kz-0.42",
            "https://alphacephei.com/vosk/models/vosk-model-small-kz-0.42.zip",
            58
        )
    }
}

internal class VoiceModelManager(
    context: Context,
    private val executor: Executor,
    private val mainHandler: Handler
) {
    private val appContext = context.applicationContext
    private val modelsRoot = File(appContext.filesDir, "voice-models")
    private var loadedModel: Model? = null
    private var loadedLanguage: VoiceLanguage? = null
    private var activeCancellation: AtomicBoolean? = null

    @Synchronized
    fun getLoadedModel(language: VoiceLanguage): Model? =
        loadedModel.takeIf { loadedLanguage == language }

    fun ensureModel(
        language: VoiceLanguage,
        onProgress: (Int) -> Unit,
        onReady: (Model) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val existing = synchronized(this) {
            loadedModel?.takeIf { loadedLanguage == language }
        }
        if (existing != null) {
            synchronized(this) { activeCancellation?.set(true); activeCancellation = null }
            mainHandler.post {
                val stillLoaded = synchronized(this) { loadedModel === existing && loadedLanguage == language }
                if (stillLoaded) {
                    onProgress(100)
                    onReady(existing)
                }
            }
            return
        }

        val cancellation = AtomicBoolean(false)
        synchronized(this) {
            activeCancellation?.set(true)
            activeCancellation = cancellation
        }
        executor.execute {
            try {
                val info = VoiceModelCatalog.info(language)
                val modelDirectory = File(modelsRoot, info.modelDirectoryName)
                if (!isValidModel(modelDirectory)) {
                    modelDirectory.deleteRecursively()
                    downloadAndExtract(info, modelDirectory, cancellation, onProgress)
                }
                if (cancellation.get()) return@execute

                synchronized(this) {
                    if (loadedLanguage != language) {
                        loadedModel?.close()
                        loadedModel = null
                        loadedLanguage = null
                    }
                }
                val loaded = Model(modelDirectory.absolutePath)
                val accepted = synchronized(this) {
                    if (cancellation.get()) {
                        false
                    } else {
                        loadedModel = loaded
                        loadedLanguage = language
                        true
                    }
                }
                if (accepted) {
                    mainHandler.post {
                        if (!cancellation.get()) {
                            onProgress(100)
                            onReady(loaded)
                        }
                    }
                } else {
                    loaded.close()
                }
            } catch (error: Exception) {
                if (!cancellation.get()) mainHandler.post { onError(error) }
            } finally {
                synchronized(this) {
                    if (activeCancellation === cancellation) activeCancellation = null
                }
            }
        }
    }

    fun cancelDownload() {
        synchronized(this) { activeCancellation?.set(true) }
    }

    @Synchronized
    fun close() {
        activeCancellation?.set(true)
        activeCancellation = null
        loadedModel?.close()
        loadedModel = null
        loadedLanguage = null
    }

    private fun isValidModel(directory: File): Boolean {
        val acousticModel = File(directory, "am/final.mdl").isFile
        val decodingConfig = File(directory, "conf/model.conf").isFile
        val graph = File(directory, "graph/HCLG.fst").isFile ||
            (File(directory, "graph/Gr.fst").isFile && File(directory, "graph/HCLr.fst").isFile)
        return acousticModel && decodingConfig && graph
    }

    private fun downloadAndExtract(
        info: VoiceModelInfo,
        destination: File,
        cancellation: AtomicBoolean,
        onProgress: (Int) -> Unit
    ) {
        modelsRoot.mkdirs()
        val requiredFreeBytes = (info.estimatedDownloadMb.toLong() * 2L + 80L) * 1024L * 1024L
        val availableBytes = StatFs(appContext.filesDir.absolutePath).availableBytes
        if (availableBytes < requiredFreeBytes) {
            throw IOException("Not enough free storage for the offline voice model")
        }
        val archive = File(appContext.cacheDir, "${info.language.name.lowercase(Locale.ROOT)}-vosk-model.zip")
        archive.delete()
        try {
            val connection = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            try {
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) throw IOException("Model download failed: HTTP $responseCode")
                val contentLength = connection.contentLengthLong
                connection.inputStream.use { input ->
                    FileOutputStream(archive).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var downloaded = 0L
                        while (true) {
                            if (cancellation.get()) throw InterruptedException("Model download cancelled")
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            downloaded += count
                            if (contentLength > 0L) {
                                val percent = (downloaded * 75L / contentLength).toInt().coerceIn(0, 75)
                                mainHandler.post { if (!cancellation.get()) onProgress(percent) }
                            }
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            if (cancellation.get()) throw InterruptedException("Model download cancelled")
            mainHandler.post { if (!cancellation.get()) onProgress(80) }
            extractSafely(archive, destination, info.modelDirectoryName, cancellation)
            if (!isValidModel(destination)) throw IOException("Downloaded Vosk model is incomplete")
            mainHandler.post { if (!cancellation.get()) onProgress(99) }
        } finally {
            archive.delete()
        }
    }

    private fun extractSafely(
        archive: File,
        destination: File,
        expectedRoot: String,
        cancellation: AtomicBoolean
    ) {
        destination.mkdirs()
        val destinationRoot = destination.canonicalPath + File.separator
        var archiveRoot: String? = null
        var extractedBytes = 0L
        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (cancellation.get()) throw InterruptedException("Model extraction cancelled")
                val normalizedName = entry.name.replace('\\', '/')
                val segments = normalizedName.split('/').filter { it.isNotBlank() }
                if (segments.isNotEmpty()) {
                    val root = segments.first()
                    if (root != expectedRoot) throw IOException("Unexpected model archive layout")
                    if (archiveRoot == null) archiveRoot = root
                    if (archiveRoot != root) throw IOException("Multiple roots in model archive")
                    val relativePath = segments.drop(1).joinToString(File.separator)
                    if (relativePath.isNotBlank()) {
                        val outputFile = File(destination, relativePath)
                        if (!outputFile.canonicalPath.startsWith(destinationRoot)) {
                            throw IOException("Unsafe path in model archive")
                        }
                        if (entry.isDirectory) {
                            outputFile.mkdirs()
                        } else {
                            outputFile.parentFile?.mkdirs()
                            FileOutputStream(outputFile).use { output ->
                                val buffer = ByteArray(32 * 1024)
                                while (true) {
                                    if (cancellation.get()) throw InterruptedException("Model extraction cancelled")
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    extractedBytes += count
                                    if (extractedBytes > 500L * 1024L * 1024L) {
                                        throw IOException("Model archive is larger than expected")
                                    }
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }
}
