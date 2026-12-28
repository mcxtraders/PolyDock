package com.mcxtraders.polydock.bridge

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.cio.CIO
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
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

                    val body = call.receiveText()
                    if (body.length > MAX_REQUEST_CHARS) {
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
        private const val MAX_REQUEST_CHARS = 65_536
    }
}
