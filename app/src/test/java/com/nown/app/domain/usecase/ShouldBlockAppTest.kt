package com.nown.app.domain.usecase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShouldBlockAppTest {
    @Test
    fun `blocks selected app only while session is active`() {
        var active = true
        val selected = setOf("com.example.blocked")
        val rule = ShouldBlockApp(
            isSessionActive = { active },
            selectedPackages = { selected },
        )

        assertTrue(rule("com.example.blocked"))
        assertFalse(rule("com.example.allowed"))

        active = false
        assertFalse(rule("com.example.blocked"))
    }

    @Test
    fun `never blocks package protected by policy even if preferences contain it`() {
        val rule = ShouldBlockApp(
            isSessionActive = { true },
            selectedPackages = { setOf("com.example.home") },
            isPackageBlockable = { it != "com.example.home" },
        )

        assertFalse(rule("com.example.home"))
    }
}
