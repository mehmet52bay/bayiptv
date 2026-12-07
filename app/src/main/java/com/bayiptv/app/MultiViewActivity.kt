package com.bayiptv.app

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class MultiViewActivity : AppCompatActivity() {
    private class Cell(val frame: FrameLayout, val view: PlayerView, val label: TextView) {
        var player: ExoPlayer? = null
        var item: Item? = null
    }

    private val cells = ArrayList<Cell>()
    private val channels: List<Item> by lazy { Session.visible.filter { it.type == Item.LIVE } }
    private lateinit var grid: LinearLayout
    private var count = 2
    private var active = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.BG)
            fitsSystemWindows = true
            keepScreenOn = true
        }
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        bar.addView(label(getString(R.string.multi_hint), 12f, Palette.MUTED), lp(0, WRAP, 1f))
        lateinit var toggle: TextView
        toggle = pill(getString(R.string.multi_four)) {
            count = if (count == 2) 4 else 2
            toggle.text = getString(if (count == 2) R.string.multi_four else R.string.multi_two)
            build()
        }
        bar.addView(toggle)
        root.addView(bar, lp(MATCH, WRAP))
        grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(grid, lp(MATCH, 0, 1f))
        setContentView(root)
        build()
    }

    private fun build() {
        val kept = cells.mapNotNull { it.item }
        cells.forEach { it.player?.release() }
        cells.clear()
        grid.removeAllViews()
        active = 0
        repeat(count / 2) {
            val row = LinearLayout(this)
            repeat(2) { row.addView(cell(cells.size).frame, lp(0, MATCH, 1f)) }
            grid.addView(row, lp(MATCH, 0, 1f))
        }
        kept.take(count).forEachIndexed { i, item -> assign(i, item) }
        mark()
        cells[0].frame.requestFocus()
    }

    private fun cell(i: Int): Cell {
        val view = PlayerView(this).apply {
            useController = false
            isFocusable = false
            isClickable = false
        }
        val text = label(getString(R.string.multi_pick), 14f, Palette.MUTED, true).apply { gravity = Gravity.CENTER }
        val frame = FrameLayout(this).apply {
            isFocusable = true
            isClickable = true
            setPadding(dp(3), dp(3), dp(3), dp(3))
            addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(text, FrameLayout.LayoutParams(MATCH, MATCH))
            setOnClickListener {
                if (cells[i].item == null || active == i) pick(i) else {
                    active = i
                    mark()
                }
            }
            setOnFocusChangeListener { _, _ -> mark() }
        }
        return Cell(frame, view, text).also { cells += it }
    }

    private fun pick(i: Int) {
        pickList(getString(R.string.multi_pick), channels.map { it.name }, searchable = true) { which ->
            assign(i, channels[which])
            active = i
            mark()
        }
    }

    private fun assign(i: Int, item: Item) {
        val c = cells[i]
        val exo = c.player ?: Players.build(this).also {
            c.player = it
            c.view.player = it
        }
        c.item = item
        c.label.text = ""
        exo.setMediaItem(MediaItem.fromUri(item.url))
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun mark() {
        cells.forEachIndexed { i, c ->
            val color = if (i == active) Palette.ACCENT else if (c.frame.isFocused) Palette.TEXT else Palette.BG
            c.frame.background = shape(0xFF000000.toInt(), dp(6).toFloat(), color, dp(3))
            c.player?.volume = if (i == active) 1f else 0f
        }
    }

    override fun onStart() {
        super.onStart()
        cells.forEach { it.player?.play() }
    }

    override fun onStop() {
        cells.forEach { it.player?.pause() }
        super.onStop()
    }

    override fun onDestroy() {
        cells.forEach { it.player?.release() }
        super.onDestroy()
    }
}
