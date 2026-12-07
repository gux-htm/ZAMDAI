package com.zamdai.app.engine

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.zamdai.app.data.local.ChatAttachment
import io.legere.pdfiumandroid.PdfiumCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ExtractedDocument(
    val fileName: String,
    val mimeType: String,
    val extractedText: String,
    val pageCount: Int,
)

/**
 * Private on-device document & media extractor using Android SAF + PDFium.
 * No broad storage permissions required.
 */
class DocumentExtractor(private val context: Context) {

    suspend fun extractDocument(uri: Uri, maxChars: Int = 60_000): Result<ExtractedDocument> =
        withContext(Dispatchers.IO) {
            try {
                val fileName = resolveDisplayName(uri) ?: "document"
                val mimeType = context.contentResolver.getType(uri) ?: inferMime(fileName)
                val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
                    fileName.endsWith(".pdf", ignoreCase = true)

                if (isPdf) {
                    val tempFile = File(context.cacheDir, "pdf_extract_${UUID.randomUUID()}.pdf")
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                        } ?: return@withContext Result.failure(IllegalStateException("Unable to read PDF."))

                        val core = PdfiumCore(context)
                        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            val doc = core.newDocument(pfd)
                            try {
                                val pageCount = doc.getPageCount()
                                val sb = StringBuilder()
                                for (i in 0 until pageCount) {
                                    val page = doc.openPage(i)
                                    val textPage = page.openTextPage()
                                    val count = textPage.textPageCountChars()
                                    if (count > 0) {
                                        val pageText = textPage.textPageGetText(0, count)
                                        if (!pageText.isNullOrBlank()) {
                                            sb.append(pageText).append("\n\n")
                                        }
                                    }
                                    textPage.close()
                                    page.close()
                                    if (sb.length >= maxChars) {
                                        sb.setLength(maxChars)
                                        sb.append("\n\n[Truncated after ${i + 1} of $pageCount pages]")
                                        break
                                    }
                                }
                                val finalText = sb.toString().trim()
                                    .ifBlank { "[No extractable text found in PDF ($pageCount pages).]" }
                                Result.success(
                                    ExtractedDocument(
                                        fileName = fileName,
                                        mimeType = "application/pdf",
                                        extractedText = finalText,
                                        pageCount = pageCount,
                                    ),
                                )
                            } finally {
                                doc.close()
                            }
                        }
                    } finally {
                        tempFile.delete()
                    }
                } else {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { reader ->
                            val raw = reader.readText()
                            if (raw.length > maxChars) raw.take(maxChars) + "\n\n[Truncated]" else raw
                        } ?: return@withContext Result.failure(IllegalStateException("Unable to read document."))
                    Result.success(
                        ExtractedDocument(
                            fileName = fileName,
                            mimeType = mimeType,
                            extractedText = text.trim(),
                            pageCount = 1,
                        ),
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun copyImageAttachment(uri: Uri, targetDir: File): Result<ChatAttachment> =
        withContext(Dispatchers.IO) {
            try {
                targetDir.mkdirs()
                val name = resolveDisplayName(uri) ?: "image_${System.currentTimeMillis()}.jpg"
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val dest = File(targetDir, "${UUID.randomUUID()}_${ModelDownloadWorker.sanitizeFileName(name)}")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open image."))
                Result.success(
                    ChatAttachment(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        mimeType = mime,
                        localPath = dest.absolutePath,
                        isImage = true,
                    ),
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun importDocumentAttachment(uri: Uri, targetDir: File): Result<ChatAttachment> =
        withContext(Dispatchers.IO) {
            val extracted = extractDocument(uri, maxChars = 24_000).getOrElse { return@withContext Result.failure(it) }
            Result.success(
                ChatAttachment(
                    id = UUID.randomUUID().toString(),
                    name = extracted.fileName,
                    mimeType = extracted.mimeType,
                    localPath = "",
                    extractedText = extracted.extractedText,
                    isImage = false,
                ),
            )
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

    private fun inferMime(fileName: String): String = when {
        fileName.endsWith(".pdf", true) -> "application/pdf"
        fileName.endsWith(".md", true) -> "text/markdown"
        fileName.endsWith(".json", true) -> "application/json"
        fileName.endsWith(".csv", true) -> "text/csv"
        else -> "text/plain"
    }
}
