package com.nown.app.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.contrast
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.GraphicsMode

/** The selected chip is recognisable at a glance. Measured on the drawn chips. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NownChipsTest : ComposeUiTest() {
    @Test
    fun `the selected chip stands out from the others and both labels are readable`() {
        setNownContent {
            NownPreviewSurface {
                NownChoiceChip(text = "15 min", selected = false, onClick = {})
                NownChoiceChip(text = "45 min", selected = true, onClick = {})
            }
        }
        val other = colorsOf("15 min")
        val selected = colorsOf("45 min")

        // WCAG 2.2: 3:1 for the state of a control (1.4.11), 4.5:1 for text (1.4.3).
        assertContrast("selected and other chip", 3f, selected.fill, other.fill)
        assertContrast("selected label", 4.5f, selected.label, selected.fill)
        assertContrast("other label", 4.5f, other.label, other.fill)
    }

    private class ChipColors(val fill: Color, val label: Color)

    /** Fill and label color, from the middle of the chip without its border and round ends. */
    private fun colorsOf(text: String): ChipColors {
        val pixels = compose.onNodeWithText(text).captureToImage().toPixelMap()
        val colors = (pixels.width / 4 until pixels.width * 3 / 4).flatMap { x ->
            (pixels.height / 4 until pixels.height * 3 / 4).map { y -> pixels[x, y] }
        }
        val fill = colors.groupingBy { it }.eachCount().maxBy { it.value }.key
        return ChipColors(fill, label = colors.maxBy { contrast(it, fill) })
    }

    private fun assertContrast(what: String, minimum: Float, a: Color, b: Color) {
        val contrast = contrast(a, b)
        assertTrue("$what: $a and $b have only $contrast:1", contrast >= minimum)
    }
}
