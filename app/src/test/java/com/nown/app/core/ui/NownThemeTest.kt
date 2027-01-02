package com.nown.app.core.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.nown.app.testing.ComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Material components in Nown never show Material's own (lilac) colors, and their text stays readable. */
class NownThemeTest : ComposeUiTest() {
    private lateinit var colors: ColorScheme

    @Before
    fun setUp() {
        setNownContent { colors = MaterialTheme.colorScheme }
        compose.waitForIdle()
    }

    @Test
    fun `no color role falls back to the Material default`() {
        val defaults = rolesOf(lightColorScheme())
        assertTrue("Roles found: ${defaults.keys}", defaults.size >= 36)

        // White text and the black scrim are the same in both.
        val neutral = setOf(Color.White, Color.Black)
        val fallbacks = rolesOf(colors).filter { (role, color) -> color == defaults[role] && color !in neutral }

        assertEquals(emptyMap<String, Color>(), fallbacks)
    }

    @Test
    fun `text on dialogs, menus and sheets meets WCAG AA`() {
        val containers = rolesOf(colors).filterKeys { it.startsWith("SurfaceContainer") }
        assertEquals(5, containers.size)
        val texts = with(colors) { listOf(onSurface, onSurfaceVariant, primary, error) } + NownSuccess

        for ((role, container) in containers) {
            for (text in texts) {
                val contrast = contrast(text, container)
                assertTrue("$text on $role has only $contrast:1", contrast >= 4.5f)
            }
        }
    }

    /**
     * Every color of the scheme by role, read by reflection so that roles Material adds
     * later are checked too. The "fixed" roles are left out: no Material component uses them.
     */
    private fun rolesOf(scheme: ColorScheme): Map<String, Color> = ColorScheme::class.java.methods
        .filter { it.name.startsWith("get") && it.returnType == Long::class.javaPrimitiveType && "Fixed" !in it.name }
        .associate { it.name.removePrefix("get").substringBefore('-') to Color((it.invoke(scheme) as Long).toULong()) }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
