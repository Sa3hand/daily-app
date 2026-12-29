package app.daily.notebook.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingTest {
    private fun ok(amount: Long?, word: String, vararg texts: String) = texts.forEach { assertEquals(it, Line(amount, word), read(it)) }

    @Test fun `the same amount in many ways`() = ok(5000, "lunch",
        "5000 lunch", "lunch 5000", "5,000 lunch", "5.000 lunch", "5 000 lunch", "5k lunch", "5K lunch", "5 k lunch", "٥٠٠٠ lunch", "۵۰۰۰ lunch", "٥٬٠٠٠ lunch",
        "5 هەزار lunch", "5 hezar lunch", "5000lunch", "lunch5000", "lunch-5000", "5000 - lunch", "5000 iqd lunch", "lunch 5000 دینار", "  5000   lunch \n", "-5000 lunch")

    @Test fun `parts of a thousand and millions`() {
        ok(2500, "tea", "2.5k tea", "2.5 tea", "2,5 tea", "2500 tea", "٢٫٥ tea")
        ok(1_500_000, "rent", "1.5 million rent", "1,500,000 rent", "1.5 ملیۆن rent", "1 500 000 rent")
    }

    @Test fun `the price is taken, not the count or the phone number`() {
        ok(10000, "2 pizza", "2 pizza 10000", "10000 2 pizza")
        ok(5000, "07501234567", "07501234567 5000")
        ok(2000, "0750 123 4567", "0750 123 4567 2000")
        ok(3000, "a4 paper", "a4 paper 3000")
        ok(5000, "3 kebab", "3 kebab 5000", "5k 3 kebab")
    }

    @Test fun `words in Kurdish`() = ok(5000, "نانی نیوەڕۆ", "5000 نانی نیوەڕۆ", "نانی نیوەڕۆ ٥٠٠٠", "٥ هەزار نانی نیوەڕۆ")

    @Test fun `no amount`() {
        ok(null, "lunch", "lunch"); ok(null, "", "", "   ")
        assertEquals(null, read("0 tea").amount); assertEquals(null, read("9999999999 x").amount)
    }

    @Test fun `only an amount`() = ok(5000, "", "5000", "5k", "5,000 dinar")
    @Test fun `the largest amount`() = ok(999_999_999, "house", "999999999 house")
    @Test fun `no tab or line break gets into a word, and long ones are cut`() {
        assertEquals("a b c", read("5000 a\tb\nc").word)
        assertEquals(80, read("5000 " + "x".repeat(300)).word.length)
    }

    @Test fun `five alone can only mean five thousand`() {
        assertEquals(5000L, thousands(5)); assertEquals(249_000L, thousands(249)); assertEquals(null, thousands(250)); assertEquals(null, thousands(5000))
    }

    @Test fun `amounts are written with commas`() { assertEquals("1,234,567", money(1234567)); assertEquals("250", money(250)) }
}
