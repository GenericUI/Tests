package com.nexustools.genericui.tests.webrunner

/**
 * Validated command-line options for [SwingWebViewTestRunnerMain] and [WebTestExecutionSession].
 */
data class WebTestCliOptions(
    val runtime: String,
    val bundleDir: String,
    val junitXmlDir: String,
    val perTestTimeoutMs: Long = DEFAULT_PER_TEST_TIMEOUT_MS,
    val globalTimeoutMs: Long = DEFAULT_GLOBAL_TIMEOUT_MS,
    val suiteFilter: String? = null,
    val visual: Boolean = false,
    val width: Int = DEFAULT_WIDTH,
    val height: Int = DEFAULT_HEIGHT,
    val coverageDir: String? = null
) {
    init {
        require(runtime == RUNTIME_JS || runtime == RUNTIME_WASM_JS) {
            "Invalid --runtime '$runtime': expected '$RUNTIME_JS' or '$RUNTIME_WASM_JS'"
        }
        require(bundleDir.isNotBlank()) { "--bundleDir must not be blank" }
        require(junitXmlDir.isNotBlank()) { "--junitXml must not be blank" }
        require(perTestTimeoutMs > 0L) { "--perTestTimeoutMs must be > 0, got $perTestTimeoutMs" }
        require(globalTimeoutMs > 0L) { "--globalTimeoutMs must be > 0, got $globalTimeoutMs" }
        require(width > 0) { "--width must be > 0, got $width" }
        require(height > 0) { "--height must be > 0, got $height" }
        require(coverageDir == null || coverageDir.isNotBlank()) { "--coverageDir must not be blank when specified" }
    }

    companion object {
        const val RUNTIME_JS: String = "js"
        const val RUNTIME_WASM_JS: String = "wasmJs"
        const val DEFAULT_PER_TEST_TIMEOUT_MS: Long = 15_000L
        const val DEFAULT_GLOBAL_TIMEOUT_MS: Long = 120_000L
        const val DEFAULT_WIDTH: Int = 1024
        const val DEFAULT_HEIGHT: Int = 768

        fun parse(args: Array<String>): WebTestCliOptions = parse(args.toList())

        fun parse(args: List<String>): WebTestCliOptions {
            var runtime: String? = null
            var bundleDir: String? = null
            var junitXmlDir: String? = null
            var perTestTimeoutMs = DEFAULT_PER_TEST_TIMEOUT_MS
            var globalTimeoutMs = DEFAULT_GLOBAL_TIMEOUT_MS
            var suiteFilter: String? = null
            var visual = false
            var width = DEFAULT_WIDTH
            var height = DEFAULT_HEIGHT
            var coverageDir: String? = null

            var index = 0
            while (index < args.size) {
                val raw = args[index].trim()
                if (raw.isEmpty()) {
                    index++
                    continue
                }
                if (!raw.startsWith("--")) {
                    throw IllegalArgumentException("Unexpected positional argument '$raw'")
                }
                val eqIdx = raw.indexOf('=')
                val flag = if (eqIdx > 0) raw.substring(0, eqIdx) else raw
                val inlineVal = if (eqIdx > 0) raw.substring(eqIdx + 1) else null

                fun requireValue(): String {
                    if (inlineVal != null) return inlineVal
                    if (index + 1 >= args.size) {
                        throw IllegalArgumentException("Missing value for option '$flag'")
                    }
                    index++
                    return args[index].trim()
                }

                when (flag) {
                    "--runtime" -> runtime = requireValue()
                    "--bundleDir" -> bundleDir = requireValue()
                    "--junitXml" -> junitXmlDir = requireValue()
                    "--perTestTimeoutMs" -> {
                        val v = requireValue()
                        perTestTimeoutMs = v.toLongOrNull()
                            ?: throw IllegalArgumentException("Invalid --perTestTimeoutMs value '$v'")
                    }
                    "--globalTimeoutMs" -> {
                        val v = requireValue()
                        globalTimeoutMs = v.toLongOrNull()
                            ?: throw IllegalArgumentException("Invalid --globalTimeoutMs value '$v'")
                    }
                    "--suiteFilter" -> {
                        suiteFilter = requireValue().trim().takeIf { it.isNotEmpty() }
                    }
                    "--visual" -> {
                        visual = if (inlineVal != null) {
                            when (inlineVal.lowercase()) {
                                "true", "1", "yes" -> true
                                "false", "0", "no" -> false
                                else -> throw IllegalArgumentException("Invalid --visual boolean '$inlineVal'")
                            }
                        } else {
                            true
                        }
                    }
                    "--width" -> {
                        val v = requireValue()
                        width = v.toIntOrNull()
                            ?: throw IllegalArgumentException("Invalid --width value '$v'")
                    }
                    "--height" -> {
                        val v = requireValue()
                        height = v.toIntOrNull()
                            ?: throw IllegalArgumentException("Invalid --height value '$v'")
                    }
                    "--coverageDir" -> {
                        coverageDir = requireValue().trim().takeIf { it.isNotEmpty() }
                    }
                    else -> throw IllegalArgumentException("Unknown CLI option '$flag'")
                }
                index++
            }

            return WebTestCliOptions(
                runtime = runtime ?: throw IllegalArgumentException("Missing required option '--runtime=js|wasmJs'"),
                bundleDir = bundleDir ?: throw IllegalArgumentException("Missing required option '--bundleDir=<path>'"),
                junitXmlDir = junitXmlDir ?: throw IllegalArgumentException("Missing required option '--junitXml=<dir>'"),
                perTestTimeoutMs = perTestTimeoutMs,
                globalTimeoutMs = globalTimeoutMs,
                suiteFilter = suiteFilter,
                visual = visual,
                width = width,
                height = height,
                coverageDir = coverageDir
            )
        }
    }
}
