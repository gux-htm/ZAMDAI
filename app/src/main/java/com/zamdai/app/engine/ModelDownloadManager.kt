package com.zamdai.app.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.local.LocalModelStatus
import com.zamdai.app.data.repository.ZamdaiRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ModelDownloadManager(
    private val context: Context,
    private val repository: ZamdaiRepository,
) {
    private val workManager = WorkManager.getInstance(context)

    fun startOrResumeDownload(modelId: String) {
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(workDataOf(ModelDownloadWorker.KEY_MODEL_ID to modelId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(workTag(modelId))
            .build()
        workManager.enqueueUniqueWork(
            workName(modelId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    suspend fun pauseDownload(modelId: String) {
        workManager.cancelUniqueWork(workName(modelId))
        val model = repository.getLocalModel(modelId) ?: return
        repository.updateLocalModelProgress(
            id = modelId,
            downloadedBytes = model.downloadedBytes,
            totalBytes = model.sizeBytes,
            status = LocalModelStatus.PAUSED,
        )
    }

    suspend fun cancelAndCleanDownload(model: LocalModelEntity) {
        workManager.cancelUniqueWork(workName(model.id))
        repository.deleteLocalModelFile(model)
    }

    suspend fun addCustomHuggingFaceModel(
        name: String,
        downloadUrl: String,
        minRamGb: Int = 4,
    ): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        val trimmedUrl = downloadUrl.trim()
        if (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://")) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// model URL."))
        }
        val rawFileName = trimmedUrl.substringBefore('?').substringAfterLast('/')
            .ifBlank { "${name.lowercase().replace(" ", "-")}.litertlm" }
        val safeFileName = ModelDownloadWorker.sanitizeFileName(rawFileName)
        val entity = LocalModelEntity(
            id = "custom/${UUID.randomUUID()}",
            name = name.trim().ifBlank { safeFileName.substringBeforeLast('.') },
            org = "Custom Open-Source",
            description = "Added from custom Hugging Face or direct .litertlm link.",
            repoId = trimmedUrl.substringAfter("://").substringBefore('/'),
            fileName = safeFileName,
            downloadUrl = trimmedUrl,
            sizeBytes = 0L,
            status = LocalModelStatus.AVAILABLE.name,
            minRamGb = minRamGb,
            maxContextTokens = 8192,
            isImported = true,
        )
        repository.upsertLocalModel(entity)
        startOrResumeDownload(entity.id)
        Result.success(entity)
    }

    suspend fun importLocalModelFromUri(uri: Uri): Result<LocalModelEntity> = withContext(Dispatchers.IO) {
        try {
            val displayName = resolveDisplayName(uri) ?: "imported_model.litertlm"
            val safeName = ModelDownloadWorker.sanitizeFileName(displayName)
            val destFile = File(repository.modelsDir, safeName).canonicalFile
            if (!destFile.path.startsWith(repository.modelsDir.canonicalPath + File.separator)) {
                return@withContext Result.failure(SecurityException("Unsafe file name."))
            }

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open selected file."))

            val fileSize = destFile.length()
            val entity = LocalModelEntity(
                id = "imported/${UUID.randomUUID()}",
                name = safeName.substringBeforeLast('.').replace('-', ' ').replace('_', ' '),
                org = "Imported Local File",
                description = "Imported directly from device storage via Android Storage Access Framework.",
                repoId = "local-file",
                fileName = safeName,
                downloadUrl = "",
                localPath = destFile.absolutePath,
                sizeBytes = fileSize,
                downloadedBytes = fileSize,
                status = LocalModelStatus.DOWNLOADED.name,
                minRamGb = 4,
                maxContextTokens = 8192,
                isImported = true,
            )
            repository.upsertLocalModel(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment
    }

    private fun workName(modelId: String) = "zamdai_download_${modelId.hashCode()}"
    private fun workTag(modelId: String) = "download_$modelId"
}
