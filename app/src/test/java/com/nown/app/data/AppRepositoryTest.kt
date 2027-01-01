package com.nown.app.data

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import com.nown.app.domain.usecase.ShouldBlockApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTelephony

/**
 * Which apps can be paused, on a phone set to German. None of the essential apps
 * here is on the fixed list or has an English name, so only the system can tell.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de")
class AppRepositoryTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val telecom = shadowOf(context.getSystemService(TelecomManager::class.java))
    private val packages = shadowOf(context.packageManager)
    private val repository = AppRepository(context)

    @Before
    fun startWithoutDefaults() {
        telecom.setDefaultDialerPackage(null)
        ShadowTelephony.ShadowSms.setDefaultSmsPackage(null)
        // Like Android: several handlers without a default resolve to the chooser.
        packages.setShouldShowActivityChooser(true)
    }

    @Test
    fun `the default dialer cannot be paused whatever its name`() {
        install(PHONE, "Telefon")
        telecom.setDefaultDialerPackage(PHONE)

        assertProtected(PHONE)
    }

    @Test
    fun `the preinstalled dialer stays protected next to another default`() {
        install(PHONE, "Telefon", system = true, handles = actionFilter(Intent.ACTION_DIAL))
        install(OTHER, "Anrufer", handles = actionFilter(Intent.ACTION_DIAL))
        telecom.setDefaultDialerPackage(OTHER)

        assertProtected(PHONE)
        assertProtected(OTHER)
    }

    @Test
    fun `the default SMS app cannot be paused`() {
        install(OTHER, "Nachrichten")
        ShadowTelephony.ShadowSms.setDefaultSmsPackage(OTHER)

        assertProtected(OTHER)
    }

    @Test
    fun `preinstalled settings, clock, camera and maps cannot be paused`() {
        val essentials = mapOf(
            "de.example.einstellungen" to actionFilter(Settings.ACTION_SETTINGS),
            "de.example.uhr" to actionFilter(AlarmClock.ACTION_SHOW_ALARMS),
            "de.example.kamera" to actionFilter(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            "de.example.karten" to actionFilter(Intent.ACTION_VIEW).apply { addDataScheme("geo") },
        )
        essentials.forEach { (packageName, filter) ->
            install(packageName, packageName.substringAfterLast('.'), system = true, handles = filter)
        }
        // A second handler for each, so none is protected only for being the single answer.
        essentials.values.forEachIndexed { index, filter -> install("$OTHER$index", "App $index", handles = filter) }

        essentials.keys.forEach(::assertProtected)
    }

    @Test
    fun `an installed app that Android opens for alarms cannot be paused`() {
        install(OTHER, "Wecker", handles = actionFilter(AlarmClock.ACTION_SHOW_ALARMS))

        assertProtected(OTHER)
    }

    @Test
    fun `an app that only answers the same request can be paused`() {
        val filter = actionFilter(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        install("de.example.kamera", "Kamera", system = true, handles = filter)
        install(OTHER, "Fotos teilen", handles = filter)

        assertPausable(OTHER)
    }

    @Test
    fun `an English label alone does not protect an app`() {
        install(OTHER, "Clock")

        assertPausable(OTHER)
    }

    @Test
    fun `the fixed list protects when the system names no app`() {
        install("com.google.android.dialer", "Telefon")
        install("com.google.android.apps.maps", "Maps")

        assertProtected("com.google.android.dialer")
        assertProtected("com.google.android.apps.maps")
    }

    @Test
    fun `launchers and Nown itself cannot be paused`() {
        install(OTHER, "Startbildschirm", handles = actionFilter(Intent.ACTION_MAIN, Intent.CATEGORY_HOME))

        assertProtected(OTHER)
        assertFalse(repository.isBlockablePackage(context.packageName))
    }

    @Test
    fun `reading the installed apps picks up a changed default`() {
        install(PHONE, "Telefon")
        install(OTHER, "Anrufer")
        telecom.setDefaultDialerPackage(PHONE)
        assertFalse(repository.isBlockablePackage(PHONE))
        assertTrue(repository.isBlockablePackage(OTHER))

        telecom.setDefaultDialerPackage(OTHER)
        // What Nown does on every resume, before it cleans the selection.
        assertEquals(setOf(PHONE, OTHER), repository.loadLaunchablePackageNames())

        assertTrue(repository.isBlockablePackage(PHONE))
        assertFalse(repository.isBlockablePackage(OTHER))
    }

    @Test
    fun `an app selected earlier is not blocked once it is the default dialer`() {
        install(PHONE, "Telefon")
        install(OTHER, "Spiel")
        val shouldBlock = ShouldBlockApp(
            isSessionActive = { true },
            selectedPackages = { setOf(PHONE, OTHER) },
            isPackageBlockable = repository::isBlockablePackage,
        )
        telecom.setDefaultDialerPackage(PHONE)

        assertFalse(shouldBlock(PHONE))
        assertTrue(shouldBlock(OTHER))
    }

    /** The blocker and the picker must agree. */
    private fun assertProtected(packageName: String) = assertEssential(packageName, expected = true)

    private fun assertPausable(packageName: String) = assertEssential(packageName, expected = false)

    private fun assertEssential(packageName: String, expected: Boolean) {
        val inPicker = repository.loadLaunchableApps().single { it.app.packageName == packageName }.app
        assertEquals("$packageName is essential in the picker", expected, inPicker.isEssential)
        assertEquals("$packageName is blockable", !expected, repository.isBlockablePackage(packageName))
    }

    private fun actionFilter(action: String, category: String? = null) = IntentFilter(action).apply {
        addCategory(Intent.CATEGORY_DEFAULT)
        category?.let(::addCategory)
    }

    private fun install(packageName: String, label: String, system: Boolean = false, handles: IntentFilter? = null) {
        val info = PackageInfo().apply {
            this.packageName = packageName
            applicationInfo = ApplicationInfo().apply {
                this.packageName = packageName
                nonLocalizedLabel = label
                flags = ApplicationInfo.FLAG_INSTALLED or if (system) ApplicationInfo.FLAG_SYSTEM else 0
            }
        }
        packages.installPackage(info)
        val activity = ComponentName(packageName, "$packageName.Main")
        packages.addActivityIfNotPresent(activity)
        packages.addIntentFilterForActivity(
            activity,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
        handles?.let { packages.addIntentFilterForActivity(activity, it) }
    }

    private companion object {
        const val PHONE = "de.example.telefon"
        const val OTHER = "de.example.andere"
    }
}
