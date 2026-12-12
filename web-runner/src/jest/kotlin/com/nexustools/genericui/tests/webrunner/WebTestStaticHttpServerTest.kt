package com.nexustools.genericui.tests.webrunner

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

@JestSuite
val webTestStaticHttpServerSuite: JestSuiteNode = jestSuite("WebTestStaticHttpServerTest") {

    it("serves staged bundle assets with exact MIME types and COOP/COEP headers on loopback") {
        val tempDir = Files.createTempDirectory("web-test-http-spec").toFile()
        try {
            File(tempDir, "test-harness.html").writeText("<!doctype html><html><body>harness</body></html>")
            File(tempDir, "app.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6D, 0x01, 0x00, 0x00, 0x00))
            File(tempDir, "app.js").writeText("console.log('js');")
            File(tempDir, "mod.mjs").writeText("export const x = 1;")
            File(tempDir, "styles.css").writeText("body { margin: 0; }")
            File(tempDir, "icon.svg").writeText("<svg xmlns='http://www.w3.org/2000/svg'/>")
            File(tempDir, "font.woff2").writeBytes(byteArrayOf(0x77, 0x4F, 0x46, 0x32))

            WebTestStaticHttpServer(tempDir).use { server ->
                server.start()
                expect(server.port > 0).toBe(true)

                val expectations = listOf(
                    "/test-harness.html" to "text/html",
                    "/app.wasm" to "application/wasm",
                    "/app.js" to "application/javascript",
                    "/mod.mjs" to "text/javascript",
                    "/styles.css" to "text/css",
                    "/icon.svg" to "image/svg+xml",
                    "/font.woff2" to "font/woff2"
                )

                for ((path, expectedMime) in expectations) {
                    val conn = (URL("${server.baseUrl}$path").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                    }
                    expect(conn.responseCode).toBe(200)
                    expect(conn.getHeaderField("Content-Type").orEmpty().startsWith(expectedMime)).toBe(true)
                    expect(conn.getHeaderField("Cross-Origin-Opener-Policy")).toBe("same-origin")
                    expect(conn.getHeaderField("Cross-Origin-Embedder-Policy")).toBe("require-corp")
                    conn.disconnect()
                }

                val missingConn = (URL("${server.baseUrl}/does-not-exist.js").openConnection() as HttpURLConnection)
                expect(missingConn.responseCode).toBe(404)
                missingConn.disconnect()

                val traversalConn = (URL("${server.baseUrl}/../secret.txt").openConnection() as HttpURLConnection)
                expect(traversalConn.responseCode == 403 || traversalConn.responseCode == 404).toBe(true)
                traversalConn.disconnect()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
