package com.mcxtraders.polydock.bridge

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Line-delimited JSON client for the PolyDock Blender add-on.
 * It only connects to loopback; no remote host is accepted.
 */
class BlenderBridgeClient(
    private val token: String,
    private val host: String = "127.0.0.1",
    private val port: Int = 8765
) {
    suspend fun inspectScene(): Result<String> = call(BlenderToolCall("scene.inspect"))

    suspend fun call(call: BlenderToolCall): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            BlenderToolPolicy.validate(call)?.let { error(it) }
            require(token.length == 64 && token.all { it in "0123456789abcdef" }) { "A valid 256-bit pairing token is required." }
            require(host == "127.0.0.1" || host == "::1") { "Only loopback connections are permitted." }
            require(port == 8765) { "Unexpected bridge port." }
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 700)
                socket.soTimeout = 8_500
                val request = JSONObject()
                    .put("tool", call.name)
                    .put("token", token)
                    .put("arguments", JSONObject(call.arguments))
                val writer = socket.getOutputStream().bufferedWriter(Charsets.UTF_8)
                writer.write(request.toString())
                writer.newLine()
                writer.flush()
                val response = socket.getInputStream().bufferedReader(Charsets.UTF_8).readLine()
                    ?: error("Blender bridge closed without a response.")
                val json = JSONObject(response)
                if (!json.optBoolean("ok")) {
                    error(json.optString("error", "Blender bridge returned an error."))
                }
                json.optJSONObject("result")?.toString(2) ?: "Connected to Blender."
            }
        }
    }
}
