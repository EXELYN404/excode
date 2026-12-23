package com.exelyn.excode.core

import android.system.Os
import java.io.File

/**
 * Ownership checks for the engine channel.
 *
 * A unix socket in another application's directory, or a path that was replaced
 * by a link, is refused before a single byte is written. The stat call is
 * injected so the decision logic is testable off-device.
 */
object SocketGuard {

    data class Stat(val uid: Int, val mode: Int) {
        // POSIX file-type bits, fixed by the ABI rather than read from the stub jar.
        val isSocket: Boolean get() = (mode and TYPE_MASK) == TYPE_SOCKET
        val isSymlink: Boolean get() = (mode and TYPE_MASK) == TYPE_SYMLINK
        val groupOrWorldBits: Int get() = mode and PERMISSION_GROUP_WORLD
    }

    private const val TYPE_MASK = 0xF000
    private const val TYPE_SOCKET = 0xC000
    private const val TYPE_SYMLINK = 0xA000
    private const val PERMISSION_GROUP_WORLD = 0x3F

    enum class Verdict { Ok, Missing, ForeignOwner, NotASocket, Symlink, TokenInsecure }

    fun verify(
        socket: File,
        token: File,
        uid: Int,
        stat: (File) -> Stat?,
    ): Verdict {
        val socketStat = stat(socket) ?: return Verdict.Missing
        if (socketStat.isSymlink) return Verdict.Symlink
        if (!socketStat.isSocket) return Verdict.NotASocket
        if (socketStat.uid != uid) return Verdict.ForeignOwner

        val tokenStat = stat(token) ?: return Verdict.Missing
        if (tokenStat.uid != uid) return Verdict.ForeignOwner
        // Group or world access on the token means it may already have leaked.
        if (tokenStat.groupOrWorldBits != 0) return Verdict.TokenInsecure
        return Verdict.Ok
    }

    /** `lstat` through the platform syscall; links are inspected, not followed. */
    fun lstat(file: File): Stat? = runCatching {
        val s = Os.lstat(file.absolutePath)
        Stat(uid = s.st_uid, mode = s.st_mode)
    }.getOrNull()
}
