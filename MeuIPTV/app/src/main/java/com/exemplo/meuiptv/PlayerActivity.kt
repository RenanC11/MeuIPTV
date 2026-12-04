package com.exemplo.meuiptv

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_INDEX = "index"
    }

    private lateinit var playerView: PlayerView
    private lateinit var info: TextView
    private lateinit var loading: ProgressBar
    private var player: ExoPlayer? = null

    private val queue get() = PlaylistRepo.playQueue
    private var index = 0
    private var triedHlsFallback = false

    private val handler = Handler(Looper.getMainLooper())
    private val hideInfo = Runnable { info.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_player)
        playerView = findViewById(R.id.playerView)
        info = findViewById(R.id.info)
        loading = findViewById(R.id.loading)

        if (queue.isEmpty()) { finish(); return }
        index = intent.getIntExtra(EXTRA_INDEX, 0).coerceIn(0, queue.size - 1)
    }

    override fun onStart() {
        super.onStart()
        if (queue.isEmpty()) return
        player = ExoPlayer.Builder(this).build().also { p ->
            playerView.player = p
            playerView.useController = false
            p.addListener(listener)
        }
        playCurrent()
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
    }

    private fun playCurrent(forceHls: Boolean = false) {
        val p = player ?: return
        val ch = queue[index]
        if (!forceHls) triedHlsFallback = false

        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(ch.userAgent ?: PlaylistRepo.DEFAULT_UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        ch.referer?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }

        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(ch.url))
        if (forceHls || ch.url.contains(".m3u8", ignoreCase = true)) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        val source = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(http)
            .createMediaSource(itemBuilder.build())

        p.setMediaSource(source)
        p.prepare()
        p.playWhenReady = true
        showInfo("${index + 1}/${queue.size}  ${ch.name}")
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            loading.visibility = if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
        }

        override fun onPlayerError(error: PlaybackException) {
            val p = player ?: return
            when {
                error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                    p.seekToDefaultPosition(); p.prepare()
                }
                // URLs sem extensão costumam ser HLS: tenta de novo como HLS uma vez.
                !triedHlsFallback && !queue[index].url.contains(".m3u8", true) -> {
                    triedHlsFallback = true
                    playCurrent(forceHls = true)
                }
                else -> showInfo("Erro: ${error.errorCodeName}\n${queue[index].name}", sticky = true)
            }
        }
    }

    private fun showInfo(text: String, sticky: Boolean = false) {
        info.text = text
        info.visibility = View.VISIBLE
        handler.removeCallbacks(hideInfo)
        if (!sticky) handler.postDelayed(hideInfo, 4000)
    }

    private fun changeChannel(delta: Int) {
        if (queue.isEmpty()) return
        index = (index + delta + queue.size) % queue.size
        playCurrent()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> { changeChannel(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> { changeChannel(+1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                showInfo("${index + 1}/${queue.size}  ${queue[index].name}\n▲▼ trocar canal   ◀ voltar")
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                player?.let { it.playWhenReady = !it.playWhenReady }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> { finish(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }
}
