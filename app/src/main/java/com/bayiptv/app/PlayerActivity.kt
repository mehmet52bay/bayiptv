package com.bayiptv.app

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.util.Date

@OptIn(UnstableApi::class)
object Players {
    fun build(context: Context): ExoPlayer {
        val http = DefaultHttpDataSource.Factory().setUserAgent(Net.UA).setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000).setReadTimeoutMs(20000)
        return ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))).build()
    }
}

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {
    private lateinit var store: Store
    private lateinit var view: PlayerView
    private lateinit var top: LinearLayout
    private lateinit var title: TextView
    private lateinit var epg: TextView
    private lateinit var fav: TextView
    private lateinit var aspect: TextView
    private lateinit var error: LinearLayout
    private var player: ExoPlayer? = null
    private var list: List<Item> = emptyList()
    private var index = 0
    private var triedAlt = false
    private var mode = 0
    private val hideBanner = Runnable { if (!view.isControllerFullyVisible) top.visibility = View.GONE }
    private val current: Item get() = list[index]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store.get(this)
        list = Session.playlist
        index = savedInstanceState?.getInt(EXTRA_INDEX) ?: intent.getIntExtra(EXTRA_INDEX, 0)
        if (index !in list.indices) {
            val url = intent.getStringExtra(EXTRA_URL)
            if (url.isNullOrBlank()) {
                finish()
                return
            }
            list = listOf(Item(intent.getStringExtra(EXTRA_TITLE).orEmpty(), url, type = intent.getStringExtra(EXTRA_TYPE) ?: Item.LIVE))
            index = 0
        }
        buildUi()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val exo = Players.build(this)
        player = exo
        view.player = exo
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = onError()
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && current.type != Item.LIVE) onEnded()
            }
        })
        start(index)
    }

    private fun buildUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        title = label("", 17f, Palette.TEXT, true).apply { maxLines = 1 }
        epg = label("", 12f, Palette.MUTED).apply { maxLines = 2 }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(epg)
        }
        top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(30))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xCC000000.toInt(), 0x00000000))
            addView(info, lp(0, WRAP, 1f))
        }
        view = PlayerView(this).apply {
            keepScreenOn = true
            setShowSubtitleButton(true)
            setShowNextButton(false)
            setShowPreviousButton(false)
            setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v -> this@PlayerActivity.top.visibility = v })
        }
        root.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        fun button(text: CharSequence, action: () -> Unit) = pill(text, onClick = action).also { top.addView(it, lp(WRAP, WRAP).apply { marginStart = dp(8) }) }
        if (list.size > 1 && current.type == Item.LIVE) {
            button(getString(R.string.prev_channel)) { zap(-1) }
            button(getString(R.string.next_channel)) { zap(1) }
        }
        fav = button("") {
            store.toggleFavorite(current.key)
            updateFav()
        }
        val modes = listOf(
            R.string.aspect_fit to AspectRatioFrameLayout.RESIZE_MODE_FIT,
            R.string.aspect_fill to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            R.string.aspect_stretch to AspectRatioFrameLayout.RESIZE_MODE_FILL
        )
        aspect = button(getString(modes[0].first)) {
            mode = (mode + 1) % modes.size
            view.resizeMode = modes[mode].second
            aspect.text = getString(modes[mode].first)
        }
        root.addView(top, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))
        error = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setBackgroundColor(0xCC0B0D10.toInt())
            addView(label(getString(R.string.play_error), 15f).apply {
                gravity = Gravity.CENTER
                setPadding(dp(30), 0, dp(30), dp(16))
            })
            addView(pill(getString(R.string.retry), filled = true) { start(index) }, lp(WRAP, WRAP))
        }
        root.addView(error, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
        view.requestFocus()
    }

    private fun start(i: Int) {
        saveProgress()
        index = i
        triedAlt = false
        val item = current
        val exo = player ?: return
        title.text = item.name
        val now = Epg.now(item.tvgId)
        val next = Epg.upcoming(item.tvgId, 2).getOrNull(1)
        val fmt = DateFormat.getTimeFormat(this)
        epg.text = if (now != null) getString(R.string.now_playing, now.title) + (next?.let { "\n" + fmt.format(Date(it.start)) + "  " + it.title } ?: "") else item.group
        updateFav()
        error.visibility = View.GONE
        exo.setMediaItem(MediaItem.fromUri(item.url))
        if (item.type == Item.LIVE) store.record(item, 0, 0)
        else store.progressOf(item.key)?.takeIf { it.resumable }?.let {
            exo.seekTo(it.position)
            toast(getString(R.string.resumed))
        }
        exo.prepare()
        exo.playWhenReady = true
        top.visibility = View.VISIBLE
        top.removeCallbacks(hideBanner)
        top.postDelayed(hideBanner, 4000)
    }

    private fun updateFav() {
        fav.text = getString(if (current.key in store.favorites()) R.string.fav_remove else R.string.fav_add)
    }

    private fun zap(step: Int) = start((index + step + list.size) % list.size)

    private fun onError() {
        val url = current.url
        val exo = player ?: return
        if (!triedAlt && current.type == Item.LIVE && url.endsWith(".ts")) {
            triedAlt = true
            exo.setMediaItem(MediaItem.fromUri(url.removeSuffix(".ts") + ".m3u8"))
            exo.prepare()
        } else {
            error.visibility = View.VISIBLE
            error.getChildAt(1).requestFocus()
        }
    }

    private fun onEnded() {
        store.record(current, 0, 0)
        if (current.type == Item.SERIES && index + 1 < list.size) {
            player?.seekTo(0)
            start(index + 1)
        } else finish()
    }

    private fun saveProgress() {
        val exo = player ?: return
        if (index !in list.indices || current.type == Item.LIVE || exo.playbackState == Player.STATE_ENDED) return
        val duration = exo.duration
        if (duration > 0 && exo.currentPosition > 0) store.record(current, exo.currentPosition, duration)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && list.size > 1 && current.type == Item.LIVE && error.visibility != View.VISIBLE) {
            val hidden = !view.isControllerFullyVisible
            val step = when (event.keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP -> 1
                KeyEvent.KEYCODE_CHANNEL_DOWN -> -1
                KeyEvent.KEYCODE_DPAD_UP -> if (hidden) 1 else 0
                KeyEvent.KEYCODE_DPAD_DOWN -> if (hidden) -1 else 0
                else -> 0
            }
            if (step != 0) {
                zap(step)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_INDEX, index)
    }

    override fun onStop() {
        saveProgress()
        player?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_INDEX = "index"
        const val EXTRA_URL = "stream_url"
        const val EXTRA_TITLE = "stream_title"
        const val EXTRA_TYPE = "stream_type"
    }
}
