package com.mcxtraders.polydock.assets

import java.io.InputStream
import java.security.MessageDigest

data class AssetDigest(
    val sizeBytes: Long,
    val sha256: String
)

object AssetIntegrity {
    private const val BUFFER_SIZE = 64 * 1024

    fun digest(input: InputStream): AssetDigest {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total = Math.addExact(total, read.toLong())
            digest.update(buffer, 0, read)
        }
        return AssetDigest(
            sizeBytes = total,
            sha256 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        )
    }

    fun verify(actual: AssetDigest, expectedSizeBytes: Long?, expectedSha256: String? = null): Boolean {
        if (expectedSizeBytes != null && expectedSizeBytes >= 0L && actual.sizeBytes != expectedSizeBytes) {
            return false
        }
        if (expectedSha256 != null && !actual.sha256.equals(expectedSha256.trim(), ignoreCase = true)) {
            return false
        }
        return true
    }
}
