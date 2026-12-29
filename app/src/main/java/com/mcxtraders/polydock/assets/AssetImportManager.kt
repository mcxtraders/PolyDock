package com.mcxtraders.polydock.assets

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

data class AssetImportResult(
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val destinationUri: Uri
)

object AssetImportManager {
    private const val MAX_ASSET_BYTES = 2L * 1024L * 1024L * 1024L

    suspend fun importAsset(context: Context, source: Uri, projectTree: Uri): AssetImportResult =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val metadata = queryMetadata(resolver, source)
            val staged = File.createTempFile("polydock_asset_", ".stage", context.cacheDir)
            try {
                val sourceDigest = resolver.openInputStream(source)?.use { input ->
                    staged.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            total = Math.addExact(total, count.toLong())
                            if (total > MAX_ASSET_BYTES) {
                                throw IOException("Asset exceeds the 2 GiB import safety limit")
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                    staged.inputStream().buffered().use(AssetIntegrity::digest)
                } ?: throw IOException("Cannot open the selected asset")

                if (!AssetIntegrity.verify(sourceDigest, metadata.sizeBytes)) {
                    throw IOException("Source size verification failed; import was cancelled")
                }

                val parentId = DocumentsContract.getTreeDocumentId(projectTree)
                val parent = DocumentsContract.buildDocumentUriUsingTree(projectTree, parentId)
                val childCollection = DocumentsContract.buildChildDocumentsUriUsingTree(projectTree, parentId)
                val usedNames = mutableSetOf<String>()
                resolver.query(
                    childCollection,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null, null, null
                )?.use { cursor ->
                    val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (nameColumn >= 0) while (cursor.moveToNext()) cursor.getString(nameColumn)?.let(usedNames::add)
                }

                val safeName = uniqueName(metadata.displayName, usedNames)
                val mime = resolver.getType(source) ?: "application/octet-stream"
                val destination = DocumentsContract.createDocument(resolver, parent, mime, safeName)
                    ?: throw IOException("The selected project folder rejected file creation")

                try {
                    resolver.openOutputStream(destination, "w")?.use { output ->
                        staged.inputStream().buffered().use { input -> input.copyTo(output, 64 * 1024) }
                    } ?: throw IOException("Cannot write the imported asset")

                    val storedDigest = resolver.openInputStream(destination)?.use(AssetIntegrity::digest)
                        ?: throw IOException("Cannot verify the imported asset")
                    if (storedDigest != sourceDigest) {
                        throw IOException("Destination integrity verification failed")
                    }

                    AssetImportResult(
                        fileName = safeName,
                        sizeBytes = storedDigest.sizeBytes,
                        sha256 = storedDigest.sha256,
                        destinationUri = destination
                    )
                } catch (failure: Throwable) {
                    runCatching { DocumentsContract.deleteDocument(resolver, destination) }
                    throw failure
                }
            } finally {
                staged.delete()
            }
        }

    private data class SourceMetadata(val displayName: String, val sizeBytes: Long?)

    private fun queryMetadata(resolver: ContentResolver, uri: Uri): SourceMetadata {
        var name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "asset"
        var size: Long? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameColumn >= 0) cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }?.let { name = it }
                    if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn)
                }
            }
        return SourceMetadata(name, size)
    }

    private fun uniqueName(original: String, used: Set<String>): String {
        val cleaned = original.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001F]"), "_")
            .trim()
            .ifBlank { "asset" }
        if (used.none { it.equals(cleaned, ignoreCase = true) }) return cleaned
        val dot = cleaned.lastIndexOf('.')
        val stem = if (dot > 0) cleaned.substring(0, dot) else cleaned
        val extension = if (dot > 0) cleaned.substring(dot) else ""
        var suffix = 1
        while (true) {
            val candidate = String.format(Locale.ROOT, "%s (%d)%s", stem, suffix, extension)
            if (used.none { it.equals(candidate, ignoreCase = true) }) return candidate
            suffix++
        }
    }
}
