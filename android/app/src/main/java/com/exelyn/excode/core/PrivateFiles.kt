package com.exelyn.excode.core

import android.system.Os
import java.io.File

/** Directory and file creation with owner-only access. */
object PrivateFiles {

    /** Creates the directory (and parents) and restricts it to this uid. */
    fun ensureDir(dir: File): File {
        if (!dir.exists()) dir.mkdirs()
        runCatching { Os.chmod(dir.absolutePath, 0b111_000_000) }
        return dir
    }

    /** Writes a value with 0600 permissions, replacing any previous file. */
    fun writeSecret(file: File, value: String) {
        file.parentFile?.let { ensureDir(it) }
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(value)
        runCatching { Os.chmod(temporary.absolutePath, 0b110_000_000) }
        if (!temporary.renameTo(file)) {
            file.delete()
            temporary.renameTo(file)
        }
        runCatching { Os.chmod(file.absolutePath, 0b110_000_000) }
    }

    fun makePrivate(file: File) {
        runCatching { Os.chmod(file.absolutePath, 0b111_000_000) }
    }
}

internal fun File.makePrivate() = PrivateFiles.makePrivate(this)
