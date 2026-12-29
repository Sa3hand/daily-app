package app.daily.notebook

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup

/** Puts its children beside each other and starts a new line when there is no room. */
class Flow(c: Context, a: AttributeSet?) : ViewGroup(c, a) {
    private val gap = (8 * resources.displayMetrics.density).toInt()

    /** Goes through all children and returns the height. */
    private fun each(width: Int, put: (Int, Int, Int) -> Unit): Int {
        var x = 0; var y = 0; var line = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (x > 0 && x + v.measuredWidth > width) { x = 0; y += line + gap; line = 0 }
            put(i, x, y); x += v.measuredWidth + gap; line = maxOf(line, v.measuredHeight)
        }
        return y + line
    }

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        for (i in 0 until childCount) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        setMeasuredDimension(width, each(width) { _, _, _ -> })
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) { each(r - l) { i, x, y -> getChildAt(i).let { it.layout(x, y, x + it.measuredWidth, y + it.measuredHeight) } } }
}
