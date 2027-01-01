package com.nown.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectedPackagesTest {
    private var system = setOf(PHONE)
    private var otherQuery: () -> Set<String>? = { emptySet() }
    private var reads = 0
    private var now = 0L
    private val background = ArrayDeque<Runnable>()
    private val protectedPackages = ProtectedPackages(
        ownPackage = "com.nown.app",
        systemQueries = listOf(
            {
                reads++
                system
            },
            { otherQuery() },
        ),
        refreshExecutor = background::addLast,
        elapsedRealtime = { now },
    )

    @Test
    fun `protects Nown, the fixed list and what the system names`() {
        assertTrue("com.nown.app" in protectedPackages)
        assertTrue("com.android.settings" in protectedPackages)
        assertTrue("com.example.Dialer" in protectedPackages)
        assertTrue(PHONE in protectedPackages)
        assertFalse(GAME in protectedPackages)
    }

    @Test
    fun `a changed default app counts without reopening Nown`() {
        assertFalse(GAME in protectedPackages)

        system = setOf(GAME)
        now += ProtectedPackages.REFRESH_AFTER_MS
        // The blocker's poll never waits for the system: the old answer, and a renewal.
        assertFalse(GAME in protectedPackages)
        assertEquals(1, reads)
        background.removeFirst().run()

        assertTrue(GAME in protectedPackages)
        assertFalse(PHONE in protectedPackages)
    }

    @Test
    fun `polling asks the system only after the interval and once at a time`() {
        repeat(20) { GAME in protectedPackages }
        assertEquals(1, reads)
        assertTrue(background.isEmpty())

        now += ProtectedPackages.REFRESH_AFTER_MS
        repeat(20) { GAME in protectedPackages }
        assertEquals(1, background.size)

        background.removeFirst().run()
        now += ProtectedPackages.REFRESH_AFTER_MS
        GAME in protectedPackages
        assertEquals(1, background.size)
    }

    @Test
    fun `a refresh counts at once`() {
        assertFalse(GAME in protectedPackages)
        system = setOf(GAME)

        protectedPackages.refresh()

        assertTrue(GAME in protectedPackages)
    }

    @Test
    fun `a query without an answer keeps its last one and does not hide the others`() {
        otherQuery = { setOf(SMS) }
        assertTrue(SMS in protectedPackages)

        listOf<() -> Set<String>?>({ null }, { error("service died") }).forEach { failing ->
            otherQuery = failing
            system = setOf(GAME)
            protectedPackages.refresh()

            assertTrue(SMS in protectedPackages)
            assertTrue(GAME in protectedPackages)
            assertFalse(PHONE in protectedPackages)
        }

        otherQuery = { emptySet() }
        protectedPackages.refresh()
        assertFalse(SMS in protectedPackages)
    }

    private companion object {
        const val PHONE = "de.example.telefon"
        const val SMS = "de.example.nachrichten"
        const val GAME = "de.example.spiel"
    }
}
