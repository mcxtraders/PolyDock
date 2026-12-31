package com.mcxtraders.polydock.bridge

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.request.receiveStream
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Stateless MCP Streamable HTTP endpoint for same-device clients.
 * It binds exclusively to IPv4 loopback and requires a bearer token.
 * GET/SSE is deliberately not advertised; POST JSON-RPC is supported.
 */
class McpHttpServer(
    private val dispatcher: McpRequestDispatcher,
    private val bearerToken: String,
    private val host: String = "127.0.0.1",
    private val port: Int = 8766
) {
    private var engine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    @Synchronized
    fun start() {
        if (engine != null) return
        require(host == "127.0.0.1") { "MCP endpoint must bind to IPv4 loopback." }
        require(port == 8766) { "Unexpected MCP port." }
        require(bearerToken.length == 64 && bearerToken.all { it in "0123456789abcdef" }) {
            "A 256-bit bearer token is required."
        }
        engine = embeddedServer(CIO, host = host, port = port) {
            routing {
                post("/mcp") {
                    val supplied = call.request.headers[HttpHeaders.Authorization].orEmpty()
                    val expected = "Bearer $bearerToken"
                    if (!MessageDigest.isEqual(expected.toByteArray(), supplied.toByteArray())) {
                        call.respond(HttpStatusCode.Unauthorized)
                        return@post
                    }

                    val contentType = call.request.headers[HttpHeaders.ContentType].orEmpty()
                    if (!contentType.startsWith("application/json", ignoreCase = true)) {
                        call.respond(HttpStatusCode.UnsupportedMediaType)
                        return@post
                    }

                    val declaredLength = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                    if (declaredLength != null && declaredLength > MAX_REQUEST_BYTES) {
                        call.respond(HttpStatusCode.PayloadTooLarge)
                        return@post
                    }

                    val body = call.receiveStream().use { input ->
                        readBoundedRequestBody(input, declaredLength)
                    }
                    if (body == null) {
                        call.respond(HttpStatusCode.PayloadTooLarge)
                        return@post
                    }

                    val response = dispatcher.handle(body)
                    if (response == null) {
                        call.respond(HttpStatusCode.Accepted)
                    } else {
                        call.respondText(response, ContentType.Application.Json)
                    }
                }
                get("/mcp") {
                    call.respond(HttpStatusCode.MethodNotAllowed)
                }
            }
        }.start(wait = false)
    }

    @Synchronized
    fun stop() {
        engine?.stop(gracePeriodMillis = 250, timeoutMillis = 1_000)
        engine = null
    }

    companion object {
        internal const val MAX_REQUEST_BYTES = 65_536
    }
}

/**
 * Reads at most MAX_REQUEST_BYTES + 1 bytes, including for chunked requests
 * without Content-Length. Returns null when the body exceeds the byte limit.
 */
internal fun readBoundedRequestBody(input: InputStream, contentLength: Long?): String? {
    if (contentLength != null && contentLength > McpHttpServer.MAX_REQUEST_BYTES) return null
    val bytes = input.readNBytes(McpHttpServer.MAX_REQUEST_BYTES + 1)
    if (bytes.size > McpHttpServer.MAX_REQUEST_BYTES) return null
    return String(bytes, StandardCharsets.UTF_8)
}
