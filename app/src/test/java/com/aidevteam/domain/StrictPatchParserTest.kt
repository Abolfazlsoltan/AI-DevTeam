package com.aidevteam.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictPatchParserTest {
    @Test
    fun parsesFileBlocksAndStripsOuterMarkdownFences() {
        val raw = """
            Here are the updated files:
            === FILE: app/src/main/java/Main.kt ===
            ```kotlin
            fun main() { println("hello") }
            ```
            === FILE: README.md ===
            # Updated
            === END FILE ===
        """.trimIndent()
        val patches = StrictPatchParser.parse(raw)
        assertEquals(2, patches.size)
        assertEquals("app/src/main/java/Main.kt", patches[0].path)
        assertTrue(patches[0].content.contains("""println("hello")"""))
        assertTrue(!patches[0].content.contains("```"))
        assertEquals("README.md", patches[1].path)
        assertEquals("# Updated\n", patches[1].content)
    }

    @Test
    fun parsesFencedBlocksWithFileHeaderCommentsAsFallback() {
        val raw = """
            ```kotlin
            // file: src/Helper.kt
            object Helper { fun ping() = "pong" }
            ```
        """.trimIndent()
        val patches = StrictPatchParser.parse(raw)
        assertEquals(1, patches.size)
        assertEquals("src/Helper.kt", patches[0].path)
        assertTrue(patches[0].content.contains("fun ping()"))
    }

    @Test
    fun rejectsTraversalAbsoluteUnixWindowsAndUncPaths() {
        listOf(
            "../secrets.txt", "src/../secrets.txt", "/etc/passwd",
            "C:\\Windows\\win.ini", "c:/Windows/win.ini",
            "\\\\server\\share\\secret.txt", "//server/share/secret.txt",
            "app/.env", ".env.production", ".git/config",
            "config/local.properties", "app/keystore/release.jks",
        ).forEach { assertNull("Expected rejection for $it", StrictPatchParser.sanitizePath(it)) }
        assertEquals("app/src/Main.kt", StrictPatchParser.sanitizePath("./app/src/Main.kt"))
        assertEquals("app/src/Main.kt", StrictPatchParser.sanitizePath("app\\src\\Main.kt"))
    }

    @Test
    fun returnsEmptyListWhenModelOutputsOnlyProse() {
        assertTrue(StrictPatchParser.parse("Everything looks good, no changes needed.").isEmpty())
    }
}
