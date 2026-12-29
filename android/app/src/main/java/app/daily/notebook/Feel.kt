package app.daily.notebook

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View

/** What the finger feels. The phone's own setting for touch vibration always comes first: when it is off, Android plays none of this. */
object Feel {
    private fun motor(c: Context) = c.getSystemService(VibratorManager::class.java).defaultVibrator

    /** on, off (in the settings of the phone), or none: the phone cannot vibrate. */
    @Suppress("DEPRECATION")                            // the only place where an app can see it
    fun state(c: Context) = if (!motor(c).hasVibrator()) "none" else if (Settings.System.getInt(c.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) "off" else "on"

    /** on: a tick. off: taken back. light: something chosen. no: refused. day: everything of the day is done. end: a goal or a tracker is finished. */
    fun play(v: View, what: String) {
        val new = Build.VERSION.SDK_INT >= 34
        when (what) {
            "on" -> v.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            "off" -> v.performHapticFeedback(if (new) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK)
            "light" -> v.performHapticFeedback(if (new) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
            "no" -> v.performHapticFeedback(HapticFeedbackConstants.REJECT)
            "day" -> steps(v, Triple(PRIMITIVE_TICK, .6f, 0), Triple(PRIMITIVE_CLICK, 1f, 90))
            "end" -> steps(v, Triple(PRIMITIVE_TICK, .5f, 0), Triple(PRIMITIVE_CLICK, .8f, 80), Triple(PRIMITIVE_THUD, 1f, 100))
        }
    }

    /** Some touches after each other: which one, how strong, and the pause before it in milliseconds. */
    @Suppress("DEPRECATION")
    private fun steps(v: View, vararg all: Triple<Int, Float, Int>) {
        val m = motor(v.context)
        if (!m.areAllPrimitivesSupported(*all.map { it.first }.toIntArray())) { play(v, "on"); v.postDelayed({ play(v, "on") }, 120); return }
        val e = VibrationEffect.startComposition().apply { for ((what, strong, wait) in all) addPrimitive(what, strong, wait) }.compose()
        if (Build.VERSION.SDK_INT >= 33) m.vibrate(e, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)) else m.vibrate(e, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
    }
}
