package com.nown.app.architecture

import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Guards hard rules from CLAUDE.md that the compiler cannot see. The checks
 * read the source tree, so they run as plain JVM tests without Robolectric and
 * catch a violation in CI before review.
 */
class ProjectRulesTest {

    @Test
    fun `lower packages do not reference the composition root`() {
        val violations = kotlinFilesIn(LOWER_PACKAGES).flatMap { file ->
            val allowed = ENTRY_POINT_IMPORTS[file.relativePath]
            file.referencesTo(COMPOSITION_ROOT).filterNot { it.reference == allowed }
        }

        assertNone("Lower packages must not reference $COMPOSITION_ROOT (see CLAUDE.md, code conventions)", violations)
    }

    @Test
    fun `core does not reference feature or blocking code`() {
        val violations = kotlinFilesIn(listOf("core")).flatMap { file ->
            file.referencesTo("com.nown.app.feature") + file.referencesTo("com.nown.app.blocking")
        }

        assertNone("core must not reference feature or blocking code (see CLAUDE.md, code conventions)", violations)
    }

    @Test
    fun `only the coordinator changes sessions through the repository`() {
        val violations = allKotlinFiles()
            .filterNot { it.relativePath == SESSION_COORDINATOR }
            .flatMap { it.matchesOf(SESSION_MUTATION) }

        assertNone("Session changes go through SessionRuntimeCoordinator (CLAUDE.md hard rule 6)", violations)
    }

    @Test
    fun `session mutation pattern still recognises the coordinator's calls`() {
        // Without this, a renamed field would let the rule above pass vacuously.
        val coordinator = allKotlinFiles().single { it.relativePath == SESSION_COORDINATOR }

        assertTrue(
            "SESSION_MUTATION no longer matches $SESSION_COORDINATOR; update the pattern",
            coordinator.matchesOf(SESSION_MUTATION).isNotEmpty(),
        )
    }

    @Test
    fun `no manifest requests network access`() {
        val manifests = SOURCE_SETS.listFiles().orEmpty()
            .map { File(it, "AndroidManifest.xml") }
            .filter { it.isFile }
        assertTrue("No AndroidManifest.xml found under ${SOURCE_SETS.absolutePath}", manifests.isNotEmpty())

        val violations = manifests.flatMap { manifest ->
            manifest.readLines().mapIndexedNotNull { index, line ->
                if (NETWORK_PERMISSION in line) Violation("${manifest.path}:${index + 1}", line.trim()) else null
            }
        }

        assertNone("Nown stays offline: no $NETWORK_PERMISSION (CLAUDE.md hard rule 8)", violations)
    }

    private data class SourceFile(val relativePath: String, val lines: List<String>) {
        /** References to [pkg] itself (e.g. a wildcard import) or anything inside it. */
        fun referencesTo(pkg: String): List<Violation> =
            lines.withIndex()
                .filterNot { (_, line) -> line.startsWith("package ") }
                .flatMap { (index, line) ->
                    REFERENCE.findAll(line)
                        .map { it.value }
                        .filter { it == pkg || it.startsWith("$pkg.") }
                        .map { Violation("$relativePath:${index + 1}", it) }
                        .toList()
                }

        fun matchesOf(pattern: Regex): List<Violation> =
            lines.withIndex().flatMap { (index, line) ->
                pattern.findAll(line).map { Violation("$relativePath:${index + 1}", it.value) }.toList()
            }
    }

    private data class Violation(val location: String, val reference: String)

    private fun allKotlinFiles(): List<SourceFile> {
        assertTrue("Source root not found: ${SOURCE_ROOT.absolutePath}", SOURCE_ROOT.isDirectory)
        return SOURCE_ROOT.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .map { SourceFile(it.relativeTo(SOURCE_ROOT).invariantSeparatorsPath, it.readLines()) }
            .toList()
    }

    private fun kotlinFilesIn(packages: List<String>): List<SourceFile> =
        allKotlinFiles().filter { file -> packages.any { file.relativePath.startsWith("$it/") } }

    private fun assertNone(rule: String, violations: List<Violation>) {
        if (violations.isNotEmpty()) {
            fail(violations.joinToString(prefix = "$rule:\n", separator = "\n") { "  ${it.location}  ${it.reference}" })
        }
    }

    private companion object {
        // Gradle runs unit tests with the module directory as working directory.
        val SOURCE_SETS = File("src")
        val SOURCE_ROOT = File("src/main/java/com/nown/app")

        const val COMPOSITION_ROOT = "com.nown.app.app"
        val LOWER_PACKAGES = listOf("core", "data", "domain", "session", "device", "blocking", "nfc")

        // The one documented exception: Android entry points read the
        // container from NownApplication, and nothing else from the root.
        val ENTRY_POINT_IMPORTS = mapOf(
            "blocking/service/NownAccessibilityService.kt" to "com.nown.app.app.NownApplication",
            "blocking/service/SessionForegroundService.kt" to "com.nown.app.app.NownApplication",
            "nfc/NfcUnlockActivity.kt" to "com.nown.app.app.NownApplication",
        )

        const val SESSION_COORDINATOR = "session/SessionRuntimeCoordinator.kt"
        val SESSION_MUTATION = Regex("""\b[sS]essionRepository\??\.(start|finish|finishExpired|emergencyUnlock)\(""")

        const val NETWORK_PERMISSION = "android.permission.INTERNET"

        // Fully qualified names in imports and in code.
        val REFERENCE = Regex("""\bcom\.nown\.app(\.\w+)+""")
    }
}
