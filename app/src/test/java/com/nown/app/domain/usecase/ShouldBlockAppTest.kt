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

    @Test
    fun `inactive session never blocks selected package`() {
        val rule = ShouldBlockApp(
            isSessionActive = { false },
            selectedPackages = { setOf("com.example.blocked") },
        )

        assertFalse(rule("com.example.blocked"))
    }

    @Test
    fun `unselected package is never blocked`() {
        val rule = ShouldBlockApp(
            isSessionActive = { true },
            selectedPackages = { setOf("com.example.blocked") },
            isPackageBlockable = { true },
        )

        assertFalse(rule("com.example.allowed"))
    }

    @Test
    fun `rule reads current selection instead of capturing stale preferences`() {
        var selected = setOf("com.example.first")
        val rule = ShouldBlockApp(
            isSessionActive = { true },
            selectedPackages = { selected },
        )

        assertTrue(rule("com.example.first"))
        assertFalse(rule("com.example.second"))

        selected = setOf("com.example.second")

        assertFalse(rule("com.example.first"))
        assertTrue(rule("com.example.second"))
    }
}
