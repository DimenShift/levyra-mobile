package com.dimension.levyra.mobile

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LevyraApp : Application()

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() {
        super.onCreate()
        val player = PlayerController.ensure(this)
        session = MediaSession.Builder(this, player).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session
    override fun onTaskRemoved(rootIntent: Intent?) {
        // Pausado NAO e fim: fila/posicao ficam (bug: sair e voltar zerava).
        PlayerController.saveState()
        val player = session?.player
        if (player == null || player.mediaItemCount == 0 &&
            PlayerController.queue.isEmpty()) stopSelf()
    }
    override fun onDestroy() {
        PlayerController.saveState()
        session?.run { player.release(); release() }
        session = null
        PlayerController.reset()
        super.onDestroy()
    }
}

object PlayerController {
    private var player: ExoPlayer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    lateinit var store: Store
        private set

    var queue by mutableStateOf<List<Song>>(emptyList())
        private set
    var index by mutableStateOf(-1)
        private set
    var playing by mutableStateOf(false)
        private set
    var buffering by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeat by mutableStateOf(0) // 0 off, 1 tudo, 2 uma
        private set
    var error by mutableStateOf<String?>(null)
    var radioMode by mutableStateOf(false)
        private set
    private var retries = 0
    private var playSeq = 0
    var savedPosition by mutableStateOf(0L)
        private set
    var savedDuration by mutableStateOf(0L)
        private set
    private var saverStarted = false

    val current: Song? get() = queue.getOrNull(index)

    fun ensure(app: android.content.Context): ExoPlayer {
        store = Store(app.applicationContext)
        player?.let { p ->
            if (p.mediaItemCount == 0 && queue.isNotEmpty()) restorePaused()
            return p
        }
        val p = ExoPlayer.Builder(app.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying; saveState()
            }
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) onEnded()
            }
            override fun onPlayerError(e: androidx.media3.common.PlaybackException) {
                // A ponte falha ~50% das vezes (502): tenta de novo a MESMA
                // musica (direto <-> ponte) antes de desistir e pular.
                if (retries < 5 && current != null) {
                    retries++
                    error = "Tentando de novo… (" + retries + ")"
                    scope.launch {
                        kotlinx.coroutines.delay(500)
                        startCurrent(forceResolve = true)
                    }
                } else {
                    error = "Nao consegui tocar essa. Tentando a proxima…"
                    scope.launch {
                        kotlinx.coroutines.delay(600)
                        if (index + 1 < queue.size) next() else playing = false
                    }
                }
            }
        })
        player = p
        restoreFromDisk()
        if (!saverStarted) {
            saverStarted = true
            scope.launch {
                while (true) {
                    kotlinx.coroutines.delay(2000)
                    val pl = player
                    if (pl != null && pl.mediaItemCount > 0) saveState()
                }
            }
        }
        return p
    }
    fun reset() { player = null; playing = false; buffering = false }

    fun saveState() {
        if (!::store.isInitialized || queue.isEmpty()) return
        val p = player
        if (p != null && p.mediaItemCount > 0) {
            savedPosition = p.currentPosition.coerceAtLeast(0)
            if (p.duration > 0) savedDuration = p.duration
        }
        try {
            store.savePlayback(queue, index, savedPosition, savedDuration,
                shuffle, repeat, radioMode)
        } catch (e: Exception) { /* salvar e enfeite, nunca quebra */ }
    }

    private fun restoreFromDisk() {
        if (queue.isNotEmpty()) { restorePaused(); return }
        val o = try { store.loadPlayback() } catch (e: Exception) { null } ?: return
        val restored = songsOf(o.optJSONArray("queue"))
        if (restored.isEmpty()) return
        queue = restored
        index = o.optInt("index", 0).coerceIn(0, restored.size - 1)
        savedPosition = o.optLong("position", 0).coerceAtLeast(0)
        savedDuration = o.optLong("duration", 0).coerceAtLeast(0)
        shuffle = o.optBoolean("shuffle"); repeat = o.optInt("repeat", 0)
        radioMode = o.optBoolean("radio")
        restorePaused()
    }

    // Prepara a musica atual PAUSADA na posicao salva (sem tocar sozinha).
    private fun restorePaused() {
        val s = current ?: return
        val p = player ?: return
        if (p.mediaItemCount > 0) return
        val seq = ++playSeq
        val resumeMs = savedPosition
        if (store.isDownloaded(s.id)) {
            p.setMediaItem(mediaItem(s), resumeMs); p.prepare()
            p.playWhenReady = false; return
        }
        buffering = true
        scope.launch {
            var url: String? = null
            try { url = Api.resolveDirect(store, s.id) } catch (e: Exception) {}
            if (url == null) url = Api.streamUrl(s.id)
            if (seq != playSeq || current?.id != s.id) return@launch
            buffering = false
            if (p.mediaItemCount == 0) {
                p.setMediaItem(mediaItem(s, url), resumeMs)
                p.prepare(); p.playWhenReady = false
            }
        }
    }

    private fun mediaItem(s: Song, url: String? = null): MediaItem {
        val local = store.downloadFile(s.id)
        val uri = if (store.isDownloaded(s.id)) android.net.Uri.fromFile(local)
            else android.net.Uri.parse(url ?: Api.streamUrl(s.id))
        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(s.id)
            .setMediaMetadata(MediaMetadata.Builder()
                .setTitle(s.title).setArtist(s.artist)
                .setArtworkUri(if (s.thumb.isNotEmpty()) android.net.Uri.parse(s.thumb) else null)
                .build())
            .build()
    }

    fun playList(app: android.content.Context, list: List<Song>, start: Int, radio: Boolean = false) {
        if (list.isEmpty()) return
        ensure(app)
        // servico em primeiro plano (notificacao + tocar com tela apagada)
        try {
            app.startService(Intent(app, PlaybackService::class.java))
        } catch (e: Exception) { /* segue sem servico */ }
        queue = list; index = start.coerceIn(0, list.size - 1); radioMode = radio
        retries = 0; savedPosition = 0; savedDuration = 0
        startCurrent()
    }

    private fun startCurrent(forceResolve: Boolean = false, resumeMs: Long = 0) {
        val s = current ?: return
        val p = player ?: return
        error = null
        val seq = ++playSeq
        store.addHistory(s)
        if (radioMode && index >= queue.size - 2) extendRadio(s)
        if (store.isDownloaded(s.id)) {
            p.setMediaItem(mediaItem(s), resumeMs); p.prepare(); p.play()
            saveState(); return
        }
        // Resolve direto do aparelho (IP residencial) antes de tocar;
        // se nao der, sonda a ponte ate ela acertar (502 ~50% das vezes).
        buffering = true
        scope.launch {
            var url: String? = null
            try { url = Api.resolveDirect(store, s.id) } catch (e: Exception) {}
            if (url == null) {
                try { Api.bridgeReady(s.id) } catch (e: Exception) {}
                url = Api.streamUrl(s.id)
            }
            if (seq != playSeq || current?.id != s.id) return@launch
            p.setMediaItem(mediaItem(s, url), resumeMs)
            p.prepare()
            p.play()
            saveState()
        }
    }

    private fun extendRadio(seed: Song) {
        scope.launch {
            try {
                val more = Api.radio(seed).filter { m -> queue.none { it.id == m.id } }
                if (more.isNotEmpty()) queue = queue + more
            } catch (e: Exception) { /* radio e enfeite */ }
        }
    }

    private fun onEnded() {
        retries = 0
        when {
            repeat == 2 -> startCurrent()
            index + 1 < queue.size -> { index++; startCurrent() }
            repeat == 1 && queue.isNotEmpty() -> { index = 0; startCurrent() }
            radioMode -> current?.let { extendRadio(it) }
            else -> playing = false
        }
    }

    fun toggle() {
        val p = player
        if (p == null || p.mediaItemCount == 0) {
            // Player morreu (saiu do app pausado): retoma de onde parou.
            if (current != null) {
                retries = 0
                if (p == null) return
                startCurrent(resumeMs = savedPosition)
            }
            return
        }
        if (p.isPlaying) { p.pause(); saveState() } else p.play()
    }
    fun next() {
        retries = 0; savedPosition = 0; savedDuration = 0
        if (queue.isEmpty()) return
        index = if (shuffle && queue.size > 1) {
            var n = index; while (n == index) n = queue.indices.random(); n
        } else if (index + 1 < queue.size) index + 1 else 0
        startCurrent()
    }
    fun prev() {
        retries = 0
        val p = player ?: return
        if (p.currentPosition > 4000) { p.seekTo(0); return }
        if (index > 0) { index--; savedPosition = 0; savedDuration = 0; startCurrent() }
        else { p.seekTo(0); savedPosition = 0; saveState() }
    }
    fun jumpTo(i: Int) {
        retries = 0; savedPosition = 0; savedDuration = 0
        if (i in queue.indices) { index = i; startCurrent() }
    }
    fun addToQueue(s: Song) {
        if (queue.isEmpty()) { queue = listOf(s); index = 0; startCurrent(); return }
        queue = queue + s
    }
    fun playNext(s: Song) {
        if (queue.isEmpty()) { queue = listOf(s); index = 0; startCurrent(); return }
        val q = queue.toMutableList(); q.add(index + 1, s); queue = q
    }
    fun toggleShuffle() { shuffle = !shuffle }
    fun cycleRepeat() { repeat = (repeat + 1) % 3 }
    fun position(): Long =
        player?.takeIf { it.mediaItemCount > 0 }?.currentPosition ?: savedPosition
    fun duration(): Long =
        player?.duration?.takeIf { it > 0 } ?: savedDuration
    fun seekTo(ms: Long) {
        savedPosition = ms.coerceAtLeast(0)
        player?.seekTo(ms); saveState()
    }
}
