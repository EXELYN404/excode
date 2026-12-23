package com.exelyn.excode.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SocketGuardTest {

    private val uid = 10_123
    private val socket = File("/data/user/0/com.exelyn.excode/files/run/core.sock")
    private val token = File("/data/user/0/com.exelyn.excode/files/run/core.token")

    private fun stat(uid: Int, mode: Int): SocketGuard.Stat = SocketGuard.Stat(uid, mode)

    private val socketMode = 0xC000 or 0x180      // socket, owner rw
    private val tokenMode = 0x100                 // regular file, owner read

    @Test
    fun `owner socket with private token is accepted`() {
        val verdict = SocketGuard.verify(socket, token, uid) { file ->
            if (file == socket) stat(uid, socketMode) else stat(uid, tokenMode)
        }
        assertEquals(SocketGuard.Verdict.Ok, verdict)
    }

    @Test
    fun `missing socket is refused`() {
        assertEquals(SocketGuard.Verdict.Missing, SocketGuard.verify(socket, token, uid) { null })
    }

    @Test
    fun `regular file is not accepted as a socket`() {
        val verdict = SocketGuard.verify(socket, token, uid) { file ->
            if (file == socket) stat(uid, 0x100) else stat(uid, tokenMode)
        }
        assertEquals(SocketGuard.Verdict.NotASocket, verdict)
    }

    @Test
    fun `foreign owner is refused`() {
        val verdict = SocketGuard.verify(socket, token, uid) { file ->
            if (file == socket) stat(uid + 1, socketMode) else stat(uid, tokenMode)
        }
        assertEquals(SocketGuard.Verdict.ForeignOwner, verdict)
    }

    @Test
    fun `symbolic link is refused`() {
        val linkMode = 0xA000 or 0x1FF
        val verdict = SocketGuard.verify(socket, token, uid) { file ->
            if (file == socket) stat(uid, linkMode) else stat(uid, tokenMode)
        }
        assertEquals(SocketGuard.Verdict.Symlink, verdict)
    }

    @Test
    fun `group readable token is refused`() {
        val verdict = SocketGuard.verify(socket, token, uid) { file ->
            if (file == socket) stat(uid, socketMode) else stat(uid, 0x120)
        }
        assertEquals(SocketGuard.Verdict.TokenInsecure, verdict)
    }
}
