package com.example.cookbookai

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Những thẻ cùng màu, khoảng cách và góc bo như giao diện Người dùng. */
object AdminUi {
    fun dp(c: Context, d: Int): Int = (d * c.resources.displayMetrics.density + .5f).toInt()
    fun text(c: Context, s: String, size: Float = 14f, color: String = "#402A22", bold: Boolean = false): TextView =
        TextView(c).apply {
            text = s; textSize = size; setTextColor(Color.parseColor(color))
            if (bold) setTypeface(null, Typeface.BOLD)
            setLineSpacing(0f, 1.13f)
        }
    fun card(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 17), dp(c, 16), dp(c, 17), dp(c, 16))
        elevation = dp(c, 2).toFloat()
        background = GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = dp(c, 22).toFloat()
            setStroke(dp(c, 1), Color.parseColor("#F0D6C9"))
        }
    }
    fun addRow(parent: LinearLayout, child: View, c: Context, bottom: Int = 10) {
        parent.addView(child, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(c, bottom) })
    }
    fun action(c: Context, s: String, positive: Boolean, click: () -> Unit): TextView =
        text(c, s, 13f, if (positive) "#B5412B" else "#876B5D", true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(c, 15), dp(c, 11), dp(c, 15), dp(c, 11))
            setBackgroundResource(if (positive) R.drawable.bg_admin_v2_sand else R.drawable.bg_admin_v2_input)
            setOnClickListener { click() }
        }
}
