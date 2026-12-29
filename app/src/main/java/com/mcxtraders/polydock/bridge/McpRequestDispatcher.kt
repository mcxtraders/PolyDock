package com.mcxtraders.polydock.bridge

import org.json.JSONArray
import org.json.JSONObject

/**
 * Transport-neutral MCP JSON-RPC dispatcher.
 * All transports share the same allowlisted Blender tool policy.
 */
class McpRequestDispatcher(
    private val blender: BlenderBridgeClient
) {
    suspend fun handle(message: String): String? {
        val request = runCatching { JSONObject(message) }.getOrElse {
            return errorResponse(JSONObject.NULL, -32700, "Parse error").toString()
        }
        val id = request.opt("id") ?: JSONObject.NULL
        val methodValue = request.opt("method")
        if (request.optString("jsonrpc") != "2.0" || methodValue !is String || methodValue.isBlank()) {
            return errorResponse(id, -32600, "Invalid Request").toString()
        }
        val method = methodValue
        if (method.startsWith("notifications/") && !request.has("id")) return null

        return when (method) {
            "initialize" -> response(id, JSONObject()
                .put("protocolVersion", SUPPORTED_PROTOCOL_VERSION)
                .put("capabilities", JSONObject().put("tools", JSONObject()))
                .put("serverInfo", JSONObject().put("name", "polydock-blender-bridge").put("version", SERVER_VERSION))
            )
            "notifications/initialized" -> null
            "ping" -> response(id, JSONObject())
            "tools/list" -> response(id, JSONObject().put("tools", McpToolCatalog.asJsonArray()))
            "tools/call" -> {
                val params = request.optJSONObject("params")
                    ?: return errorResponse(id, -32602, "Invalid params: expected an object.").toString()
                callTool(id, params)
            }
            else -> errorResponse(id, -32601, "Method not found: $method").toString()
        }
    }

    private suspend fun callTool(id: Any?, params: JSONObject): String {
        val nameValue = params.opt("name")
        if (nameValue !is String || nameValue.isBlank()) {
            return errorResponse(id, -32602, "Invalid params: tool name is required.").toString()
        }
        val rawArguments = params.opt("arguments")
        if (rawArguments != null && rawArguments !is JSONObject) {
            return errorResponse(id, -32602, "Invalid params: arguments must be an object.").toString()
        }
        val arguments = (rawArguments as? JSONObject) ?: JSONObject()
        val call = BlenderToolCall(nameValue, arguments.toMap())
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
        JSONObject().put("jsonrpc", "2.0").put("id", id ?: JSONObject.NULL).put("result", result).toString()

    private fun errorResponse(id: Any?, code: Int, message: String): JSONObject =
        JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id ?: JSONObject.NULL)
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

    companion object {
        const val SUPPORTED_PROTOCOL_VERSION = "2025-06-18"
        private const val SERVER_VERSION = "0.3.0"
    }
}
