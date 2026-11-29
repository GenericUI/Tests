package com.nexustools.genericui.tests

import java.io.File

actual object JestScreenshotHostIo {
    actual fun currentWorkingDirectory(): String = try {
        File(System.getProperty("user.dir") ?: ".").canonicalPath
    } catch (_: Throwable) {
        System.getProperty("user.dir") ?: "."
    }

    actual fun pathExists(path: String): Boolean = try {
        File(path).exists()
    } catch (_: Throwable) {
        false
    }

    actual fun mkdirs(path: String): Boolean = try {
        val dir = File(path)
        if (dir.exists()) true else dir.mkdirs()
    } catch (_: Throwable) {
        false
    }

    actual fun writeBytes(path: String, bytes: ByteArray): Boolean = try {
        val file = File(path)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        file.isFile && file.length() > 0L
    } catch (_: Throwable) {
        false
    }
}
