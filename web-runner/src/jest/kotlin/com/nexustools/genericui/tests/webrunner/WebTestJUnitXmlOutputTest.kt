package com.nexustools.genericui.tests.webrunner

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.reporter.JestJUnitXmlReporter
import java.io.File
import java.nio.file.Files

@JestSuite
val webTestJUnitXmlOutputSuite: JestSuiteNode = jestSuite("WebTestJUnitXmlOutputTest") {

    it("converts streamed protocol events into valid JUnit XML with pass, fail, and skip entries") {
        val protocol = WebTestBridgeProtocol(requestedRuntime = "js")
        protocol.handleRuntimeCall("""{"action":"activeRuntime","requestedRuntime":"js","activeRuntime":"js"}""")
        protocol.handleEventCall("""{"type":"runStart","totalSuites":1,"totalTests":3,"activeRuntime":"js"}""")
        protocol.handleEventCall(
            """{"type":"testResult","suiteName":"DomSuite","testName":"renders button","fullName":"DomSuite > renders button","status":"PASS","durationMs":12}"""
        )
        protocol.handleEventCall(
            """{"type":"testResult","suiteName":"DomSuite","testName":"handles <xml> & failure","fullName":"DomSuite > handles <xml> & failure","status":"FAIL","durationMs":7,"errorMessage":"Expected <true> & got false","errorType":"AssertionFailureError","stackTrace":"at test.kt:42"}"""
        )
        protocol.handleEventCall(
            """{"type":"testResult","suiteName":"DomSuite","testName":"skipped case","fullName":"DomSuite > skipped case","status":"SKIP","durationMs":0}"""
        )
        protocol.handleEventCall("""{"type":"runComplete","activeRuntime":"js"}""")

        val report = protocol.buildRunReport(
            startTimeMs = 1_700_000_000_000L,
            durationMs = 19.0,
            discoveredSuiteCount = 1,
            timedOut = false
        )
        expect(report.totalCount).toBe(3)
        expect(report.passedCount).toBe(1)
        expect(report.failedCount).toBe(1)
        expect(report.skippedCount).toBe(1)

        val outDir = Files.createTempDirectory("web-runner-junit-xml").toFile()
        try {
            val combinedFile = File(outDir, "TEST-results.xml")
            val reporter = JestJUnitXmlReporter(
                outputFile = combinedFile.absolutePath,
                perSuiteOutputDir = outDir.absolutePath
            )
            reporter.onRunComplete(report)

            expect(combinedFile.isFile).toBe(true)
            val suiteFile = File(outDir, "TEST-DomSuite.xml")
            expect(suiteFile.isFile).toBe(true)

            val xml = combinedFile.readText()
            expect(xml.contains("<testsuites tests=\"3\" failures=\"1\" errors=\"0\" skipped=\"1\"")).toBe(true)
            expect(xml.contains("handles &lt;xml&gt; &amp; failure")).toBe(true)
            expect(xml.contains("""<failure message="Expected &lt;true&gt; &amp; got false" type="GuestTestFailureException"""")).toBe(true)
            expect(xml.contains("AssertionFailureError")).toBe(true)
            expect(xml.contains("at test.kt:42")).toBe(true)
            expect(xml.contains("<skipped/>")).toBe(true)
        } finally {
            outDir.deleteRecursively()
        }
    }
}
