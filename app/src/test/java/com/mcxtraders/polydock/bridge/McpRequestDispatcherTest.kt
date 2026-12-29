package com.mcxtraders.polydock.bridge

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class McpRequestDispatcherTest {
    private fun dispatcher() = McpRequestDispatcher(
        BlenderBridgeClient(token = "0".repeat(64))
    )

    @Test
    fun initializeNegotiatesSupportedProtocolAndAdvertisesTools() = runBlocking {
        val result = JSONObject(
            dispatcher().handle(
                """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}}"""
            )!!
        ).getJSONObject("result")

        assertEquals("2025-06-18", result.getString("protocolVersion"))
        assertTrue(result.getJSONObject("capabilities").has("tools"))
    }

    @Test
    fun toolsListPublishesOnlyAllowlistedTools() = runBlocking {
        val tools = JSONObject(
            dispatcher().handle("""{"jsonrpc":"2.0","id":"list","method":"tools/list"}""")!!
        ).getJSONObject("result").getJSONArray("tools")

        assertEquals(5, tools.length())
        for (index in 0 until tools.length()) {
            val name = tools.getJSONObject(index).getString("name")
            assertTrue(name in BlenderToolPolicy.toolNames())
        }
    }

    @Test
    fun rejectsInvalidJsonRpcEnvelope() = runBlocking {
        val error = JSONObject(
            dispatcher().handle("""{"jsonrpc":"1.0","id":7,"method":"ping"}""")!!
        ).getJSONObject("error")

        assertEquals(-32600, error.getInt("code"))
    }

    @Test
    fun rejectsNonObjectToolArgumentsWithoutCallingBridge() = runBlocking {
        val result = JSONObject(
            dispatcher().handle(
                """{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"scene.inspect","arguments":[]}}"""
            )!!
        ).getJSONObject("error")

        assertEquals(-32602, result.getInt("code"))
    }

    @Test
    fun unknownToolIsReturnedAsToolError() = runBlocking {
        val result = JSONObject(
            dispatcher().handle(
                """{"jsonrpc":"2.0","id":10,"method":"tools/call","params":{"name":"python.exec","arguments":{"code":"print(1)"}}}"""
            )!!
        ).getJSONObject("result")

        assertTrue(result.getBoolean("isError"))
        assertFalse(result.getJSONArray("content").getJSONObject(0).getString("text").isBlank())
    }

    @Test
    fun initializedNotificationHasNoResponse() = runBlocking {
        assertNull(
            dispatcher().handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}""")
        )
    }
}
