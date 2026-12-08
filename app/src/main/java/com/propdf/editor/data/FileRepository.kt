package com.propdf.editor.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.propdf.editor.data.db.AppDao
import com.propdf.editor.data.db.RecentFileEntity
import com.propdf.editor.data.db.SignatureEntity
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class FileRepository(
    private val context: Context,
    private val dao: AppDao
) {
    val workspaceDir: File
        get() = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }

    val signaturesDir: File
        get() = File(context.filesDir, "signatures").apply { if (!exists()) mkdirs() }

    fun observeRecentFiles(): Flow<List<RecentFileEntity>> = dao.observeRecentFiles()

    fun observeStarredFiles(): Flow<List<RecentFileEntity>> = dao.observeStarredFiles()

    fun observeSignatures(): Flow<List<SignatureEntity>> = dao.observeSignatures()

    suspend fun importUriToWorkspace(uri: Uri): Result<RecentFileEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Document_${System.currentTimeMillis()}.pdf"
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = uniqueFile(workspaceDir, safeName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected file")

            registerPdfFile(target, displayName)
        }
    }

    suspend fun createBlankPdf(title: String = "Blank_Document"): Result<RecentFileEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = "${title.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.pdf"
                val target = uniqueFile(workspaceDir, fileName)
                PDDocument().use { doc ->
                    doc.addPage(PDPage(PDRectangle.A4))
                    doc.save(target)
                }
                registerPdfFile(target, target.name)
            }
        }

    suspend fun registerPdfFile(file: File, displayName: String = file.name): RecentFileEntity =
        withContext(Dispatchers.IO) {
            val pageCount = runCatching {
                PDDocument.load(file).use { it.numberOfPages }
            }.getOrDefault(0)

            val existing = dao.getRecentFile(file.absolutePath)
            val entity = RecentFileEntity(
                filePath = file.absolutePath,
                displayName = displayName,
                pageCount = pageCount,
                fileSizeBytes = file.length(),
                lastOpenedAt = System.currentTimeMillis(),
                lastPageIndex = existing?.lastPageIndex ?: 0,
                isStarred = existing?.isStarred ?: false
            )
            dao.upsertRecentFile(entity)
            entity
        }

    suspend fun toggleStar(path: String, currentStarred: Boolean) {
        dao.setStarred(path, !currentStarred)
    }

    suspend fun updateReadingProgress(path: String, pageIndex: Int) {
        dao.updateProgress(path, pageIndex)
    }

    suspend fun deleteWorkspaceFile(path: String) = withContext(Dispatchers.IO) {
        File(path).delete()
        dao.deleteRecentFile(path)
    }

    suspend fun saveSignature(label: String, bitmap: Bitmap): SignatureEntity =
        withContext(Dispatchers.IO) {
            val file = File(signaturesDir, "sig_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val entity = SignatureEntity(label = label, imagePath = file.absolutePath)
            val id = dao.insertSignature(entity)
            entity.copy(id = id)
        }

    suspend fun deleteSignature(signature: SignatureEntity) = withContext(Dispatchers.IO) {
        File(signature.imagePath).delete()
        dao.deleteSignature(signature.id)
    }

    fun createShareIntent(file: File, mimeType: String = "application/pdf"): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun exportToUri(sourceFile: File, destUri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            sourceFile.inputStream().use { input -> input.copyTo(out) }
        } ?: error("Cannot write to destination")
    }

    fun uniqueFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val base = desiredName.substringBeforeLast('.')
        val ext = desiredName.substringAfterLast('.', "pdf")
        var idx = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$idx.$ext")
            idx++
        }
        return candidate
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx != -1 && cursor.moveToFirst()) {
                return cursor.getString(nameIdx)
            }
        }
        return uri.lastPathSegment
    }
}
