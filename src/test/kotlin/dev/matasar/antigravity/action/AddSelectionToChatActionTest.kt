package dev.matasar.antigravity.action

import org.junit.Assert.assertEquals
import org.junit.Test

class AddSelectionToChatActionTest {

    @Test
    fun `formats relative path with multi-line selection`() {
        val result = AddSelectionToChatAction.formatSelectionMention(
            filePath = "/workspace/app/src/main/Foo.kt",
            projectBasePath = "/workspace/app",
            startLine = 10,
            endLine = 25,
        )
        assertEquals("@src/main/Foo.kt#L10-25 ", result)
    }

    @Test
    fun `formats relative path with single-line selection`() {
        val result = AddSelectionToChatAction.formatSelectionMention(
            filePath = "/workspace/app/src/main/Foo.kt",
            projectBasePath = "/workspace/app/",
            startLine = 42,
            endLine = 42,
        )
        assertEquals("@src/main/Foo.kt#L42 ", result)
    }

    @Test
    fun `formats relative path without selection`() {
        val result = AddSelectionToChatAction.formatSelectionMention(
            filePath = "/workspace/app/README.md",
            projectBasePath = "/workspace/app",
            startLine = null,
            endLine = null,
        )
        assertEquals("@README.md ", result)
    }

    @Test
    fun `keeps absolute path when file is outside project`() {
        val result = AddSelectionToChatAction.formatSelectionMention(
            filePath = "/tmp/other/Scratch.kt",
            projectBasePath = "/workspace/app",
            startLine = 3,
            endLine = 8,
        )
        assertEquals("@/tmp/other/Scratch.kt#L3-8 ", result)
    }

    @Test
    fun `does not strip sibling directory with shared prefix`() {
        val result = AddSelectionToChatAction.formatSelectionMention(
            filePath = "/workspace/app-extra/Foo.kt",
            projectBasePath = "/workspace/app",
            startLine = 1,
            endLine = 5,
        )
        assertEquals("@/workspace/app-extra/Foo.kt#L1-5 ", result)
    }

    @Test
    fun `normalizes Windows backslashes`() {
        val result = AddSelectionToChatAction.formatSelectionMention(
            filePath = "C:\\Users\\dev\\proj\\src\\Main.kt",
            projectBasePath = "C:\\Users\\dev\\proj",
            startLine = 12,
            endLine = 20,
        )
        assertEquals("@src/Main.kt#L12-20 ", result)
    }
}
