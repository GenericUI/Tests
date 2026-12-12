package com.nexustools.genericui.tests.webrunner

import kotlin.system.exitProcess

/**
 * JVM CLI entrypoint for executing GenericUI Web (`js` / `wasmJs`) JestElectric test bundles
 * inside the isolated Swing Alien + NJS WebView engine.
 */
object SwingWebViewTestRunnerMain {

    fun run(args: Array<String>): Int {
        val options = try {
            WebTestCliOptions.parse(args)
        } catch (t: Throwable) {
            System.err.println("SwingWebViewTestRunnerMain invalid arguments: ${t.message}")
            return 2
        }

        return try {
            val result = WebTestExecutionSession(options).run()
            if (result.junitXmlFiles.isEmpty()) {
                System.err.println("SwingWebViewTestRunnerMain error: no JUnit XML files emitted in ${options.junitXmlDir}")
                return 1
            }
            result.exitCode
        } catch (t: Throwable) {
            System.err.println("SwingWebViewTestRunnerMain failed: ${t.message ?: t::class.simpleName}")
            t.printStackTrace(System.err)
            1
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        exitProcess(run(args))
    }
}
