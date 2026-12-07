package com.bayiptv.app

import android.text.TextUtils
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Date

class GuideScreen(private val act: MainActivity) {
    private val hours = 24
    private val hourPx = act.dp(220)
    private val nameW = act.dp(140)
    private val rowH = act.dp(60)
    private val start = System.currentTimeMillis() / 1800_000L * 1800_000L
    private val end = start + hours * 3600_000L
    private val all = Session.visible.filter { it.type == Item.LIVE && Epg.has(it.tvgId) }
    private val groups = all.map { it.group }.distinct()
    private var shown = all
    private val time = DateFormat.getTimeFormat(act)
    private val scroller = HorizontalScrollView(act).apply { isFillViewport = true }
    private val rows = RecyclerView(act).apply { layoutManager = LinearLayoutManager(act) }

    private fun x(t: Long): Int = ((t - start) * hourPx / 3600_000L).toInt()

    fun build(): View {
        if (all.isEmpty()) {
            return act.label(act.getString(R.string.guide_no_data), 14f, Palette.MUTED).apply { setPadding(act.dp(22), act.dp(28), act.dp(22), 0) }
        }
        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(12), act.dp(8), 0, 0)
        }
        if (groups.size > 1) {
            lateinit var pill: TextView
            pill = act.pill(act.getString(R.string.all_categories)) {
                act.pickList(act.getString(R.string.categories), listOf(act.getString(R.string.all_categories)) + groups, searchable = true) { i ->
                    val group = if (i == 0) null else groups[i - 1]
                    pill.text = group ?: act.getString(R.string.all_categories)
                    shown = if (group == null) all else all.filter { it.group == group }
                    rows.adapter?.notifyDataSetChanged()
                }
            }
            root.addView(pill, lp(WRAP, WRAP).apply { bottomMargin = act.dp(8) })
        }
        val width = nameW + hours * hourPx
        val header = FrameLayout(act)
        for (i in 0 until hours * 2) {
            header.addView(
                act.label(time.format(Date(start + i * 1800_000L)), 11f, Palette.MUTED, true),
                FrameLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = nameW + i * hourPx / 2 + act.dp(4) }
            )
        }
        val column = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(header, lp(width, act.dp(26)))
            addView(rows, lp(width, 0, 1f))
        }
        val nowLine = View(act).apply { setBackgroundColor(Palette.CORAL) }
        val canvas = FrameLayout(act).apply {
            addView(column, FrameLayout.LayoutParams(width, MATCH))
            addView(nowLine, FrameLayout.LayoutParams(act.dp(2), MATCH).apply {
                leftMargin = nameW + x(System.currentTimeMillis())
                topMargin = act.dp(26)
            })
        }
        scroller.addView(canvas, FrameLayout.LayoutParams(width, MATCH))
        scroller.viewTreeObserver.addOnScrollChangedListener {
            for (i in 0 until rows.childCount) (rows.getChildAt(i) as ViewGroup).getChildAt(1).translationX = scroller.scrollX.toFloat()
        }
        rows.adapter = RowAdapter()
        root.addView(scroller, lp(MATCH, 0, 1f))
        act.refresh = { rows.adapter?.notifyDataSetChanged() }
        return root
    }

    private inner class RowAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = shown.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val strip = FrameLayout(act)
            val name = act.label("", 12f, Palette.TEXT, true).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
                setPadding(act.dp(10), 0, act.dp(8), 0)
            }
            val row = FrameLayout(act).apply {
                layoutParams = RecyclerView.LayoutParams(MATCH, rowH)
                addView(strip, FrameLayout.LayoutParams(MATCH, MATCH).apply { leftMargin = nameW })
                addView(name, FrameLayout.LayoutParams(nameW - act.dp(4), rowH - act.dp(4)))
            }
            return object : RecyclerView.ViewHolder(row) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val item = shown[position]
            val row = holder.itemView as ViewGroup
            val strip = row.getChildAt(0) as FrameLayout
            val name = row.getChildAt(1) as TextView
            name.text = item.name
            name.pressable(Palette.RAISED, 10)
            name.translationX = scroller.scrollX.toFloat()
            name.setOnClickListener { play(holder) }
            strip.removeAllViews()
            val now = System.currentTimeMillis()
            Epg.between(item.tvgId, start, end).forEach { p ->
                val from = maxOf(p.start, start)
                val to = minOf(p.stop, end)
                val airing = p.start <= now && now < p.stop
                val cell = act.label(p.title, 12f, if (airing) Palette.ACCENT else Palette.TEXT, airing).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(act.dp(8), 0, act.dp(6), 0)
                    pressable(Palette.PANEL, 10)
                    setOnClickListener {
                        if (airing) play(holder)
                        else act.alert(item.name, "${time.format(Date(p.start))} – ${time.format(Date(p.stop))}\n${p.title}")
                    }
                }
                strip.addView(cell, FrameLayout.LayoutParams(maxOf(x(to) - x(from) - act.dp(3), act.dp(6)), rowH - act.dp(4)).apply { leftMargin = x(from) })
            }
        }

        private fun play(holder: RecyclerView.ViewHolder) {
            val pos = holder.bindingAdapterPosition
            if (pos >= 0) act.open(shown, pos)
        }
    }
}
