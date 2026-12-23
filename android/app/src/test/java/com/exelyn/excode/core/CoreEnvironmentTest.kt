package com.exelyn.excode.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The engine environment is constructed, never inherited. */
class CoreEnvironmentTest {

    private val files = File("/data/user/0/com.exelyn.excode/files")
    private val cache = File("/data/user/0/com.exelyn.excode/cache")
    private val libDir = File("/data/app/com.exelyn.excode/lib/arm64")
    private val home = File(files, "home")
    private val runtime = File(files, "run")

    private val env = coreEnvironment(files, cache, libDir, home, runtime)

    @Test
    fun onlyTheDocumentedVariablesArePresent() {
        assertEquals(
            setOf("PATH", "HOME", "TMPDIR", "EXCODE_RUN_DIR", "EXCODE_WORKSPACE", "LD_LIBRARY_PATH", "LANG", "TZ"),
            env.keys,
        )
    }

    @Test
    fun pathListsOnlyAppOwnedAndSystemDirectories() {
        val entries = env.getValue("PATH").split(":")

        assertEquals(
            listOf("${files.path}/userspace/bin", "${files.path}/userspace/usr/bin", "/system/bin"),
            entries,
        )
    }

    @Test
    fun homeAndTempStayInsideAppStorage() {
        assertTrue(env.getValue("HOME").startsWith(files.path))
        assertTrue(env.getValue("TMPDIR").startsWith(cache.path))
        assertTrue(env.getValue("EXCODE_RUN_DIR").startsWith(files.path))
        assertTrue(env.getValue("EXCODE_WORKSPACE").startsWith(files.path))
    }

    @Test
    fun interpreterAndTimezoneAreFixed() {
        assertEquals("C.UTF-8", env.getValue("LANG"))
        assertEquals("UTC", env.getValue("TZ"))
    }

    @Test
    fun noLoaderOrShellOverridesAreInjected() {
        for (name in listOf("LD_PRELOAD", "LD_LIBRARY_PATH_32", "SHELL", "ENV", "BASH_ENV", "PYTHONPATH")) {
            assertTrue("$name must not be set", name !in env)
        }
        assertEquals(libDir.path, env.getValue("LD_LIBRARY_PATH"))
    }
}
