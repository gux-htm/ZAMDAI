package com.zamdai.app.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.StatFs
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.zamdai.app.R
import com.zamdai.app.data.local.LocalModelStatus
import com.zamdai.app.data.local.ZamdaiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Resumable WorkManager download worker for open-source .litertlm models.
 * Supports HTTP Range resume, disk-space checks, strict path confinement inside filesDir/models,
 * and foreground dataSync notifications.
 */
class ModelDownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    private val dao = ZamdaiDatabase.getInstance(context).localModelDao()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val modelId = inputData.getString(KEY_MODEL_ID) ?: return@withContext Result.failure()
        val model = dao.getById(modelId) ?: return@withContext Result.failure()

        val uri = runCatching { URI(model.downloadUrl) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            dao.updateDownloadProgress(
                id = modelId,
                downloadedBytes = 0L,
                totalBytes = model.sizeBytes,
                status = LocalModelStatus.FAILED.name,
                errorMessage = "Invalid model download URL.",
            )
            return@withContext Result.failure()
        }

        val modelsDir = File(applicationContext.filesDir, "models").apply { mkdirs() }
        val safeFileName = sanitizeFileName(model.fileName)
        val targetFile = File(modelsDir, safeFileName).canonicalFile
        if (!targetFile.path.startsWith(modelsDir.canonicalPath + File.separator)) {
            dao.updateDownloadProgress(
                id = modelId,
                downloadedBytes = 0L,
                totalBytes = model.sizeBytes,
                status = LocalModelStatus.FAILED.name,
                errorMessage = "Invalid destination file name.",
            )
            return@withContext Result.failure()
        }

        runCatching { setForeground(buildForegroundInfo(model.name, 0)) }
            .onFailure { Log.w(TAG, "Foreground promotion skipped: ${it.message}") }

        val existingBytes = if (targetFile.exists()) targetFile.length() else 0L
        if (model.sizeBytes > 0L) {
            val availableBytes = StatFs(modelsDir.absolutePath).availableBytes
            val neededBytes = (model.sizeBytes - existingBytes).coerceAtLeast(0L)
            if (availableBytes < neededBytes + MIN_DISK_HEADROOM_BYTES) {
                dao.updateDownloadProgress(
                    id = modelId,
                    downloadedBytes = existingBytes,
                    totalBytes = model.sizeBytes,
                    status = LocalModelStatus.FAILED.name,
                    errorMessage = "Not enough free storage on device for ${model.name}.",
                )
                return@withContext Result.failure()
            }
        }

        dao.updateDownloadProgress(
            id = modelId,
            downloadedBytes = existingBytes,
            totalBytes = model.sizeBytes,
            status = LocalModelStatus.DOWNLOADING.name,
            errorMessage = null,
        )

        val requestBuilder = Request.Builder()
            .url(model.downloadUrl)
            .header("User-Agent", "ZAMDAI-Android/1.0")
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        val call = httpClient.newCall(requestBuilder.build())
        try {
            call.execute().use { response ->
                if (response.code == 416 && existingBytes > 0L) {
                    dao.markDownloaded(
                        id = modelId,
                        localPath = targetFile.absolutePath,
                        downloadedBytes = existingBytes,
                        sizeBytes = existingBytes,
                    )
                    return@withContext Result.success()
                }
                if (!response.isSuccessful) {
                    val msg = "Download failed (HTTP ${response.code})"
                    dao.updateDownloadProgress(
                        id = modelId,
                        downloadedBytes = existingBytes,
                        totalBytes = model.sizeBytes,
                        status = LocalModelStatus.FAILED.name,
                        errorMessage = msg,
                    )
                    return@withContext Result.failure()
                }

                val isResumed = response.code == 206 && existingBytes > 0L
                val body = response.body ?: return@withContext Result.failure()
                val contentLength = body.contentLength()
                val totalBytes = when {
                    contentLength > 0L && isResumed -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> model.sizeBytes
                }

                var written = if (isResumed) existingBytes else 0L
                var lastUpdateMs = 0L

                FileOutputStream(targetFile, isResumed).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (isStopped) {
                                dao.updateDownloadProgress(
                                    id = modelId,
                                    downloadedBytes = written,
                                    totalBytes = totalBytes,
                                    status = LocalModelStatus.PAUSED.name,
                                )
                                return@withContext Result.success()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            written += read

                            val now = System.currentTimeMillis()
                            if (now - lastUpdateMs >= PROGRESS_INTERVAL_MS) {
                                lastUpdateMs = now
                                dao.updateDownloadProgress(
                                    id = modelId,
                                    downloadedBytes = written,
                                    totalBytes = totalBytes,
                                    status = LocalModelStatus.DOWNLOADING.name,
                                )
                                val pct = if (totalBytes > 0L) ((written * 100) / totalBytes).toInt().coerceIn(0, 100) else 0
                                runCatching { setForeground(buildForegroundInfo(model.name, pct)) }
                            }
                        }
                    }
                }

                dao.markDownloaded(
                    id = modelId,
                    localPath = targetFile.absolutePath,
                    downloadedBytes = written,
                    sizeBytes = maxOf(written, totalBytes),
                )
                Result.success()
            }
        } catch (e: Exception) {
            if (isStopped) {
                val bytesNow = if (targetFile.exists()) targetFile.length() else existingBytes
                dao.updateDownloadProgress(
                    id = modelId,
                    downloadedBytes = bytesNow,
                    totalBytes = model.sizeBytes,
                    status = LocalModelStatus.PAUSED.name,
                )
                return@withContext Result.success()
            }
            Log.e(TAG, "Download error for $modelId", e)
            val bytesNow = if (targetFile.exists()) targetFile.length() else existingBytes
            dao.updateDownloadProgress(
                id = modelId,
                downloadedBytes = bytesNow,
                totalBytes = model.sizeBytes,
                status = LocalModelStatus.FAILED.name,
                errorMessage = e.localizedMessage ?: "Network interrupted during download.",
            )
            Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = buildForegroundInfo("Open-source model", 0)

    private fun buildForegroundInfo(modelName: String, progressPercent: Int): ForegroundInfo {
        ensureNotificationChannel()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Downloading $modelName")
            .setContentText(if (progressPercent > 0) "$progressPercent% complete" else "Preparing download…")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent, progressPercent == 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    applicationContext.getString(R.string.download_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = applicationContext.getString(R.string.download_channel_description)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val TAG = "ModelDownloadWorker"
        const val KEY_MODEL_ID = "model_id"
        private const val CHANNEL_ID = "zamdai_model_downloads"
        private const val NOTIFICATION_ID = 4201
        private const val PROGRESS_INTERVAL_MS = 450L
        private const val MIN_DISK_HEADROOM_BYTES = 128L * 1024 * 1024

        private val httpClient: OkHttpClient = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        fun sanitizeFileName(raw: String): String {
            val base = raw.substringAfterLast('/').substringAfterLast('\\')
            val clean = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
            return clean.ifBlank { "model_${System.currentTimeMillis()}.litertlm" }
        }
    }
}
