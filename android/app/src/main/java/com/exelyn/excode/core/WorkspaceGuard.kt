package com.exelyn.excode.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

/**
 * Path confinement for anything the UI hands to the Core Engine, and for patch
 * targets that arrive from an agent.
 *
 * The Core Engine enforces the same rules; this mirror keeps a malformed or
 * hostile path from ever leaving the app process, and gives the review card a
 * verdict before the user taps Accept.
 */
object WorkspaceGuard {

    /** Locations inside the workspace that would execute code if written. */
    private val WRITE_DENY = listOf(
        ".git/hooks/",
        ".git/config",
        ".git/modules/",
        ".git/worktrees/",
        ".excode/runtime/",
    )

    /** Engine files that live inside the workspace tree but are never app data. */
    private val READ_DENY = setOf("run/core.sock", "run/core.token", "core.token")

    class GuardException(val code: String, message: String) : IOException(message)

    fun resolve(root: File, relative: String): File {
        if (relative.any { it.isISOControl() }) throw GuardException("path_forbidden", "control character in path")
        if (relative.isEmpty()) return root.canonicalFile
        if (relative.startsWith("/") || relative.startsWith("\\")) {
            throw GuardException("path_not_relative", "absolute path refused")
        }
        if (Regex("^[A-Za-z]:").containsMatchIn(relative)) {
            throw GuardException("path_not_relative", "drive path refused")
        }

        val base = root.canonicalFile
        val lexical = File(base, relative).absoluteFile
        // Links are checked before resolution, otherwise a link out of the tree
        // would simply look like an escaped path and lose its cause.
        if (crossesLink(base, lexical)) throw GuardException("path_symlink", "symbolic link refused")

        val candidate = lexical.canonicalFile
        if (!isInside(base, candidate)) throw GuardException("path_escape", "path leaves the workspace")
        return candidate
    }

    fun resolveExisting(root: File, relative: String): File {
        val file = resolve(root, relative)
        if (!file.isFile) throw GuardException("not_a_file", "not a regular file")
        if (relative(root, file) in READ_DENY) throw GuardException("path_forbidden", "engine file refused")
        return file
    }

    fun resolveForWrite(root: File, relative: String): File {
        val file = resolve(root, relative)
        val rel = relative(root, file)
        if (rel.isEmpty()) throw GuardException("path_forbidden", "workspace root refused")
        if (WRITE_DENY.any { rel == it || rel.startsWith(it) }) {
            throw GuardException("path_forbidden", "executable location refused")
        }
        if (rel in READ_DENY) throw GuardException("path_forbidden", "engine file refused")
        return file
    }

    /** Diff gate: the path an agent declared must be a writable workspace path. */
    fun validatePatchTarget(root: File, declared: String): File {
        val normalised = declared.trim().removePrefix("./")
        if (normalised.isEmpty()) throw GuardException("bad_path", "empty patch target")
        return resolveForWrite(root, normalised)
    }

    fun isInside(root: File, candidate: File): Boolean {
        val base: Path = root.canonicalFile.toPath()
        val target: Path = candidate.canonicalFile.toPath()
        return target == base || target.startsWith(base)
    }

    fun relative(root: File, candidate: File): String {
        val base = root.canonicalFile.toPath()
        val target = candidate.canonicalFile.toPath()
        if (target == base) return ""
        if (!target.startsWith(base)) return candidate.path
        return base.relativize(target).joinToString("/")
    }

    /** True when any segment between the root and the target is a symbolic link. */
    private fun crossesLink(root: File, candidate: File): Boolean {
        var current: Path? = candidate.toPath()
        val base = root.canonicalFile.toPath()
        while (current != null) {
            if (Files.isSymbolicLink(current)) return true
            if (current == base) return false
            val parent: Path? = current.parent
            if (parent == null || parent == current) return false
            current = parent
        }
        return false
    }

    /** Bounded read used before handing file content to an agent or a model. */
    fun readCapped(root: File, relative: String, capBytes: Int = 1 shl 20): String {
        val file = resolveExisting(root, relative)
        if (file.length() > capBytes) throw GuardException("too_large", "file exceeds the read cap")
        return file.readText()
    }

    fun exists(root: File, relative: String): Boolean = runCatching {
        Files.exists(resolve(root, relative).toPath(), LinkOption.NOFOLLOW_LINKS)
    }.getOrDefault(false)
}
