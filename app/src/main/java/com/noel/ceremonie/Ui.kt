package com.noel.ceremonie

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

internal const val NIGHT = 0xFF101C17.toInt()
internal const val PANEL = 0xFF1B2C24.toInt()
internal const val CARD = 0xFF24382D.toInt()
internal const val CARD2 = 0xFF2E4638.toInt()
internal const val CREAM = 0xFFFFF8EA.toInt()
internal const val MUTED = 0xFFC8D4C9.toInt()
internal const val GOLD = 0xFFF2C46D.toInt()
internal const val RED = 0xFFE06565.toInt()
internal const val GREEN = 0xFF54C284.toInt()
internal const val BLUE = 0xFF6BBEE8.toInt()
internal const val LINE = 0x55F2C46D.toInt()

internal fun dp(c: Context, v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), c.resources.displayMetrics).toInt()

internal fun sp(c: Context, v: Float): Float = v * State.scale

internal fun roundBg(fill: Int, stroke: Int = LINE, strokeDp: Int = 1, radiusDp: Int = 20): GradientDrawable {
    val d = GradientDrawable()
    d.shape = GradientDrawable.RECTANGLE
    d.setColor(fill)
    d.cornerRadius = radiusDp.toFloat()
    if (strokeDp > 0) d.setStroke(strokeDp, stroke)
    return d
}

internal fun pad(v: View, l: Int = 16, t: Int = 16, r: Int = 16, b: Int = 16) {
    val c = v.context
    v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b))
}

internal fun margins(v: View, l: Int = 0, t: Int = 8, r: Int = 0, b: Int = 8) {
    val p = v.layoutParams as? ViewGroup.MarginLayoutParams ?: return
    p.setMargins(dp(v.context, l), dp(v.context, t), dp(v.context, r), dp(v.context, b))
    v.layoutParams = p
}

internal fun txt(
    c: Context,
    text: String,
    size: Float = 16f,
    color: Int = CREAM,
    bold: Boolean = false,
    align: Int = Gravity.START,
    lineSpacing: Float = 1.18f
): TextView = TextView(c).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(c, size))
    setTextColor(color)
    if (bold) setTypeface(Typeface.DEFAULT_BOLD)
    gravity = align
    setLineSpacing(0f, lineSpacing)
}

internal fun card(c: Context, fill: Int = CARD, stroke: Int = LINE, radius: Int = 22): LinearLayout =
    LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = roundBg(fill, stroke, 1, radius)
        pad(this, 20, 18, 20, 18)
    }

internal fun action(
    c: Context,
    label: String,
    fill: Int = CARD2,
    fg: Int = CREAM,
    stroke: Int = LINE,
    size: Float = 15f,
    onClick: (() -> Unit)? = null
): Button = Button(c).apply {
    text = label
    isAllCaps = false
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(c, size))
    setTextColor(fg)
    background = roundBg(fill, stroke, if (stroke == 0) 0 else 1, 16)
    minHeight = dp(c, 52)
    pad(this, 14, 8, 14, 8)
    onClick?.let { setOnClickListener { it() } }
}

internal fun action(
    c: Context,
    label: String,
    fill: Int = CARD2,
    fg: Int = CREAM,
    size: Float = 15f,
    onClick: (() -> Unit)? = null
): Button = action(c, label, fill, fg, LINE, size, onClick)

internal fun row(c: Context, vararg views: View, gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout =
    LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
    }.also { l -> views.forEach { l.addView(it) } }

internal fun hspace(c: Context, w: Int): View = View(c).apply {
    layoutParams = LinearLayout.LayoutParams(dp(c, w), 1)
}

internal fun vibrate(c: Context, ms: Long = 80) {
    val v = c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        v.vibrate(ms)
    }
}

internal fun toast(c: Context, msg: String) {
    Toast.makeText(c, msg, Toast.LENGTH_SHORT).show()
}
