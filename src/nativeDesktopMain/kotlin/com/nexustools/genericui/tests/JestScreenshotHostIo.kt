@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.tests

import com.nexustools.knode.exception.KNodeSystemException
import com.nexustools.knode.model.KNodeFsMkdirOptions
import com.nexustools.knode.modules.fs.KNodeFs
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import platform.posix.F_OK
import platform.posix.access
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.getcwd

actual object JestScreenshotHostIo {
    actual fun currentWorkingDirectory(): String = memScoped {
        val buf = allocArray<ByteVar>(4096)
        getcwd(buf, 4096.convert())?.toKString() ?: "."
    }

    actual fun pathExists(path: String): Boolean =
        access(path, F_OK) == 0

    actual fun mkdirs(path: String): Boolean {
        if (pathExists(path)) return true
        return try {
            KNodeFs.mkdirSync(path, KNodeFsMkdirOptions(recursive = true))
            pathExists(path)
        } catch (_: KNodeSystemException) {
            false
        }
    }

    actual fun writeBytes(path: String, bytes: ByteArray): Boolean {
        val norm = path.replace('\\', '/')
        val parent = norm.substringBeforeLast('/', "")
        if (parent.isNotEmpty()) {
            mkdirs(parent)
        }
        val fp = fopen(path, "wb") ?: return false
        return try {
            if (bytes.isEmpty()) {
                true
            } else {
                val written = bytes.usePinned { pinned ->
                    fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), fp)
                }
                written == bytes.size.toULong()
            }
        } finally {
            fclose(fp)
        }
    }
}
