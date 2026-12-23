package com.exelyn.excode.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class WorkspaceGuardTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun workspace(): File = temp.newFolder("workspace")

    @Test
    fun `relative path resolves inside the workspace`() {
        val root = workspace()
        val file = WorkspaceGuard.resolve(root, "src/main.lyn")
        assertTrue(WorkspaceGuard.isInside(root, file))
        assertEquals("src/main.lyn", WorkspaceGuard.relative(root, file))
    }

    @Test
    fun `parent traversal is refused`() {
        val root = workspace()
        val error = runCatching { WorkspaceGuard.resolve(root, "../../shared_prefs/excode.xml") }.exceptionOrNull()
        assertEquals("path_escape", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `absolute path is refused`() {
        val root = workspace()
        val error = runCatching { WorkspaceGuard.resolve(root, "/data/data/com.exelyn.excode/files/userspace") }
            .exceptionOrNull()
        assertEquals("path_not_relative", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `sibling directory with shared prefix is not inside`() {
        val root = workspace()
        val sibling = File(root.parentFile, root.name + "-backup").apply { mkdirs() }
        assertFalse(WorkspaceGuard.isInside(root, File(sibling, "secret.txt")))
    }

    @Test
    fun `symlink inside the workspace is refused`() {
        val root = workspace()
        val outside = temp.newFile("outside.txt").apply { writeText("secret") }
        val link = File(root, "link.txt")
        Files.createSymbolicLink(link.toPath(), outside.toPath())

        val error = runCatching { WorkspaceGuard.resolve(root, "link.txt") }.exceptionOrNull()
        assertEquals("path_symlink", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `git hooks cannot be written`() {
        val root = workspace()
        val error = runCatching { WorkspaceGuard.resolveForWrite(root, ".git/hooks/pre-commit") }.exceptionOrNull()
        assertEquals("path_forbidden", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `git config cannot be written`() {
        val root = workspace()
        val error = runCatching { WorkspaceGuard.resolveForWrite(root, ".git/config") }.exceptionOrNull()
        assertEquals("path_forbidden", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `patch target outside the workspace is refused`() {
        val root = workspace()
        val error = runCatching {
            WorkspaceGuard.validatePatchTarget(root, "../../../databases/app.db")
        }.exceptionOrNull()
        assertEquals("path_escape", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `control characters are refused`() {
        val root = workspace()
        val error = runCatching { WorkspaceGuard.resolve(root, "src/ma\u0000in.lyn") }.exceptionOrNull()
        assertEquals("path_forbidden", (error as WorkspaceGuard.GuardException).code)
    }

    @Test
    fun `normal patch target is accepted`() {
        val root = workspace()
        val target = WorkspaceGuard.validatePatchTarget(root, "./core/lyn/src/pty.lyn")
        assertEquals("core/lyn/src/pty.lyn", WorkspaceGuard.relative(root, target))
    }

    @Test
    fun `read cap refuses an oversized file`() {
        val root = workspace()
        val file = File(root, "big.lyn").apply { writeText("x".repeat(4096)) }
        assertTrue(file.exists())
        val error = runCatching { WorkspaceGuard.readCapped(root, "big.lyn", capBytes = 1024) }.exceptionOrNull()
        assertEquals("too_large", (error as WorkspaceGuard.GuardException).code)
    }
}
