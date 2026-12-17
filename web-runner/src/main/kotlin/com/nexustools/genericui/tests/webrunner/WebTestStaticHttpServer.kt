package com.nexustools.genericui.tests.webrunner

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Embedded loopback HTTP server bound to `127.0.0.1:0` serving staged GenericUI web test bundles
 * with strict MIME types and COOP/COEP cross-origin isolation headers.
 */
class WebTestStaticHttpServer(rootDir: File) : AutoCloseable {

    private val canonicalRoot: File = rootDir.canonicalFile
    private val server: HttpServer
    private val executor: ExecutorService

    val port: Int
        get() = server.address.port

    val baseUrl: String
        get() = "http://127.0.0.1:$port"

    init {
        require(canonicalRoot.exists() && canonicalRoot.isDirectory) {
            "Bundle directory does not exist or is not a directory: ${canonicalRoot.absolutePath}"
        }
        val threadCounter = AtomicInteger(1)
        executor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "web-test-http-${threadCounter.getAndIncrement()}").apply {
                isDaemon = true
            }
        }
        server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
        server.executor = executor
        server.createContext("/") { exchange ->
            handleExchange(exchange)
        }
    }

    fun start() {
        server.start()
    }

    override fun close() {
        try {
            server.stop(0)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun handleExchange(exchange: HttpExchange) {
        try {
            val method = exchange.requestMethod.uppercase()
            if (method != "GET" && method != "HEAD") {
                sendText(exchange, 405, "Method Not Allowed", "text/plain; charset=utf-8", sendBody = true)
                return
            }

            val rawPath = exchange.requestURI.rawPath ?: "/"
            val decodedPath = URLDecoder.decode(rawPath, StandardCharsets.UTF_8.name())
            val relativePath = normalizeRelativePath(decodedPath)
            if (relativePath == null) {
                sendText(exchange, 403, "Forbidden", "text/plain; charset=utf-8", sendBody = method == "GET")
                return
            }

            val effectiveRel = if (relativePath.isEmpty()) {
                if (File(canonicalRoot, "test-harness.html").isFile) "test-harness.html" else "index.html"
            } else {
                relativePath
            }

            val target = File(canonicalRoot, effectiveRel).canonicalFile
            val rootPrefix = canonicalRoot.path.let {
                if (it.endsWith(File.separator)) it else "$it${File.separator}"
            }
            if (target != canonicalRoot && !target.path.startsWith(rootPrefix)) {
                sendText(exchange, 403, "Forbidden", "text/plain; charset=utf-8", sendBody = method == "GET")
                return
            }
            if (!target.exists() || !target.isFile) {
                sendText(exchange, 404, "Not Found: /$effectiveRel", "text/plain; charset=utf-8", sendBody = method == "GET")
                return
            }

            val contentType = resolveMimeType(target.name)
            val bytes = target.readBytes()
            applyStandardHeaders(exchange, contentType)
            if (method == "HEAD") {
                exchange.sendResponseHeaders(200, -1L)
            } else {
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { out ->
                    out.write(bytes)
                }
            }
        } catch (t: Throwable) {
            try {
                sendText(
                    exchange,
                    500,
                    "Internal Server Error: ${t.message ?: t::class.simpleName}",
                    "text/plain; charset=utf-8",
                    sendBody = true
                )
            } catch (sendErr: IOException) {
                System.err.println("[web-runner] Failed to send 500 response: ${sendErr.message}")
            }
        } finally {
            exchange.close()
        }
    }

    private fun normalizeRelativePath(decodedPath: String): String? {
        val normalized = decodedPath.replace('\\', '/').trimStart('/')
        if (normalized.isEmpty()) return ""
        val segments = normalized.split('/')
        for (seg in segments) {
            if (seg == ".." || seg.contains('\u0000')) {
                return null
            }
        }
        return segments.filter { it.isNotEmpty() && it != "." }.joinToString("/")
    }

    private fun sendText(
        exchange: HttpExchange,
        status: Int,
        body: String,
        contentType: String,
        sendBody: Boolean
    ) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        applyStandardHeaders(exchange, contentType)
        if (!sendBody) {
            exchange.sendResponseHeaders(status, -1L)
        } else {
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { out ->
                out.write(bytes)
            }
        }
    }

    private fun applyStandardHeaders(exchange: HttpExchange, contentType: String) {
        val headers = exchange.responseHeaders
        headers.set("Content-Type", contentType)
        headers.set("Cross-Origin-Opener-Policy", "same-origin")
        headers.set("Cross-Origin-Embedder-Policy", "require-corp")
        headers.set("Cross-Origin-Resource-Policy", "same-origin")
        headers.set("Cache-Control", "no-store")
    }

    companion object {
        fun resolveMimeType(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "wasm" -> "application/wasm"
                "js" -> "application/javascript; charset=utf-8"
                "mjs" -> "text/javascript; charset=utf-8"
                "cjs" -> "application/javascript; charset=utf-8"
                "html", "htm" -> "text/html; charset=utf-8"
                "css" -> "text/css; charset=utf-8"
                "json", "map", "webmanifest" -> "application/json; charset=utf-8"
                "svg" -> "image/svg+xml"
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "ico" -> "image/x-icon"
                "woff2" -> "font/woff2"
                "woff" -> "font/woff"
                "ttf" -> "font/ttf"
                "otf" -> "font/otf"
                "xml" -> "application/xml; charset=utf-8"
                "txt" -> "text/plain; charset=utf-8"
                else -> "application/octet-stream"
            }
        }
    }
}
