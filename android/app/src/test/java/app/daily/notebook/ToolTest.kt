package app.daily.notebook

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Does the test tool really draw on this laptop? */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ToolTest {
    @Test fun draws() {
        val b = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        Canvas(b).drawRect(0f, 0f, 10f, 20f, Paint().apply { color = Color.RED })
        assertEquals(Color.RED, b.getPixel(5, 5)); assertEquals(0, b.getPixel(15, 5))
    }
}
