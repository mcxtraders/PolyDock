package com.mcxtraders.polydock.bridge

import org.json.JSONArray
import org.json.JSONObject

/**
 * Transport-neutral MCP JSON-RPC dispatcher.
 * A future stdio/Streamable HTTP adapter must call this dispatcher rather than
 * implementing a second, less-restricted set of Blender tools.
 */
class McpRequestDispatcher(
    private val blender: BlenderBridgeClient = BlenderBridgeClient()
) {
    suspend fun handle(message: String): String? {
        val request = runCatching { JSONObject(message) }.getOrElse {
            return errorResponse(JSONObject.NULL, -32700, "Parse error").toString()
        }
        val id = request.opt("id")
        val method = request.optString("method")
        if (method.startsWith("notifications/") && !request.has("id")) return null

        return when (method) {
            "initialize" -> response(id, JSONObject()
                .put("protocolVersion", "2025-06-18")
                .put("capabilities", JSONObject().put("tools", JSONObject()))
                .put("serverInfo", JSONObject().put("name", "polydock-blender-bridge").put("version", "0.2.0"))
            )
            "notifications/initialized" -> null
            "ping" -> response(id, JSONObject())
            "tools/list" -> response(id, JSONObject().put("tools", McpToolCatalog.asJsonArray()))
            "tools/call" -> callTool(id, request.optJSONObject("params") ?: JSONObject())
            else -> errorResponse(id, -32601, "Method not found: $method").toString()
        }
    }

    private suspend fun callTool(id: Any?, params: JSONObject): String {
        val name = params.optString("name")
        val arguments = params.optJSONObject("arguments") ?: JSONObject()
        val call = BlenderToolCall(name, arguments.toMap())
        val rejection = BlenderToolPolicy.validate(call)
        if (rejection != null) {
            return response(id, toolError(rejection))
        }

        val result = blender.call(call)
        return result.fold(
            onSuccess = { response(id, JSONObject()
                .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", it)))
                .put("isError", false)
            ) },
            onFailure = { response(id, toolError(it.message ?: "Blender bridge request failed.")) }
        )
    }

    private fun toolError(message: String): JSONObject = JSONObject()
        .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", message)))
        .put("isError", true)

    private fun response(id: Any?, result: JSONObject): String =
        JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", result).toString()

    private fun errorResponse(id: Any?, code: Int, message: String): JSONObject =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put("error", JSONObject().put("code", code).put("message", message))

    private fun JSONObject.toMap(): Map<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        val iterator = keys()
        while (iterator.hasNext()) {
            val key = iterator.next()
            result[key] = toKotlinValue(opt(key))
        }
        return result
    }

    private fun toKotlinValue(value: Any?): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONArray -> (0 until value.length()).map { toKotlinValue(value.opt(it)) }
        is JSONObject -> value.toMap()
        else -> value
    }
}
