package com.bayiptv.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val streamUrl = intent.getStringExtra(EXTRA_URL)
        if (streamUrl.isNullOrBlank()) {
            finish()
            return
        }

        title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "BAYIPTV Oynatıcı" }
        val view = PlayerView(this).apply {
            setBackgroundColor(0xFF080B14.toInt())
            keepScreenOn = true
        }
        setContentView(view)

        val exoPlayer = ExoPlayer.Builder(this).build()
        player = exoPlayer
        view.player = exoPlayer
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                view.announceForAccessibility(
                    "Yayın oynatılamadı. Liste adresini ve yayın erişimini kontrol edin."
                )
            }
        })
        exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    override fun onStop() {
        player?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "stream_url"
        const val EXTRA_TITLE = "stream_title"
    }
}
