package dev.matasar.antigravity

import dev.matasar.antigravity.service.AntigravityCompanionService
import dev.matasar.antigravity.settings.AntigravitySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class InstallPromptTest {

    @Test
    fun `agyPathCandidates on Unix searches PATH and standard local directories`() {
        val pathEnv = listOf("/custom/bin", "", "/usr/bin").joinToString(File.pathSeparator)
        val candidates = AntigravitySettings.agyPathCandidates(
            pathEnv = pathEnv,
            userHome = "/home/alice",
            localAppData = null,
            windows = false,
        )

        assertEquals(
            listOf(
                File("/custom/bin", "agy").absolutePath,
                File("/usr/bin", "agy").absolutePath,
                "/home/alice/.local/bin/agy",
                "/opt/homebrew/bin/agy",
                "/usr/local/bin/agy",
            ),
            candidates,
        )
    }

    @Test
    fun `agyPathCandidates on Windows includes LOCALAPPDATA agy bin`() {
        val candidates = AntigravitySettings.agyPathCandidates(
            pathEnv = "/win/bin",
            userHome = "/users/alice",
            localAppData = "/users/alice/AppData/Local",
            windows = true,
        )

        assertEquals(
            listOf(
                File("/win/bin", "agy.exe").absolutePath,
                File("/users/alice/AppData/Local", "agy/bin/agy.exe").absolutePath,
                File("/users/alice", ".local/bin/agy.exe").absolutePath,
            ),
            candidates,
        )
    }

    @Test
    fun `resolvedAgyPath rejects directories and accepts executable files`() {
        val tempDir = Files.createTempDirectory("agy-test").toFile()
        try {
            val subDir = File(tempDir, "agy").apply { mkdirs() }
            val settings = AntigravitySettings()
            settings.agyPath = subDir.absolutePath
            assertFalse(
                "Directory path must not be treated as an executable agy binary",
                settings.resolvedAgyPath() == subDir.absolutePath,
            )

            val fakeBin = File(tempDir, "agy-bin").apply {
                writeText("#!/bin/sh\necho ok\n")
                setExecutable(true)
            }
            settings.agyPath = fakeBin.absolutePath
            assertEquals(fakeBin.absolutePath, settings.resolvedAgyPath())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `promptToInstallOnStartup defaults to true and persists toggle`() {
        val settings = AntigravitySettings()
        assertTrue(settings.promptToInstallOnStartup)
        settings.promptToInstallOnStartup = false
        assertFalse(settings.promptToInstallOnStartup)
        assertFalse(settings.state.promptToInstallOnStartup)
    }

    @Test
    fun `buildInstallInvocation on Windows uses PowerShell with official install script`() {
        val cmd = AntigravityCompanionService.buildInstallInvocation(windows = true, shell = "")
        assertEquals("powershell.exe", cmd[0])
        assertTrue(cmd.contains("-ExecutionPolicy"))
        assertTrue(cmd.contains("Bypass"))
        val script = cmd.last()
        assertTrue(script.contains(AntigravityCompanionService.INSTALL_PS1_URL))
        assertTrue(script.contains(AntigravityCompanionService.INSTALL_GUIDE_URL))
        assertTrue(script.contains("Read-Host"))
        assertFalse("Avoid double quotes in Windows -Command argv", script.contains('"'))
    }

    @Test
    fun `buildInstallInvocation on bash uses login interactive flags and temp-file download`() {
        val cmd = AntigravityCompanionService.buildInstallInvocation(windows = false, shell = "/bin/bash")
        assertEquals(listOf("/bin/bash", "-l", "-i", "-c"), cmd.dropLast(1))
        val script = cmd.last()
        assertTrue(script.contains(AntigravityCompanionService.INSTALL_SH_URL))
        assertTrue(script.contains("curl -fsSL"))
        assertTrue(script.contains("bash \"\$tmp\""))
        assertTrue(script.contains("read -r _reply"))
    }

    @Test
    fun `buildInstallInvocation on fish uses fish syntax and pipestatus`() {
        val cmd = AntigravityCompanionService.buildInstallInvocation(windows = false, shell = "/usr/bin/fish")
        assertEquals(listOf("/usr/bin/fish", "-l", "-i", "-c"), cmd.dropLast(1))
        val script = cmd.last()
        assertTrue(script.contains(AntigravityCompanionService.INSTALL_SH_URL))
        assertTrue(script.contains("\$pipestatus"))
        assertTrue(script.contains("read -P"))
    }

    @Test
    fun `buildInstallInvocation on POSIX sh omits login interactive flags`() {
        val cmd = AntigravityCompanionService.buildInstallInvocation(windows = false, shell = "/bin/sh")
        assertEquals(listOf("/bin/sh", "-c"), cmd.dropLast(1))
        assertTrue(cmd.last().contains("read -r _reply"))
    }
}
