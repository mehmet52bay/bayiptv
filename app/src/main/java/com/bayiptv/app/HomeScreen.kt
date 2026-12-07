package com.bayiptv.app

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.DateFormat
import java.util.Date

class HomeScreen(private val act: MainActivity) {
    fun build(): View {
        val body = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(12), act.dp(18), act.dp(32))
        }
        val profile = act.store.active()
        if (profile == null) onboarding(body) else dashboard(body, profile)
        return ScrollView(act).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
    }

    private fun onboarding(body: LinearLayout) {
        body.addView(act.label(act.getString(R.string.welcome_kicker), 11f, Palette.ACCENT, true).apply { letterSpacing = 0.2f })
        body.addView(act.label(act.getString(R.string.welcome_title), 30f, Palette.TEXT, true).apply { setPadding(0, act.dp(10), 0, act.dp(8)) })
        body.addView(act.label(act.getString(R.string.welcome_body), 14f, Palette.MUTED).apply { setPadding(0, 0, 0, act.dp(22)) })
        val options = listOf<Pair<Int, () -> Unit>>(
            R.string.src_xtream to { Sources.xtream(act) },
            R.string.src_m3u to { Sources.m3u(act) },
            R.string.src_code to { Sources.code(act) },
            R.string.src_file to { act.filePicker.launch(arrayOf("*/*")) }
        )
        options.forEachIndexed { i, (res, action) ->
            body.addView(act.pill(act.getString(res), filled = i == 0, onClick = action).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                if (i == 0) post { requestFocus() }
            }, lp(if (act.wide()) act.dp(420) else MATCH, WRAP).apply { bottomMargin = act.dp(10) })
        }
        body.addView(act.label(act.getString(R.string.disclaimer), 12f, Palette.MUTED).apply { setPadding(0, act.dp(16), 0, 0) })
    }

    private fun dashboard(body: LinearLayout, profile: Profile) {
        val all = Session.visible
        val counts = all.groupingBy { it.type }.eachCount()
        val hero = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(22), act.dp(22), act.dp(22), act.dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF3A2606.toInt(), 0xFF1A1710.toInt(), Palette.PANEL)).apply {
                cornerRadius = act.dp(22).toFloat()
            }
        }
        hero.addView(act.label(profile.name.uppercase(), 11f, Palette.ACCENT, true).apply { letterSpacing = 0.2f })
        hero.addView(act.label(act.getString(R.string.hero_title), 26f, Palette.TEXT, true).apply { setPadding(0, act.dp(8), 0, act.dp(6)) })
        val expiry = if (profile.expires > 0) "  ·  " + act.getString(R.string.expires, DateFormat.getDateInstance().format(Date(profile.expires * 1000))) else ""
        hero.addView(act.label(act.getString(R.string.hero_counts, counts[Item.LIVE] ?: 0, counts[Item.MOVIE] ?: 0, counts[Item.SERIES] ?: 0) + expiry, 13f, Palette.MUTED))
        body.addView(hero, lp(MATCH, WRAP).apply { bottomMargin = act.dp(14) })

        val tiles = listOf(Item.LIVE to R.string.nav_live, Item.MOVIE to R.string.nav_movies, Item.SERIES to R.string.nav_series, MainActivity.MULTI to R.string.nav_multi)
        val perRow = if (act.wide()) 4 else 2
        tiles.chunked(perRow).forEach { chunk ->
            val row = LinearLayout(act)
            chunk.forEachIndexed { i, (target, res) ->
                val tile = act.label(act.getString(res), 15f, Palette.TEXT, true).apply {
                    gravity = Gravity.START or Gravity.BOTTOM
                    setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(14))
                    pressable(Palette.PANEL, 16)
                    setOnClickListener { act.show(target) }
                }
                row.addView(tile, lp(0, act.dp(84), 1f).apply { if (i > 0) marginStart = act.dp(10) })
            }
            body.addView(row, lp(MATCH, WRAP).apply { bottomMargin = act.dp(10) })
        }

        val hidden = if (Session.unlocked || !act.store.hasPin()) emptySet() else act.store.lockedGroups()
        val recent = act.store.history().map { it.item }.filter { it.group !in hidden }
        shelf(body, R.string.continue_watching, recent.take(20))
        val favs = act.store.favorites()
        shelf(body, R.string.nav_favorites, all.filter { it.key in favs }.take(30))
        if (recent.isEmpty() && favs.isEmpty()) body.addView(act.label(act.getString(R.string.home_hint), 13f, Palette.MUTED).apply { setPadding(0, act.dp(14), 0, 0) })
    }

    private fun shelf(body: LinearLayout, title: Int, items: List<Item>) {
        if (items.isEmpty()) return
        body.addView(act.label(act.getString(title), 17f, Palette.TEXT, true).apply { setPadding(act.dp(4), act.dp(16), 0, act.dp(6)) })
        val adapter = ItemAdapter(act.store, poster = true, fixedWidth = true, onClick = act::open, onLong = act::itemMenu)
        adapter.items = items
        body.addView(RecyclerView(act).apply {
            layoutManager = LinearLayoutManager(act, LinearLayoutManager.HORIZONTAL, false)
            this.adapter = adapter
        }, lp(MATCH, WRAP))
    }
}
