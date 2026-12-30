package com.mcxtraders.polydock.bridge

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class McpHttpServerBodyLimitTest {
    @Test
    fun acceptsBodyAtByteLimit() {
        val body = "a".repeat(McpHttpServer.MAX_REQUEST_BYTES)
        assertEquals(
            body,
            readBoundedRequestBody(ByteArrayInputStream(body.toByteArray()), null)
        )
    }

    @Test
    fun rejectsOversizedChunkedBodyWithoutContentLength() {
        val body = "a".repeat(McpHttpServer.MAX_REQUEST_BYTES + 1)
        assertNull(readBoundedRequestBody(ByteArrayInputStream(body.toByteArray()), null))
    }

    @Test
    fun rejectsOversizedDeclaredLengthBeforeReading() {
        val input = object : ByteArrayInputStream(byteArrayOf(1, 2, 3)) {
            var wasRead = false
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                wasRead = true
                return super.read(b, off, len)
            }
        }

        assertNull(readBoundedRequestBody(input, McpHttpServer.MAX_REQUEST_BYTES + 1L))
        assertEquals(false, input.wasRead)
    }

    @Test
    fun enforcesLimitInBytesRatherThanCharacters() {
        val body = "é".repeat(McpHttpServer.MAX_REQUEST_BYTES / 2 + 1)
        assertNull(readBoundedRequestBody(ByteArrayInputStream(body.toByteArray()), null))
    }
}
