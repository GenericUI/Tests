package com.nexustools.genericui.tests.webrunner

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val webTestCliOptionsSuite: JestSuiteNode = jestSuite("WebTestCliOptionsTest") {

    it("parses all supported equals and space-separated flags") {
        val opts = WebTestCliOptions.parse(
            arrayOf(
                "--runtime=wasmJs",
                "--bundleDir", "/tmp/web-dist",
                "--junitXml=/tmp/junit-out",
                "--perTestTimeoutMs=25000",
                "--globalTimeoutMs", "180000",
                "--suiteFilter=Smoke.*Test",
                "--visual",
                "--width=1280",
                "--height", "720",
                "--coverageDir", "/tmp/web-coverage"
            )
        )
        expect(opts.runtime).toBe("wasmJs")
        expect(opts.bundleDir).toBe("/tmp/web-dist")
        expect(opts.junitXmlDir).toBe("/tmp/junit-out")
        expect(opts.perTestTimeoutMs).toBe(25_000L)
        expect(opts.globalTimeoutMs).toBe(180_000L)
        expect(opts.suiteFilter).toBe("Smoke.*Test")
        expect(opts.visual).toBe(true)
        expect(opts.width).toBe(1280)
        expect(opts.height).toBe(720)
        expect(opts.coverageDir).toBe("/tmp/web-coverage")
    }

    it("applies default dimensions, timeouts, and headless mode when optional flags are omitted") {
        val opts = WebTestCliOptions.parse(
            arrayOf(
                "--runtime=js",
                "--bundleDir=dist/web",
                "--junitXml=build/test-results"
            )
        )
        expect(opts.runtime).toBe("js")
        expect(opts.perTestTimeoutMs).toBe(15_000L)
        expect(opts.globalTimeoutMs).toBe(120_000L)
        expect(opts.suiteFilter).toBeNull()
        expect(opts.visual).toBe(false)
        expect(opts.width).toBe(1024)
        expect(opts.height).toBe(768)
        expect(opts.coverageDir).toBeNull()
    }

    it("parses --coverageDir=<dir> with equals syntax") {
        val opts = WebTestCliOptions.parse(
            arrayOf(
                "--runtime=js",
                "--bundleDir=dist/web",
                "--junitXml=build/test-results",
                "--coverageDir=build/reports/web-coverage"
            )
        )
        expect(opts.coverageDir).toBe("build/reports/web-coverage")
    }

    it("rejects invalid runtime, missing required flags, and unknown options") {
        var invalidRuntimeFailed = false
        try {
            WebTestCliOptions.parse(
                arrayOf("--runtime=node", "--bundleDir=dist", "--junitXml=out")
            )
        } catch (_: IllegalArgumentException) {
            invalidRuntimeFailed = true
        }
        expect(invalidRuntimeFailed).toBe(true)

        var missingBundleFailed = false
        try {
            WebTestCliOptions.parse(arrayOf("--runtime=js", "--junitXml=out"))
        } catch (_: IllegalArgumentException) {
            missingBundleFailed = true
        }
        expect(missingBundleFailed).toBe(true)

        var unknownFlagFailed = false
        try {
            WebTestCliOptions.parse(
                arrayOf("--runtime=js", "--bundleDir=dist", "--junitXml=out", "--bogus=1")
            )
        } catch (_: IllegalArgumentException) {
            unknownFlagFailed = true
        }
        expect(unknownFlagFailed).toBe(true)
    }
}
