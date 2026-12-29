package com.mcxtraders.polydock.assets

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** Streaming SAF transfer with SHA-256 verification and no-overwrite finalization. */
class SafAssetTransfer(private val resolver: ContentResolver) {
    data class TransferResult(val uri: Uri, val bytesCopied: Long, val sha256: String)

    sealed class TransferException(message: String) : Exception(message) {
        class InvalidManifest(details: String) : TransferException(details)
        class SourceUnavailable : TransferException("Selected source document is unavailable.")
        class SourceSizeMismatch : TransferException("Source size does not match the manifest.")
        class HashMismatch : TransferException("SHA-256 does not match the manifest.")
        class DestinationExists(name: String) : TransferException("Destination already contains: " + name)
        class DestinationUnavailable : TransferException("Destination folder cannot create or rename documents.")
        class CopyFailed(details: String) : TransferException(details)
    }

    suspend fun copyIntoTree(source: Uri, tree: Uri, manifest: AssetManifest): TransferResult =
        withContext(Dispatchers.IO) {
            val errors = AssetManifestValidator.validate(manifest)
            if (errors.isNotEmpty()) throw TransferException.InvalidManifest(errors.joinToString(" "))
            val declaredSize = querySize(source) ?: throw TransferException.SourceUnavailable()
            if (declaredSize != manifest.fileSizeBytes) throw TransferException.SourceSizeMismatch()

            val parentId = runCatching { DocumentsContract.getTreeDocumentId(tree) }
                .getOrElse { throw TransferException.DestinationUnavailable() }
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, parentId)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            if (findChild(children, manifest.fileName) != null) throw TransferException.DestinationExists(manifest.fileName)
            val tempName = ".polydock-" + manifest.assetId + ".part"
            if (findChild(children, tempName) != null) throw TransferException.DestinationExists(tempName)
            val temp = DocumentsContract.createDocument(
                resolver, parent, resolver.getType(source) ?: "application/octet-stream", tempName
            ) ?: throw TransferException.DestinationUnavailable()

            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var copied = 0L
                val input = resolver.openInputStream(source) ?: throw TransferException.SourceUnavailable()
                val output = resolver.openOutputStream(temp, "w") ?: throw TransferException.DestinationUnavailable()
                input.use { src -> output.use { dst ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = src.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > manifest.fileSizeBytes || copied > AssetManifestValidator.MAX_ASSET_BYTES)
                            throw TransferException.SourceSizeMismatch()
                        digest.update(buffer, 0, count)
                        dst.write(buffer, 0, count)
                    }
                    dst.flush()
                } }
                if (copied != manifest.fileSizeBytes) throw TransferException.SourceSizeMismatch()
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(manifest.sha256, ignoreCase = true)) throw TransferException.HashMismatch()
                if (findChild(children, manifest.fileName) != null) throw TransferException.DestinationExists(manifest.fileName)
                val finalUri = DocumentsContract.renameDocument(resolver, temp, manifest.fileName)
                    ?: throw TransferException.CopyFailed("Provider could not finalize the verified temporary file.")
                TransferResult(finalUri, copied, actual)
            } catch (error: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver, temp) }
                if (error is TransferException) throw error
                throw TransferException.CopyFailed(error.message ?: "Unknown transfer error.")
            }
        }

    private fun querySize(uri: Uri): Long? = resolver.query(
        uri, arrayOf(OpenableColumns.SIZE), null, null, null
    )?.use { cursor ->
        if (!cursor.moveToFirst()) null else {
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index < 0 || cursor.isNull(index)) null else cursor.getLong(index)
        }
    }

    private fun findChild(children: Uri, name: String): Uri? {
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        return resolver.query(children, columns, null, null, null)?.use { cursor ->
            val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idColumn < 0 || nameColumn < 0) return@use null
            while (cursor.moveToNext()) {
                if (cursor.getString(nameColumn).equals(name, ignoreCase = true)) {
                    return@use DocumentsContract.buildDocumentUriUsingTree(children, cursor.getString(idColumn))
                }
            }
            null
        }
    }
}