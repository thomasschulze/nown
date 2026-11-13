package com.nown.app.nfc

import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuckTapHandlerTest {
    @Test
    fun `unrecognized puck is rejected before session or start checks`() {
        var sessionChecked = false
        var startChecked = false
        val handler = PuckTapHandler(
            isSessionActive = {
                sessionChecked = true
                false
            },
            currentStartDestination = {
                startChecked = true
                StartSessionDestination.CONFIRM
            },
        )

        val result = handler.handle(PuckTapped(recognized = false))

        assertEquals(PuckTapResult.InvalidPuck, result)
        assertFalse(sessionChecked)
        assertFalse(startChecked)
    }

    @Test
    fun `recognized puck during active session requests end confirmation`() {
        var startChecked = false
        val handler = PuckTapHandler(
            isSessionActive = { true },
            currentStartDestination = {
                startChecked = true
                StartSessionDestination.CONFIRM
            },
        )

        val result = handler.handle(PuckTapped(recognized = true))

        assertEquals(
            PuckTapResult.OpenUi(
                action = PendingUiAction.END_CONFIRM,
                acknowledge = true,
            ),
            result,
        )
        assertFalse(startChecked)
    }

    @Test
    fun `recognized puck requests a start and vibrates only when ready to confirm`() {
        StartSessionDestination.entries.forEach { destination ->
            val handler = PuckTapHandler(
                isSessionActive = { false },
                currentStartDestination = { destination },
            )

            val result = handler.handle(PuckTapped(recognized = true))
            val openUi = result as PuckTapResult.OpenUi

            assertEquals(PendingUiAction.START, openUi.action)
            assertEquals(destination == StartSessionDestination.CONFIRM, openUi.acknowledge)
        }
    }

    @Test
    fun `recognized ready puck is acknowledged before start confirmation`() {
        val handler = PuckTapHandler(
            isSessionActive = { false },
            currentStartDestination = { StartSessionDestination.CONFIRM },
        )

        val result = handler.handle(PuckTapped(recognized = true)) as PuckTapResult.OpenUi

        assertEquals(PendingUiAction.START, result.action)
        assertTrue(result.acknowledge)
    }
}
