package com.bayiptv.app

import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load

class ItemAdapter(
    private val store: Store,
    private val poster: Boolean,
    private val fixedWidth: Boolean = false,
    private val onClick: (List<Item>, Int) -> Unit,
    private val onLong: (Item) -> Unit
) : RecyclerView.Adapter<ItemAdapter.Holder>() {

    class Holder(root: View, val image: ImageView, val letter: TextView, val title: TextView, val sub: TextView, val bar: ProgressBar, val heart: TextView) :
        RecyclerView.ViewHolder(root)

    private var favorites: Set<String> = store.favorites()
    var items: List<Item> = emptyList()
        set(value) {
            field = value
            favorites = store.favorites()
            notifyDataSetChanged()
        }

    fun refreshMeta() {
        favorites = store.favorites()
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val c = parent.context
        val letter = c.label("", if (poster) 30f else 16f, Palette.ACCENT, true).apply { gravity = Gravity.CENTER }
        val image = ImageView(c).apply { scaleType = if (poster) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER }
        val heart = c.label("♥", 14f, Palette.CORAL, true)
        val art = FrameLayout(c).apply {
            background = shape(Palette.RAISED, c.dp(10).toFloat())
            clipToOutline = true
            addView(letter, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(image, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        val title = c.label("", if (poster) 12f else 14f, Palette.TEXT, true).apply {
            maxLines = if (poster) 2 else 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val sub = c.label("", 11f, Palette.MUTED).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val bar = ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(Palette.ACCENT)
        }
        val root = LinearLayout(c).apply { pressable(Palette.PANEL, 14) }
        if (poster) {
            root.orientation = LinearLayout.VERTICAL
            root.setPadding(c.dp(6), c.dp(6), c.dp(6), c.dp(8))
            art.addView(heart, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.END or Gravity.TOP).apply { setMargins(0, c.dp(4), c.dp(7), 0) })
            root.addView(art, lp(MATCH, c.dp(if (fixedWidth) 150 else 172)))
            root.addView(title, lp(MATCH, c.dp(34)).apply { topMargin = c.dp(6) })
            root.addView(bar, lp(MATCH, c.dp(3)))
            sub.visibility = View.GONE
        } else {
            root.orientation = LinearLayout.HORIZONTAL
            root.gravity = Gravity.CENTER_VERTICAL
            root.setPadding(c.dp(10), c.dp(9), c.dp(12), c.dp(9))
            root.addView(art, lp(c.dp(62), c.dp(44)))
            val text = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(c.dp(12), 0, c.dp(8), 0)
                addView(title)
                addView(sub, lp(MATCH, WRAP).apply { topMargin = c.dp(2) })
                addView(bar, lp(MATCH, c.dp(3)).apply { topMargin = c.dp(5) })
            }
            root.addView(text, lp(0, WRAP, 1f))
            root.addView(heart)
        }
        val m = c.dp(5)
        root.layoutParams = RecyclerView.LayoutParams(if (fixedWidth) c.dp(126) else MATCH, WRAP).apply { setMargins(m, m, m, m) }
        return Holder(root, image, letter, title, sub, bar, heart)
    }

    override fun onBindViewHolder(h: Holder, position: Int) {
        val item = items[position]
        h.title.text = item.name
        h.letter.text = item.name.trim().take(1).uppercase()
        h.heart.visibility = if (item.key in favorites) View.VISIBLE else View.INVISIBLE
        h.image.dispose()
        h.image.setImageDrawable(null)
        h.letter.visibility = View.VISIBLE
        if (item.logo.isNotBlank()) h.image.load(item.logo) {
            crossfade(true)
            listener(onSuccess = { _, _ -> h.letter.visibility = View.INVISIBLE })
        }
        var fraction = 0f
        if (item.type == Item.LIVE) {
            val now = Epg.now(item.tvgId)
            h.sub.text = now?.title ?: item.group
            if (now != null && now.stop > now.start) fraction = (System.currentTimeMillis() - now.start).toFloat() / (now.stop - now.start)
        } else {
            h.sub.text = item.group
            val p = store.progressOf(item.key)
            if (p != null && p.resumable) fraction = p.position.toFloat() / p.duration
        }
        h.bar.visibility = if (fraction > 0f) View.VISIBLE else View.INVISIBLE
        h.bar.progress = (fraction * 1000).toInt()
        h.itemView.setOnClickListener {
            val pos = h.bindingAdapterPosition
            if (pos >= 0) onClick(items, pos)
        }
        h.itemView.setOnLongClickListener {
            onLong(item)
            true
        }
    }
}
