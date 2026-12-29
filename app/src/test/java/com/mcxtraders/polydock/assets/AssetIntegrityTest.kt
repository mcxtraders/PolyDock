package com.mcxtraders.polydock.assets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class AssetIntegrityTest {
    @Test
    fun computesKnownSha256AndSize() {
        val result = AssetIntegrity.digest(ByteArrayInputStream("abc".toByteArray()))
        assertEquals(3L, result.sizeBytes)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256)
    }

    @Test
    fun verifiesExpectedSizeAndDigest() {
        val result = AssetIntegrity.digest(ByteArrayInputStream("polydock".toByteArray()))
        assertTrue(AssetIntegrity.verify(result, 8L, result.sha256.uppercase()))
        assertFalse(AssetIntegrity.verify(result, 9L, result.sha256))
        assertFalse(AssetIntegrity.verify(result, 8L, "00"))
    }

    @Test
    fun unknownExpectedSizeIsAllowedButNegativeSizeIsNotUsedAsConstraint() {
        val result = AssetIntegrity.digest(ByteArrayInputStream(byteArrayOf(1, 2, 3)))
        assertTrue(AssetIntegrity.verify(result, null))
        assertTrue(AssetIntegrity.verify(result, -1L))
    }
}
