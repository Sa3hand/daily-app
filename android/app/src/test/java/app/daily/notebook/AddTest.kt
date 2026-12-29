package app.daily.notebook

import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import app.daily.notebook.core.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddTest {
    @Before fun start() { Keeper.forget(); files() }
    private fun open() = Robolectric.buildActivity(AddActivity::class.java).setup().get()
    private fun AddActivity.type(s: String) = findViewById<EditText>(R.id.text).setText(s)
    private fun AddActivity.status() = findViewById<TextView>(R.id.status).text.toString()
    private fun AddActivity.chips() = findViewById<Flow>(R.id.chips).texts()
    private fun AddActivity.chip(s: String) = findViewById<Flow>(R.id.chips).all().first { it is TextView && it.text == s }
    private fun AddActivity.save() = findViewById<View>(R.id.save).performClick()

    @Test fun `5000 lunch and Done`() {
        val a = open(); assertTrue(a.findViewById<View>(R.id.text).hasFocus()); assertEquals(listOf("Food", "Groceries", "More"), a.chips())
        a.type("5000 lunch"); assertEquals("5,000 dinar, Food, today", a.status())
        a.findViewById<EditText>(R.id.text).onEditorAction(EditorInfo.IME_ACTION_DONE)
        assertTrue(a.isFinishing); assertEquals("5,000 saved", ShadowToast.getTextOfLatestToast())
        val e = Keeper.book(app).entries.single(); assertEquals(listOf(5000L, "lunch", "food", today()), listOf(e.amount, e.word, e.category, e.day))
    }

    @Test fun `5 offers 5,000`() {
        val a = open(); a.type("5 tea"); assertEquals("5 dinar, Food, today", a.status()); assertEquals("5,000?", a.chips()[0])
        a.chip("5,000?").performClick(); assertEquals("5,000 dinar, Food, today", a.status()); assertFalse(a.chips().any { it.endsWith("?") })
        a.save(); assertEquals(5000L, Keeper.book(app).entries.single().amount)
    }

    @Test fun `without an amount it says why and stays`() {
        val a = open(); a.type("lunch"); assertTrue(a.status().contains("amount")); a.save()
        assertFalse(a.isFinishing); assertTrue(a.status().contains("amount")); assertTrue(Keeper.book(app).entries.isEmpty())
        a.findViewById<View>(R.id.outside).performClick(); assertFalse("a slip does not lose the word", a.isFinishing)
        a.type(""); a.findViewById<View>(R.id.outside).performClick(); assertTrue(a.isFinishing)
    }

    @Test fun `another category is chosen, stays while typing, and is remembered`() {
        val a = open(); a.type("3000 present"); assertEquals(listOf("Other", "Food", "More"), a.chips())
        a.chip("More").performClick(); assertEquals(8, a.chips().size); a.chip("Clothes").performClick(); a.type("3000 present for Ali"); assertEquals("3,000 dinar, Clothes, today", a.status()); a.type("3000 present"); a.save()
        assertEquals("clothes", Keeper.book(app).entries.single().category)
        val b = open(); b.type("1000 Present"); assertEquals("1,000 dinar, Clothes, today", b.status())
    }

    @Test fun `a full phone is told and nothing is lost`() {
        java.io.File(app.filesDir, "book").writeText("in the way")            // a folder cannot be made here
        val a = open(); a.type("5000 lunch"); a.save(); assertTrue(a.status(), a.status().contains("could not be saved")); assertFalse(a.isFinishing); assertTrue(Keeper.book(app).entries.isEmpty())
    }

    @Test fun pictures() {
        fun card(f: AddActivity.() -> Unit) = open().run { f(); settle(); picture(findViewById<View>(R.id.card)) }
        fun some() = listOf("first" to card {}, "lunch" to card { type("5000 lunch") }, "five" to card { type("5 tea") }, "all" to card { type("25,000 نانی نیوەڕۆ"); chip("More").performClick() }, "refused" to card { type("lunch with friends in the new restaurant"); save() }, "large sum" to card { type("250,000 rent"); chip("More").performClick(); chip("Transport").performClick() })
        sheet("add-light", some(), 2); RuntimeEnvironment.setFontScale(1.5f); sheet("add-large", some(), 2); RuntimeEnvironment.setFontScale(1f); RuntimeEnvironment.setQualifiers("+night"); sheet("add-dark", some(), 2)
    }
}
