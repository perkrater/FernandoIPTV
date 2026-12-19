package com.fernando.iptv

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var overlay: TextView
    private lateinit var errorText: TextView
    private var index = 0

    private val handler = Handler(Looper.getMainLooper())
    private val hideOverlay = Runnable { overlay.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        if (ChannelStore.channels.isEmpty()) {
            finish()
            return
        }

        playerView = findViewById(R.id.playerView)
        overlay = findViewById(R.id.channelOverlay)
        errorText = findViewById(R.id.errorText)

        index = savedInstanceState?.getInt(EXTRA_INDEX)
            ?: intent.getIntExtra(EXTRA_INDEX, 0)

        playerView.keepScreenOn = true
        playerView.setShowFastForwardButton(false)
        playerView.setShowRewindButton(false)
        playerView.setShowNextButton(false)
        playerView.setShowPreviousButton(false)

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
    }

    override fun onStart() {
        super.onStart()
        if (ChannelStore.channels.isNotEmpty()) initPlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_INDEX, index)
    }

    private fun initPlayer() {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(DefaultDataSource.Factory(this, httpFactory))

        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                errorText.text = getString(R.string.play_error, error.errorCodeName)
                errorText.visibility = View.VISIBLE
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) errorText.visibility = View.GONE
            }
        })

        playerView.player = exo
        player = exo
        play(index)
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }

    private fun play(target: Int) {
        val list = ChannelStore.channels
        if (list.isEmpty()) return
        index = ((target % list.size) + list.size) % list.size
        val channel = list[index]

        val builder = MediaItem.Builder().setUri(channel.url)
        if (channel.url.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        player?.apply {
            setMediaItem(builder.build())
            prepare()
            playWhenReady = true
        }

        errorText.visibility = View.GONE
        overlay.text = getString(R.string.channel_overlay, index + 1, list.size, channel.name)
        overlay.visibility = View.VISIBLE
        handler.removeCallbacks(hideOverlay)
        handler.postDelayed(hideOverlay, 4_000)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val controlsHidden = !playerView.isControllerFullyVisible
            when (event.keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP -> {
                    play(index + 1); return true
                }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    play(index - 1); return true
                }
                KeyEvent.KEYCODE_DPAD_UP -> if (controlsHidden) {
                    play(index + 1); return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> if (controlsHidden) {
                    play(index - 1); return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        handler.removeCallbacks(hideOverlay)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_INDEX = "index"
    }
}
