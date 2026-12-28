package com.mcxtraders.polydock.bridge

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Line-delimited JSON client for the PolyDock Blender add-on.
 * The add-on binds only to loopback; no remote host is accepted here.
 */
class BlenderBridgeClient(
    private val host: String = "127.0.0.1",
    private val port: Int = 8765
) {
    suspend fun inspectScene(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val call = BlenderToolCall("scene.inspect")
            require(BlenderToolPolicy.validate(call) == null)
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 700)
                socket.soTimeout = 1_500
                val request = JSONObject()
                    .put("tool", call.name)
                    .put("arguments", JSONObject())
                socket.getOutputStream().bufferedWriter(Charsets.UTF_8).use { writer ->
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
}
