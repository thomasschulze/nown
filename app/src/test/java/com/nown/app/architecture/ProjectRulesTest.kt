package com.nown.app.architecture

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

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
    fun `composables get their state as parameters, not from the container`() {
        val violations = allKotlinFiles()
            .filter { it.relativePath == MAIN_COMPOSABLE || it.relativePath.startsWith("feature/") }
            .flatMap { it.matchesOf(CONTAINER_LOOKUP) }

        assertNone("Composables read Nown's state through NownAppController parameters", violations)
    }

    @Test
    fun `device does not reference feature, NFC, blocking or session code`() {
        val violations = kotlinFilesIn(listOf("device")).flatMap { file ->
            DEVICE_FORBIDDEN.flatMap { file.referencesTo(it) }
        }

        assertNone(
            "device reads the platform; features pass their details in (see CLAUDE.md, code conventions)",
            violations,
        )
    }

    @Test
    fun `screens use only core and domain`() {
        val violations = kotlinFilesIn(listOf("feature")).flatMap { file ->
            FEATURE_FORBIDDEN.flatMap { file.referencesTo(it) }
        }

        assertNone("Screens get plain values and callbacks; NownApp maps the rest (see CLAUDE.md)", violations)
    }

    @Test
    fun `domain and data do not reference Compose`() {
        val violations = kotlinFilesIn(listOf("domain", "data")).flatMap { it.matchesOf(COMPOSE_REFERENCE) }

        assertNone("domain and data stay free of UI types; screens own their UI models (see CLAUDE.md)", violations)
    }

    @Test
    fun `storage keys and the preferences source stay in data`() {
        val violations = allKotlinFiles()
            .filterNot { it.relativePath.startsWith("data/") || it.relativePath == CONTAINER_FILE }
            .flatMap { file -> STORAGE_INTERNALS.flatMap { file.referencesTo(it) } }

        assertNone("Other packages store through a data repository, not PreferenceKeys or the data source", violations)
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
    fun `settings pages open only through openSettingsPage`() {
        val violations = allKotlinFiles()
            .filterNot { it.relativePath in ACTIVITY_STARTERS }
            .flatMap { it.matchesOf(ACTIVITY_START) }

        assertNone("A missing or blocked page crashes a plain startActivity; use openSettingsPage()", violations)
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

    @Test
    fun `no app data leaves the device through backup or device transfer`() {
        val manifest = parseXml(File(SOURCE_SETS, "main/AndroidManifest.xml"))
        val application = manifest.getElementsByTagName("application").item(0) as Element
        assertEquals("allowBackup (hard rule 8)", "false", application.getAttribute("android:allowBackup"))
        assertEquals(
            "dataExtractionRules (hard rule 8)",
            "@xml/$EXTRACTION_RULES",
            application.getAttribute("android:dataExtractionRules"),
        )
        assertEquals(
            "fullBackupContent (hard rule 8)",
            "@xml/$LEGACY_BACKUP_RULES",
            application.getAttribute("android:fullBackupContent"),
        )

        // Android 12+: one section each for cloud backup and device transfer.
        val rules = parseXml(File(SOURCE_SETS, "main/res/xml/$EXTRACTION_RULES.xml"))
        for (section in listOf("cloud-backup", "device-transfer")) {
            val element = requireNotNull(rules.getElementsByTagName(section).item(0) as Element?) {
                "$EXTRACTION_RULES.xml has no <$section> section"
            }
            assertExcludesEverything("$EXTRACTION_RULES.xml <$section>", element)
        }

        // Android 8 to 11: the root element itself holds the rules.
        val legacy = parseXml(File(SOURCE_SETS, "main/res/xml/$LEGACY_BACKUP_RULES.xml"))
        assertExcludesEverything("$LEGACY_BACKUP_RULES.xml", legacy.documentElement)
    }

    private fun assertExcludesEverything(where: String, rules: Element) {
        assertEquals("$where must not include anything", 0, rules.getElementsByTagName("include").length)

        val excludes = rules.getElementsByTagName("exclude")
        val excludedDomains = (0 until excludes.length)
            .map { excludes.item(it) as Element }
            .filter { it.getAttribute("path") == "." }
            .map { it.getAttribute("domain") }
            .toSet()
        assertEquals("$where must exclude every domain", emptySet<String>(), ALL_DATA_DOMAINS - excludedDomains)
    }

    private fun parseXml(file: File): Document {
        assertTrue("Not found: ${file.absolutePath}", file.isFile)
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
    }

    private data class SourceFile(val relativePath: String, val lines: List<String>) {
        /** References to [pkg] itself (e.g. a wildcard import) or anything inside it. */
        fun referencesTo(pkg: String): List<Violation> = lines.withIndex()
            .filterNot { (_, line) -> line.startsWith("package ") }
            .flatMap { (index, line) ->
                REFERENCE.findAll(line)
                    .map { it.value }
                    .filter { it == pkg || it.startsWith("$pkg.") }
                    .map { Violation("$relativePath:${index + 1}", it) }
                    .toList()
            }

        fun matchesOf(pattern: Regex): List<Violation> = lines.withIndex().flatMap { (index, line) ->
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

        val DEVICE_FORBIDDEN = listOf("feature", "nfc", "blocking", "session").map { "com.nown.app.$it" }

        // MainActivity hands NownApp its controller; screens below get plain values.
        const val MAIN_COMPOSABLE = "app/NownApp.kt"
        val CONTAINER_LOOKUP = Regex("""\bNownApplication\b|\bAppContainer\b|\.container\b""")

        val FEATURE_FORBIDDEN = listOf("app", "data", "device", "session", "blocking", "nfc").map { "com.nown.app.$it" }

        // referencesTo only knows Nown's own packages, so library references need their own pattern.
        val COMPOSE_REFERENCE = Regex("""\bandroidx\.compose\.""")

        // AppContainer builds the data source; every other package goes through a repository.
        const val CONTAINER_FILE = "app/AppContainer.kt"
        val STORAGE_INTERNALS = listOf("com.nown.app.data.PreferenceKeys", "com.nown.app.data.PreferencesDataSource")

        const val SESSION_COORDINATOR = "session/SessionRuntimeCoordinator.kt"
        val SESSION_MUTATION = Regex("""\b[sS]ession(?:Repository|Store)\??\.(save|clear)\(""")

        // openSettingsPage itself, and the puck tap that opens Nown's own main screen.
        val ACTIVITY_STARTERS = setOf("device/SettingsPages.kt", "nfc/NfcUnlockActivity.kt")
        val ACTIVITY_START = Regex(
            """\bstartActivity(?:ForResult)?\b|^(?!.*openSettingsPage\().*SettingsLauncher\.launch\(.*""",
        )

        const val NETWORK_PERMISSION = "android.permission.INTERNET"

        const val EXTRACTION_RULES = "data_extraction_rules"
        const val LEGACY_BACKUP_RULES = "backup_rules"
        val ALL_DATA_DOMAINS = setOf(
            "root", "file", "database", "sharedpref", "external",
            "device_root", "device_file", "device_database", "device_sharedpref",
        )

        // Fully qualified names in imports and in code.
        val REFERENCE = Regex("""\bcom\.nown\.app(\.\w+)+""")
    }
}
