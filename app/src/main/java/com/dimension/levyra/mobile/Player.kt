package com.dimension.levyra.mobile

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import com.google.common.collect.ImmutableList
import java.net.URL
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

// Player com comandos de proxima/anterior sempre disponiveis: a fila e
// gerenciada pelo app (1 item no ExoPlayer), sem isso o sistema (notch/
// Dynamic Island da Xiaomi, tela de bloqueio) acha que nao ha proxima e
// pode nem mostrar o cartao de midia.
@UnstableApi
class LevyraPlayer(player: ExoPlayer) :
    androidx.media3.common.ForwardingPlayer(player) {
    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .build()
    override fun seekToNext() = PlayerController.next()
    override fun seekToNextMediaItem() = PlayerController.next()
    override fun seekToPrevious() = PlayerController.prev()
    override fun seekToPreviousMediaItem() = PlayerController.prev()
}

// Notificacao de midia completa (MediaStyle + token da sessao + capa +
// acoes), que e o que o HyperOS/MIUI usa pro Music Notch/Dynamic Island.
@UnstableApi
class LevyraNotificationProvider(private val service: PlaybackService) :
    MediaNotification.Provider {
    private val artwork = mutableMapOf<String, Bitmap>()
    private val fetching = mutableSetOf<String>()

    override fun createNotification(
        session: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback
    ): MediaNotification = MediaNotification(NOTIFICATION_ID,
        build(session, onNotificationChangedCallback))

    fun build(session: MediaSession,
              onNotificationChangedCallback: MediaNotification.Provider.Callback? = null
    ): Notification {
        val ctx = service
        ensureChannel(ctx)
        val player = session.player
        val meta = player.mediaMetadata
        val title = meta.title?.toString() ?: "Levyra"
        val artist = meta.artist?.toString() ?: ""
        val playing = player.isPlaying
        val artUri = meta.artworkUri?.toString()
        val art = artUri?.let { artwork[it] }
        if (art == null && artUri != null && fetching.add(artUri)) {
            Thread {
                try {
                    val bmp = URL(artUri).openStream().use {
                        BitmapFactory.decodeStream(it) }
                    if (bmp != null) {
                        artwork[artUri] = bmp
                        if (onNotificationChangedCallback != null)
                            onNotificationChangedCallback.onNotificationChanged(
                                MediaNotification(NOTIFICATION_ID,
                                    build(session, onNotificationChangedCallback)))
                        else service.refreshNotification()
                    }
                } catch (e: Exception) { /* capa e enfeite */ }
                fetching.remove(artUri)
            }.start()
        }
        val openApp = PendingIntent.getActivity(ctx, 0,
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_music)
            .setContentTitle(title)
            .setContentText(artist)
            .setSubText("Levyra")
            .setContentIntent(openApp)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSilent(true)
            .addAction(R.drawable.ic_notif_prev, "Anterior",
                serviceAction(ctx, PlaybackService.ACTION_PREV, 11))
            .addAction(
                if (playing) R.drawable.ic_notif_pause
                else R.drawable.ic_notif_play,
                if (playing) "Pausar" else "Tocar",
                serviceAction(ctx, PlaybackService.ACTION_TOGGLE, 12))
            .addAction(R.drawable.ic_notif_next, "Proxima",
                serviceAction(ctx, PlaybackService.ACTION_NEXT, 13))
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle()
                .setMediaSession(session.sessionCompatToken)
                .setShowActionsInCompactView(0, 1, 2))
        if (art != null) builder.setLargeIcon(art)
        return builder.build()
    }

    private fun serviceAction(ctx: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getService(ctx, code,
            Intent(ctx, PlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    override fun handleCustomCommand(
        session: MediaSession, action: String, extras: android.os.Bundle
    ): Boolean = false

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            // Canal NOVO (v2) com importancia padrao: o canal antigo era
            // LOW e o HyperOS escondia a notificacao da tela de bloqueio/
            // notch; canal ja criado nao muda de importancia, por isso o id novo.
            val ch = NotificationChannel(CHANNEL, "Musica tocando",
                NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "Controles da musica do Levyra"
            ch.setShowBadge(false)
            ch.setSound(null, null)
            ch.enableVibration(false)
            ch.enableLights(false)
            ch.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(ch)
        }
    }

    companion object {
        const val CHANNEL = "levyra_playback_v2"
        const val NOTIFICATION_ID = 1001
    }
}

@UnstableApi
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var provider: LevyraNotificationProvider? = null
    private var exoPlayer: ExoPlayer? = null
    private var foreground = false
    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = refreshNotification()
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) =
            refreshNotification()
        override fun onPlaybackStateChanged(state: Int) = refreshNotification()
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) =
            refreshNotification()
    }

    override fun onCreate() {
        super.onCreate()
        val prov = LevyraNotificationProvider(this)
        provider = prov
        setMediaNotificationProvider(prov)
        val player = PlayerController.ensure(this)
        exoPlayer = player
        val openApp = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val built = MediaSession.Builder(this, LevyraPlayer(player))
            .setSessionActivity(openApp)
            .build()
        session = built
        // Registrar a sessao no servico: sem isso, subindo o servico na mao
        // (sem MediaController conectado), o MediaSessionService nao sabia
        // da sessao e NUNCA postava a notificacao (sem tela de bloqueio,
        // sem notch). Era essa a causa.
        addSession(built)
        player.addListener(playerListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_TOGGLE -> PlayerController.toggle()
            ACTION_NEXT -> PlayerController.next()
            ACTION_PREV -> PlayerController.prev()
        }
        // startForeground IMEDIATO: quem chamou startForegroundService exige
        // a notificacao em poucos segundos, mas resolver a musica pode
        // demorar mais que isso e o sistema matava o servico antes da
        // notificacao existir.
        refreshNotification(forceForeground = intent?.action == null)
        return START_STICKY
    }

    fun refreshNotification(forceForeground: Boolean = false) {
        val s = session ?: return
        val prov = provider ?: return
        val player = s.player
        val shouldForeground = forceForeground || player.isPlaying ||
            player.playWhenReady || player.playbackState == Player.STATE_BUFFERING
        try {
            val notification = prov.build(s)
            if (shouldForeground) {
                if (Build.VERSION.SDK_INT >= 29) startForeground(
                    LevyraNotificationProvider.NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                else startForeground(
                    LevyraNotificationProvider.NOTIFICATION_ID, notification)
                foreground = true
            } else {
                if (foreground) {
                    if (Build.VERSION.SDK_INT >= 24)
                        stopForeground(STOP_FOREGROUND_DETACH)
                    else @Suppress("DEPRECATION") stopForeground(false)
                    foreground = false
                }
                getSystemService(NotificationManager::class.java)
                    .notify(LevyraNotificationProvider.NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) { /* notificacao nunca derruba a musica */ }
    }

    companion object {
        const val ACTION_TOGGLE = "com.dimension.levyra.mobile.TOGGLE"
        const val ACTION_NEXT = "com.dimension.levyra.mobile.NEXT"
        const val ACTION_PREV = "com.dimension.levyra.mobile.PREV"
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
        try { exoPlayer?.removeListener(playerListener) } catch (e: Exception) {}
        PlayerController.saveState()
        session?.release(); PlayerController.releasePlayer()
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
    private var appContext: Context? = null

    fun startService() {
        val ctx = appContext ?: return
        try {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, PlaybackService::class.java))
        } catch (e: Exception) { /* segue sem servico */ }
    }
    fun releasePlayer() {
        try { player?.release() } catch (e: Exception) {}
        player = null
    }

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
    var speed by mutableStateOf(1f)
        private set
    var sleepMinutes by mutableStateOf(0)
        private set
    var eqPreset by mutableStateOf("normal")
        private set
    var skipSilence by mutableStateOf(false)
        private set
    private var equalizer: android.media.audiofx.Equalizer? = null
    private var bassBoost: android.media.audiofx.BassBoost? = null
    private var sleepJob: kotlinx.coroutines.Job? = null
    private var saverStarted = false

    val current: Song? get() = queue.getOrNull(index)

    fun ensure(app: android.content.Context): ExoPlayer {
        appContext = app.applicationContext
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
        eqPreset = store.getString("eqPreset", "normal")
        skipSilence = store.getString("skipSilence") == "1"
        p.skipSilenceEnabled = skipSilence
        applyEq()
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
        WidgetUpdater.updateAll(appContext)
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
                .setTitle(s.title)
                .setDisplayTitle(s.title)
                .setArtist(s.artist)
                .setAlbumArtist(s.artist)
                .setAlbumTitle(s.artist)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setArtworkUri(if (s.thumb.isNotEmpty())
                    android.net.Uri.parse(
                        s.thumb.replace("w120-h120", "w544-h544")) else null)
                .build())
            .build()
    }

    fun playList(app: android.content.Context, list: List<Song>, start: Int, radio: Boolean = false) {
        if (list.isEmpty()) return
        ensure(app)
        // servico em primeiro plano (notificacao + tocar com tela apagada)
        startService()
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
        try { store.addPlayCount(s) } catch (e: Exception) {}
        // pre-resolve a proxima: troca de faixa quase sem espera
        queue.getOrNull(index + 1)?.let { nxt ->
            if (!store.isDownloaded(nxt.id)) scope.launch {
                try { Api.resolveDirect(store, nxt.id) } catch (e: Exception) {}
            }
        }
        if (radioMode && index >= queue.size - 2) extendRadio(s)
        if (store.isDownloaded(s.id)) {
            p.setMediaItem(mediaItem(s), resumeMs); p.prepare(); p.setPlaybackSpeed(speed); p.play()
            saveState(); return
        }
        // Resolve direto do aparelho (IP residencial) antes de tocar;
        // se nao der, sonda a ponte ate ela acertar (502 ~50% das vezes).
        buffering = true
        scope.launch {
            var url: String? = null
            try { url = Api.resolveDirect(store, s.id, force = forceResolve) } catch (e: Exception) {}
            if (url == null) {
                try { Api.bridgeReady(s.id) } catch (e: Exception) {}
                url = Api.streamUrl(s.id)
            }
            if (seq != playSeq || current?.id != s.id) return@launch
            p.setMediaItem(mediaItem(s, url), resumeMs)
            p.prepare(); p.setPlaybackSpeed(speed)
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

    var adPlaying = false
        private set

    // Audio do anuncio Dimension no player principal (sem mexer na fila)
    fun playAdAudio(ad: DimensionAd) {
        val p = player ?: return
        adPlaying = true
        val item = MediaItem.Builder().setUri(android.net.Uri.parse(ad.audioUrl))
            .setMediaId("ad:" + ad.id)
            .setMediaMetadata(MediaMetadata.Builder()
                .setTitle(ad.app + " — anuncio Dimension")
                .setArtist(ad.title).setIsPlayable(true).build())
            .build()
        p.setMediaItem(item); p.prepare(); p.play()
    }

    fun onAdFinished() {
        if (adPlaying) {
            adPlaying = false
            try { player?.pause() } catch (e: Exception) {}
            playing = false
        }
    }

    private fun onEnded() {
        if (adPlaying) { Ads.finish(); return }
        retries = 0
        when {
            repeat == 2 -> startCurrent()
            index + 1 < queue.size -> { index++; startCurrent() }
            repeat == 1 && queue.isNotEmpty() -> { index = 0; startCurrent() }
            radioMode -> current?.let { extendRadio(it) }
            // playlist acabou: anuncio Dimension aleatorio (se ligado)
            Ads.maybePlay(store) -> { /* anuncio tocando */ }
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
                startService()
                startCurrent(resumeMs = savedPosition)
            }
            return
        }
        if (p.isPlaying) { p.pause(); saveState() } else {
            startService(); Skins.playSound(store); fadeInVolume(); p.play() }
    }
    private fun fadeInVolume() {
        val p = player ?: return
        scope.launch {
            try {
                p.volume = 0.25f
                for (i in 1..6) {
                    kotlinx.coroutines.delay(90)
                    p.volume = 0.25f + i * 0.125f
                }
                p.volume = 1f
            } catch (e: Exception) { try { p.volume = 1f } catch (_: Exception) {} }
        }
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
        if (p.currentPosition > 4000) { p.seekTo(0L); return }
        if (index > 0) { index--; savedPosition = 0; savedDuration = 0; startCurrent() }
        else { p.seekTo(0L); savedPosition = 0; saveState() }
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
    fun applySkipSilence(on: Boolean) {
        skipSilence = on
        store.putString("skipSilence", if (on) "1" else "0")
        try { player?.skipSilenceEnabled = on } catch (e: Exception) {}
    }
    fun applyEqPreset(preset: String) {
        eqPreset = preset
        store.putString("eqPreset", preset)
        applyEq()
    }
    private fun applyEq() {
        val p = player ?: return
        try {
            val session = p.audioSessionId
            if (session == 0) return
            if (equalizer == null) {
                equalizer = android.media.audiofx.Equalizer(0, session)
                bassBoost = android.media.audiofx.BassBoost(0, session)
            }
            val eq = equalizer ?: return
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val max = range[1].toInt(); val min = range[0].toInt()
            // curva por preset (fracao do maximo, grave -> agudo)
            val curve = when (eqPreset) {
                "grave" -> listOf(0.9f, 0.7f, 0.2f, 0f, 0.2f)
                "agudo" -> listOf(0f, 0.1f, 0.3f, 0.7f, 0.9f)
                "voz" -> listOf(-0.3f, 0.2f, 0.8f, 0.6f, 0.1f)
                "festa" -> listOf(0.9f, 0.5f, 0f, 0.5f, 0.8f)
                "suave" -> listOf(0.3f, 0.2f, 0.1f, 0.2f, 0.3f)
                else -> listOf(0f, 0f, 0f, 0f, 0f)
            }
            eq.enabled = eqPreset != "normal"
            for (b in 0 until bands) {
                val f = curve.getOrElse(
                    if (bands <= 1) 0 else b * (curve.size - 1) / (bands - 1)) { 0f }
                val level = (f * if (f >= 0) max else -min).toInt()
                    .coerceIn(min, max).toShort()
                eq.setBandLevel(b.toShort(), level)
            }
            bassBoost?.let { bb ->
                bb.enabled = eqPreset in listOf("grave", "festa")
                if (bb.strengthSupported)
                    bb.setStrength(if (eqPreset == "festa") 700 else 550)
            }
        } catch (e: Exception) { /* equalizador e enfeite */ }
    }
    fun applySpeed(v: Float) {
        speed = v
        try { player?.setPlaybackSpeed(v) } catch (e: Exception) {}
    }
    fun setSleepTimer(minutes: Int) {
        sleepMinutes = minutes
        sleepJob?.cancel(); sleepJob = null
        if (minutes > 0) {
            sleepJob = scope.launch {
                kotlinx.coroutines.delay(minutes * 60_000L)
                try { player?.pause() } catch (e: Exception) {}
                playing = false; sleepMinutes = 0; saveState()
            }
        }
    }
    fun removeFromQueue(i: Int) {
        if (i !in queue.indices) return
        val q = queue.toMutableList(); q.removeAt(i); queue = q
        if (q.isEmpty()) { index = -1; playing = false; return }
        if (i < index) index--
        else if (i == index) {
            index = index.coerceAtMost(q.size - 1)
            savedPosition = 0; savedDuration = 0; retries = 0
            startCurrent()
        }
        saveState()
    }
    fun moveInQueue(from: Int, to: Int) {
        if (from !in queue.indices || to !in queue.indices || from == to) return
        val q = queue.toMutableList()
        val item = q.removeAt(from); q.add(to, item); queue = q
        index = when {
            index == from -> to
            from < index && to >= index -> index - 1
            from > index && to <= index -> index + 1
            else -> index
        }
        saveState()
    }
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
