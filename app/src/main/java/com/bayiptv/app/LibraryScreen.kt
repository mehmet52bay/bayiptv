package com.bayiptv.app

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class LibraryScreen(private val act: MainActivity, private val section: String) {
    private val base: List<Item> = when (section) {
        MainActivity.FAV -> act.store.favorites().let { favs -> Session.visible.filter { it.key in favs } }
        else -> Session.visible.filter { it.type == section }
    }
    private val groups: List<Pair<String, Int>> = base.groupingBy { it.group }.eachCount().toList()
    private val poster = section == Item.MOVIE || section == Item.SERIES
    private var group: String? = null
    private var query = ""
    private val adapter = ItemAdapter(act.store, poster, onClick = act::open, onLong = act::itemMenu)
    private lateinit var empty: TextView
    private lateinit var categoryPill: TextView

    fun build(): View {
        val wide = act.wide()
        val root = LinearLayout(act).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(act.dp(12), act.dp(10), act.dp(12), 0)
        }
        val search = act.field(act.getString(R.string.search)).apply {
            addTextChangedListener {
                query = it?.toString().orEmpty()
                apply()
            }
        }
        val side = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        if (wide && groups.size > 1) {
            val cats = RecyclerView(act).apply {
                layoutManager = LinearLayoutManager(act)
                adapter = CategoryAdapter()
            }
            root.addView(cats, lp(act.dp(230), MATCH).apply { marginEnd = act.dp(12) })
            side.addView(search, lp(MATCH, WRAP))
        } else {
            val bar = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
            bar.addView(search, lp(0, WRAP, 1f))
            categoryPill = act.pill(act.getString(R.string.all_categories)) { pickCategory() }
            if (groups.size > 1) bar.addView(categoryPill, lp(WRAP, WRAP).apply { marginStart = act.dp(8) })
            side.addView(bar, lp(MATCH, WRAP))
        }
        empty = act.label(act.getString(if (Session.items.isEmpty()) R.string.empty_library else R.string.empty_section), 14f, Palette.MUTED).apply {
            setPadding(act.dp(6), act.dp(24), act.dp(6), 0)
        }
        side.addView(empty)
        val width = act.resources.configuration.screenWidthDp - if (wide) 470 else 24
        val span = if (poster) maxOf(2, width / 132) else if (wide) 2 else 1
        val grid = RecyclerView(act).apply {
            layoutManager = GridLayoutManager(act, span)
            adapter = this@LibraryScreen.adapter
            clipToPadding = false
            setPadding(0, act.dp(8), 0, act.dp(24))
        }
        side.addView(grid, lp(MATCH, 0, 1f))
        root.addView(side, if (wide) lp(0, MATCH, 1f) else lp(MATCH, 0, 1f))
        act.refresh = { adapter.refreshMeta() }
        apply()
        return root
    }

    private var seq = 0
    private val delayed = Runnable {
        val ticket = seq
        val g = group
        val q = query
        Bg.run({ filter(g, q) }) { result -> if (ticket == seq) result.onSuccess(::showList) }
    }

    private fun filter(g: String?, q: String): List<Item> =
        base.filter { (g == null || it.group == g) && (q.isBlank() || it.name.contains(q, true)) }

    private fun showList(list: List<Item>) {
        adapter.items = list
        empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun apply() {
        seq++
        empty.removeCallbacks(delayed)
        if (base.size < 5000) showList(filter(group, query)) else empty.postDelayed(delayed, 250)
    }

    private fun pickCategory() {
        val labels = listOf("${act.getString(R.string.all_categories)} (${base.size})") + groups.map { "${it.first} (${it.second})" }
        act.pickList(act.getString(R.string.categories), labels, searchable = true) { i ->
            group = if (i == 0) null else groups[i - 1].first
            categoryPill.text = group ?: act.getString(R.string.all_categories)
            apply()
        }
    }

    private inner class CategoryAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = groups.size + 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val view = act.label("", 13f).apply {
                setPadding(act.dp(14), act.dp(12), act.dp(14), act.dp(12))
                maxLines = 1
                layoutParams = RecyclerView.LayoutParams(MATCH, WRAP).apply { setMargins(act.dp(3), act.dp(3), act.dp(3), act.dp(3)) }
            }
            return object : RecyclerView.ViewHolder(view) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val name = if (position == 0) null else groups[position - 1].first
            val count = if (position == 0) base.size else groups[position - 1].second
            val selected = name == group
            (holder.itemView as TextView).apply {
                text = "${name ?: act.getString(R.string.all_categories)}  ·  $count"
                setTextColor(if (selected) Palette.INK else Palette.TEXT)
                setTypeface(act.display(), if (selected) Typeface.BOLD else Typeface.NORMAL)
                pressable(if (selected) Palette.ACCENT else Palette.PANEL, 12)
                setOnClickListener {
                    group = name
                    notifyDataSetChanged()
                    apply()
                }
            }
        }
    }
}
