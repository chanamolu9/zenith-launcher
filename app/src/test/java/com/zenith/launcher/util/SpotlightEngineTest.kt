package com.zenith.launcher.util

import com.zenith.launcher.model.QuickNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpotlightEngineTest {

    @Test
    fun `evaluates arithmetic with operator precedence and parentheses`() {
        val ans = SpotlightEngine.evaluate("(12 + 8) * 3 - 10 / 2")
        assertNotNull(ans)
        assertEquals(SpotlightKind.CALCULATOR, ans!!.kind)
        assertEquals("55", ans.copyText)
        assertEquals("= 55", ans.value)
    }

    @Test
    fun `evaluates decimals powers and unary minus`() {
        val ans = SpotlightEngine.evaluate("185 * 1.15")
        assertNotNull(ans)
        assertEquals("212.75", ans!!.copyText)

        val power = SpotlightEngine.evaluate("2^8 - 6")
        assertNotNull(power)
        assertEquals("250", power!!.copyText)

        val neg = SpotlightEngine.evaluate("-5 + 12")
        assertNotNull(neg)
        assertEquals("7", neg!!.copyText)
    }

    @Test
    fun `ignores division by zero plain numbers and app names`() {
        assertNull(SpotlightEngine.evaluate("10 / 0"))
        assertNull(SpotlightEngine.evaluate("2026"))
        assertNull(SpotlightEngine.evaluate("whatsapp"))
        assertNull(SpotlightEngine.evaluate("10 +"))
    }

    @Test
    fun `converts temperatures and common units accurately`() {
        val temp = SpotlightEngine.evaluate("41f to c")
        assertNotNull(temp)
        assertEquals(SpotlightKind.CONVERSION, temp!!.kind)
        assertEquals("5", temp.copyText)
        assertEquals("5 °C", temp.value)

        val dist = SpotlightEngine.evaluate("10 km in mi")
        assertNotNull(dist)
        assertEquals("6.2137", dist!!.copyText)

        val weight = SpotlightEngine.evaluate("100 kg to lb")
        assertNotNull(weight)
        assertEquals("220.4623", weight!!.copyText)
    }

    @Test
    fun `note search excludes completed notes`() {
        val done = QuickNote(id = "done", text = "buy milk completed", completed = true)
        val active = QuickNote(id = "active", text = "buy milk active")
        assertEquals(listOf(active), SpotlightEngine.searchNotes("milk", listOf(done, active)))
    }

}
