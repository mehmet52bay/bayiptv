package com.bayiptv.app

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.util.Date

class MainActivity : AppCompatActivity() {
    lateinit var store: Store
    private lateinit var nav: LinearLayout
    private lateinit var content: FrameLayout
    private var section = HOME
    var refresh: (() -> Unit)? = null

    val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Importer.run(this, Profile(Store.newId(), getString(R.string.kind_file), Profile.FILE), uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store.get(this)
        section = savedInstanceState?.getString("section") ?: HOME
        val wide = wide()
        val root = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setBackgroundColor(Palette.BG)
            fitsSystemWindows = true
        }
        nav = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = if (wide) Gravity.NO_GRAVITY else Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }
        if (wide) root.addView(ScrollView(this).apply { addView(nav) }, lp(dp(208), MATCH))
        else root.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(nav)
        }, lp(MATCH, WRAP))
        content = FrameLayout(this)
        root.addView(content, if (wide) lp(0, MATCH, 1f) else lp(MATCH, 0, 1f))
        setContentView(root)
        Epg.onUpdate = { refresh?.invoke() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (section != HOME) show(HOME) else finish()
            }
        })
        reload()
    }

    fun reload() {
        val p = store.active()
        if (p == null || Session.profileId == p.id) {
            show(section)
            return
        }
        Bg.run({ store.loadLibrary(p.id) }) { result ->
            if (!isDestroyed) onLibraryLoaded(p, result.getOrDefault(emptyList()), false)
        }
    }

    fun switchProfile(p: Profile) {
        store.setActive(p.id)
        Session.clear()
        section = HOME
        reload()
    }

    fun onLibraryLoaded(p: Profile, items: List<Item>, fresh: Boolean) {
        Session.set(p.id, items, store)
        Epg.load(this, p, items, fresh)
        show(if (fresh) HOME else section)
        if (fresh) toast(getString(R.string.loaded_count, items.size))
    }

    fun show(target: String) {
        if (target == MULTI) {
            if (Session.visible.none { it.type == Item.LIVE }) toast(getString(R.string.empty_section))
            else startActivity(Intent(this, MultiViewActivity::class.java))
            return
        }
        section = if (store.active() == null && target != SETTINGS) HOME else target
        refresh = null
        drawNav()
        content.removeAllViews()
        content.addView(
            when (section) {
                HOME -> HomeScreen(this).build()
                SETTINGS -> SettingsScreen(this).build()
                GUIDE -> GuideScreen(this).build()
                else -> LibraryScreen(this, section).build()
            }
        )
    }

    private fun drawNav() {
        nav.removeAllViews()
        val vertical = nav.orientation == LinearLayout.VERTICAL
        nav.addView(label("BAYIPTV", 20f, Palette.ACCENT, true).apply { setPadding(dp(6), dp(6), dp(14), if (vertical) dp(18) else dp(6)) })
        val entries = listOf(
            HOME to R.string.nav_home, Item.LIVE to R.string.nav_live, Item.MOVIE to R.string.nav_movies, Item.SERIES to R.string.nav_series,
            GUIDE to R.string.nav_guide, FAV to R.string.nav_favorites, MULTI to R.string.nav_multi, SETTINGS to R.string.nav_settings
        )
        entries.forEach { (id, res) ->
            val view = pill(getString(res), filled = id == section) { show(id) }
            if (vertical) view.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            nav.addView(view, lp(if (vertical) MATCH else WRAP, WRAP).apply {
                if (vertical) bottomMargin = dp(8) else marginEnd = dp(8)
            })
        }
    }

    fun open(list: List<Item>, index: Int) {
        val item = list[index]
        if (item.seriesId.isEmpty()) {
            play(list, index)
            return
        }
        val p = store.active() ?: return
        val wait = progress(getString(R.string.loading_episodes))
        Bg.run({ XtreamApi(p.host, p.user, p.pass).episodes(item) }) { result ->
            wait.dismiss()
            val episodes = result.getOrDefault(emptyList())
            if (isDestroyed) Unit
            else if (episodes.isEmpty()) toast(getString(R.string.empty_section))
            else pickList(item.name, episodes.map { it.name }) { i -> play(episodes, i) }
        }
    }

    private fun play(list: List<Item>, index: Int) {
        Session.playlist = list
        startActivity(
            Intent(this, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_INDEX, index)
                .putExtra(PlayerActivity.EXTRA_URL, list[index].url).putExtra(PlayerActivity.EXTRA_TITLE, list[index].name)
                .putExtra(PlayerActivity.EXTRA_TYPE, list[index].type)
        )
    }

    fun itemMenu(item: Item) {
        val isFav = item.key in store.favorites()
        val options = mutableListOf(getString(if (isFav) R.string.fav_remove else R.string.fav_add))
        if (item.type == Item.LIVE) options += getString(R.string.guide)
        pickList(item.name, options) { which ->
            if (which == 0) {
                store.toggleFavorite(item.key)
                if (section == HOME || section == FAV) show(section) else refresh?.invoke()
            } else guide(item)
        }
    }

    private fun guide(item: Item) {
        val list = Epg.upcoming(item.tvgId)
        if (list.isEmpty()) {
            alert(item.name, getString(R.string.guide_empty))
            return
        }
        val fmt = DateFormat.getTimeFormat(this)
        alert(item.name, list.joinToString("\n") { "${fmt.format(Date(it.start))}  ${it.title}" })
    }

    override fun onResume() {
        super.onResume()
        if (section == HOME && content.childCount > 0) show(HOME) else refresh?.invoke()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("section", section)
    }

    companion object {
        const val HOME = "home"
        const val FAV = "fav"
        const val GUIDE = "guide"
        const val MULTI = "multi"
        const val SETTINGS = "settings"
    }
}
