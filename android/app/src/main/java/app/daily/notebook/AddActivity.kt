package app.daily.notebook

import android.app.Activity
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import app.daily.notebook.core.Category
import app.daily.notebook.core.guess
import app.daily.notebook.core.money
import app.daily.notebook.core.often
import app.daily.notebook.core.read
import app.daily.notebook.core.thousands

/** The entry window: one line, "5000 lunch", over whatever is open. */
class AddActivity : Activity() {
    private lateinit var text: EditText
    private lateinit var status: TextView
    private lateinit var chips: Flow
    private var chosen: String? = null                  // the category that was tapped; before that it follows the word
    private var all = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        chosen = state?.getString("chosen"); all = state?.getBoolean("all") ?: false
        window.setDecorFitsSystemWindows(false)
        setContentView(R.layout.add)
        text = findViewById(R.id.text); status = findViewById(R.id.status); chips = findViewById(R.id.chips)
        findViewById<View>(R.id.outside).apply {
            setOnApplyWindowInsetsListener { v, i -> i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()).let { v.setPadding(it.left, it.top, it.right, it.bottom) }; WindowInsets.CONSUMED }
            setOnClickListener { if (text.text.isBlank()) finish() }        // a slip beside the card does not lose what was written
        }
        findViewById<View>(R.id.save).setOnClickListener { save() }
        text.setOnEditorActionListener { _, what, key -> if (what == EditorInfo.IME_ACTION_DONE || key != null) { save(); true } else false }
        text.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable) = show()
            override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
        })
        text.requestFocus()
        show()
    }

    override fun onWindowFocusChanged(has: Boolean) { super.onWindowFocusChanged(has); if (has) text.post { window.insetsController?.show(WindowInsets.Type.ime()) } }
    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putString("chosen", chosen); out.putBoolean("all", all) }

    private fun show() {
        val book = Keeper.book(this); val line = read(text.text.toString()); val category = book.category(chosen ?: book.guess(line.word))
        status.setTextColor(getColor(R.color.text))
        status.text = when {
            line.amount != null -> "${money(line.amount)} dinar, ${category.name}, today"
            line.word.isEmpty() -> "The amount, and what it was"
            else -> "Write the amount too, for example 5000."
        }
        chips.removeAllViews()
        line.amount?.let { thousands(it) }?.let { n -> chip("${money(n)}?") { text.setText("${money(n)} ${line.word}".trim()); text.setSelection(text.length()) } }
        val some = if (chosen == null && line.word.isEmpty()) book.often() else listOf(category) + (book.often() - category)
        for (x in if (all) book.categories else some.take(2)) chip(x)?.isSelected = x == category && (chosen != null || line.word.isNotEmpty())
        if (!all && some.size > 2) chip("More") { all = true; show() }
    }

    private fun chip(x: Category) = chip(x.name) { chosen = x.id; show() }
    private fun chip(name: String, tap: () -> Unit): TextView? = (layoutInflater.inflate(R.layout.chip, chips, false) as TextView).apply { text = name; setOnClickListener { tap() }; chips.addView(this) }

    private fun save() {
        val line = read(text.text.toString())
        val no = Keeper.act(this, "add", listOf(text.text.toString()) + listOfNotNull(chosen))
        if (no.isNotEmpty()) { status.text = no; status.setTextColor(getColor(R.color.red)); return }
        Toast.makeText(applicationContext, "${money(line.amount!!)} saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}
