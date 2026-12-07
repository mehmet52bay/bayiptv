package com.bayiptv.app

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.addTextChangedListener

object Palette {
    val BG = 0xFF0B0D10.toInt()
    val PANEL = 0xFF151A21.toInt()
    val RAISED = 0xFF212A35.toInt()
    val TEXT = 0xFFF2F0EA.toInt()
    val MUTED = 0xFF8D97A5.toInt()
    val ACCENT = 0xFFFFB020.toInt()
    val CORAL = 0xFFFF5A4E.toInt()
    val INK = 0xFF14100A.toInt()
}

const val MATCH = -1
const val WRAP = -2

private var displayFont: Typeface? = null

fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.wide(): Boolean = resources.configuration.screenWidthDp >= 720

fun Context.display(): Typeface {
    displayFont?.let { return it }
    val tf = runCatching { ResourcesCompat.getFont(this, R.font.display) }.getOrNull() ?: Typeface.DEFAULT
    displayFont = tf
    return tf
}

fun Context.label(value: CharSequence, size: Float, color: Int = Palette.TEXT, bold: Boolean = false): TextView = TextView(this).apply {
    text = value
    textSize = size
    setTextColor(color)
    setTypeface(display(), if (bold) Typeface.BOLD else Typeface.NORMAL)
}

fun shape(color: Int, radius: Float, stroke: Int = 0, strokeWidth: Int = 0) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radius
    if (strokeWidth > 0) setStroke(strokeWidth, stroke)
}

fun View.pressable(color: Int, radiusDp: Int) {
    val r = context.dp(radiusDp).toFloat()
    background = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), shape(color, r, Palette.TEXT, context.dp(2)))
        addState(intArrayOf(android.R.attr.state_pressed), shape(Palette.RAISED, r))
        addState(intArrayOf(), shape(color, r))
    }
    isFocusable = true
    isClickable = true
    setOnFocusChangeListener { v, has -> v.animate().scaleX(if (has) 1.04f else 1f).scaleY(if (has) 1.04f else 1f).setDuration(120).start() }
}

fun Context.pill(value: CharSequence, filled: Boolean = false, onClick: () -> Unit): TextView =
    label(value, 13f, if (filled) Palette.INK else Palette.TEXT, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(11), dp(16), dp(11))
        pressable(if (filled) Palette.ACCENT else Palette.PANEL, 24)
        setOnClickListener { onClick() }
    }

fun Context.field(hintText: CharSequence, type: Int = InputType.TYPE_CLASS_TEXT): EditText = EditText(this).apply {
    hint = hintText
    inputType = type
    textSize = 15f
    setSingleLine(true)
    setTextColor(Palette.TEXT)
    setHintTextColor(Palette.MUTED)
    setPadding(dp(14), dp(12), dp(14), dp(12))
    background = shape(Palette.PANEL, dp(12).toFloat(), Palette.RAISED, dp(1))
}

fun Context.toast(value: CharSequence) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

fun Context.alert(title: CharSequence, message: CharSequence) {
    AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton(android.R.string.ok, null).show()
}

fun Context.describe(error: Throwable): String =
    if (error is UserError) getString(error.res) else getString(R.string.err_generic, error.message ?: error.javaClass.simpleName)

fun Context.progress(message: CharSequence): AlertDialog =
    AlertDialog.Builder(this).setMessage(message).setCancelable(false).show()

fun Context.form(title: CharSequence, fields: List<EditText>, ok: CharSequence, note: CharSequence? = null, submit: () -> Boolean) {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(10), dp(22), 0)
    }
    if (note != null) box.addView(label(note, 12f, Palette.MUTED).apply { setPadding(0, 0, 0, dp(10)) })
    fields.forEach { box.addView(it, lp(MATCH, WRAP).apply { bottomMargin = dp(10) }) }
    val dialog = AlertDialog.Builder(this).setTitle(title).setView(box)
        .setNegativeButton(android.R.string.cancel, null).setPositiveButton(ok, null).create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { if (submit()) dialog.dismiss() }
    }
    dialog.show()
}

fun Context.pickList(title: CharSequence, labels: List<String>, searchable: Boolean = false, onPick: (Int) -> Unit) {
    var shown: List<Int> = emptyList()
    val list = ListView(this)
    fun fill(q: String) {
        shown = labels.indices.asSequence().filter { q.isBlank() || labels[it].contains(q, true) }.take(600).toList()
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, shown.map { labels[it] })
    }
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(8), dp(14), 0)
    }
    if (searchable) box.addView(field(getString(R.string.search)).apply { addTextChangedListener { fill(it?.toString().orEmpty()) } }, lp(MATCH, WRAP))
    box.addView(list, lp(MATCH, WRAP))
    fill("")
    val dialog = AlertDialog.Builder(this).setTitle(title).setView(box).setNegativeButton(android.R.string.cancel, null).create()
    list.setOnItemClickListener { _, _, pos, _ ->
        dialog.dismiss()
        onPick(shown[pos])
    }
    dialog.show()
}
