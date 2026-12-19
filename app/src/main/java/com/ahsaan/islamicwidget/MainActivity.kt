package com.ahsaan.islamicwidget

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Tiny launcher screen: the real product is the home-screen widget. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#10201C"))
            setPadding((32 * d).toInt(), 0, (32 * d).toInt(), 0)
        }
        fun tv(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt())
        }
        root.addView(tv("☪", 56f, Color.WHITE))
        root.addView(tv("Islamic Glass Calendar", 22f, Color.WHITE, true))
        root.addView(tv("Widget installed.\n\nLong-press your home screen → Widgets → Islamic Glass Calendar → drag it onto the screen.\n\nTap the widget any time to refresh its colors after changing wallpaper.", 15f, Color.parseColor("#B8D4CC")))
        setContentView(root)
    }
}
