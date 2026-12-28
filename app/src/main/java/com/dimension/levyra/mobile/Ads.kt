package com.dimension.levyra.mobile

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Anuncios dos apps da Dimension (so os nossos): tocam aleatoriamente
// quando a playlist acaba. A fonte e um manifesto JSON editavel
// (URL nas configuracoes) — da pra trocar/adicionar anuncios depois
// sem atualizar o app. Sem manifesto, usa a lista embutida com
// jingle gerado no aparelho. Tem botao de pular e opcao de desligar.

data class DimensionAd(
    val id: String, val app: String, val title: String, val text: String,
    val audioUrl: String = "", val videoUrl: String = "",
    val imageUrl: String = "", val link: String = "",
    val durationSec: Int = 8, val skipAfterSec: Int = 3,
    val colorA: String = "#7C3AED", val colorB: String = "#4ADE80"
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("app", app).put("title", title).put("text", text)
        .put("audioUrl", audioUrl).put("videoUrl", videoUrl)
        .put("imageUrl", imageUrl).put("link", link)
        .put("durationSec", durationSec).put("skipAfterSec", skipAfterSec)
        .put("colorA", colorA).put("colorB", colorB)
    companion object {
        fun from(o: JSONObject) = DimensionAd(
            o.optString("id"), o.optString("app"), o.optString("title"),
            o.optString("text"), o.optString("audioUrl"), o.optString("videoUrl"),
            o.optString("imageUrl"), o.optString("link"),
            o.optInt("durationSec", 8).coerceIn(4, 60),
            o.optInt("skipAfterSec", 3).coerceIn(0, 30),
            o.optString("colorA", "#7C3AED"), o.optString("colorB", "#4ADE80"))
    }
}

const val DEFAULT_ADS_MANIFEST = "https://dimenshift.pages.dev/levyra-ads.json"

val BuiltinAds = listOf(
    DimensionAd("violet-play", "Violet.Play", "Joga Xbox na TV e no celular",
        "Violet.Play: tua conta Microsoft sincronizada em todas as telas da casa.",
        link = "https://dimenshift.pages.dev", colorA = "#7C3AED", colorB = "#EC4899"),
    DimensionAd("tempo-browser", "Tempo Browser", "A internet de 10 anos atras",
        "Tempo Browser mostra as paginas do dia exato de 10 anos atras, so pelo Wayback.",
        link = "https://dimenshift.pages.dev", colorA = "#0284C7", colorB = "#4ADE80"),
    DimensionAd("retro", "Retro / Bitstalgia", "Um PC antigo dentro do navegador",
        "Orkut, MSN, fliperama e mais de 50 apps antigos funcionando no Bitstalgia.",
        link = "https://bitstalgia.pages.dev", colorA = "#D97706", colorB = "#EF4444"),
    DimensionAd("dimensao", "Dimensao", "Controla as TVs pelo celular",
        "Dimensao: festa, controle remoto e login por QR pra Levyra e Violet.Play.",
        link = "https://dimenshift.github.io/dimensao/", colorA = "#7C3AED", colorB = "#4ADE80"),
    DimensionAd("comet-store", "comet.store", "A loja de apps da Dimension",
        "comet.store no celular e na LG: apps da Dimension e muito mais, num lugar so.",
        link = "https://comet-store.pages.dev", colorA = "#DB2777", colorB = "#7C3AED"),
    DimensionAd("vblox", "V.blox", "Roblox lite pra celular e TV",
        "V.blox: catalogo no proprio app e jogo direto no navegador.",
        link = "https://dimenshift.pages.dev", colorA = "#059669", colorB = "#0284C7")
)

object Ads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var current by mutableStateOf<DimensionAd?>(null)
        private set
    var secondsLeft by mutableStateOf(0)
        private set
    var canSkip by mutableStateOf(false)
        private set
    private var lastAdId = ""
    private var job: kotlinx.coroutines.Job? = null
    private var tone: ToneGenerator? = null

    fun ads(store: Store): List<DimensionAd> {
        val raw = store.getString("adsManifestCache")
        if (raw.isNotEmpty()) {
            try {
                val arr = JSONObject(raw).optJSONArray("ads") ?: JSONArray(raw)
                val out = ArrayList<DimensionAd>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val ad = DimensionAd.from(o)
                    if (ad.id.isNotEmpty() && ad.app.isNotEmpty()) out.add(ad)
                }
                if (out.isNotEmpty()) return out
            } catch (e: Exception) { /* cache quebrado: usa embutidos */ }
        }
        return BuiltinAds
    }

    suspend fun refreshManifest(store: Store): Int {
        val url = store.adsManifestUrl()
        val text = kotlinx.coroutines.withContext(Dispatchers.IO) {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 12000; c.readTimeout = 20000
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode !in 200..299)
                throw Exception("manifesto respondeu ${c.responseCode}")
            c.inputStream.bufferedReader().readText()
        }
        // valida antes de guardar
        val parsed = JSONObject(text)
        val count = parsed.optJSONArray("ads")?.length() ?: 0
        if (count == 0) throw Exception("manifesto sem anuncios")
        store.putString("adsManifestCache", text)
        return count
    }

    // Chamado quando a playlist acaba. Retorna true se um anuncio entrou.
    fun maybePlay(store: Store): Boolean {
        if (!store.adsEnabled() || current != null) return false
        val list = ads(store)
        if (list.isEmpty()) return false
        val pool = list.filter { it.id != lastAdId }.ifEmpty { list }
        play(pool.random())
        return true
    }

    fun playNow(store: Store) {
        val list = ads(store)
        if (list.isEmpty()) return
        play(list.filter { it.id != lastAdId }.ifEmpty { list }.random())
    }

    private fun play(ad: DimensionAd) {
        stopInternal()
        current = ad
        lastAdId = ad.id
        secondsLeft = ad.durationSec
        canSkip = ad.skipAfterSec <= 0
        // audio do anuncio: URL do manifesto toca no player principal;
        // sem URL, jingle gerado no aparelho (nunca fica mudo)
        if (ad.audioUrl.isNotEmpty()) {
            PlayerController.playAdAudio(ad)
        } else if (ad.videoUrl.isEmpty()) {
            jingle(ad)
        }
        job = scope.launch {
            var elapsed = 0
            while (elapsed < ad.durationSec) {
                delay(1000); elapsed++
                secondsLeft = ad.durationSec - elapsed
                if (elapsed >= ad.skipAfterSec) canSkip = true
            }
            finish()
        }
    }

    private fun jingle(ad: DimensionAd) {
        try {
            tone?.release()
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            tone = tg
            val notes = listOf(
                ToneGenerator.TONE_DTMF_1, ToneGenerator.TONE_DTMF_5,
                ToneGenerator.TONE_DTMF_9, ToneGenerator.TONE_DTMF_5)
            scope.launch {
                notes.forEach { n ->
                    try { tg.startTone(n, 260) } catch (e: Exception) {}
                    delay(320)
                }
            }
        } catch (e: Exception) { /* sem jingle, segue visual */ }
    }

    fun skip() { if (canSkip) finish() }

    fun finish() {
        stopInternal()
        current = null
        secondsLeft = 0
        canSkip = false
        PlayerController.onAdFinished()
    }

    private fun stopInternal() {
        job?.cancel(); job = null
        try { tone?.release() } catch (e: Exception) {}
        tone = null
    }
}

@Composable
fun AdOverlay(store: Store, say: (String) -> Unit) {
    val ad = Ads.current
    val ctx = LocalContext.current
    AnimatedVisibility(visible = ad != null,
        enter = fadeIn(tween(300)) + slideInVertically(
            tween(440, easing = FastOutSlowInEasing)) { it } +
            scaleIn(tween(440, easing = FastOutSlowInEasing), initialScale = 0.94f),
        exit = fadeOut(tween(240)) + slideOutVertically(tween(320)) { it } +
            scaleOut(tween(320), targetScale = 0.96f)) {
        if (ad == null) return@AnimatedVisibility
        val colorA = try {
            Color(android.graphics.Color.parseColor(ad.colorA)) } catch (e: Exception) { Violet2 }
        val colorB = try {
            Color(android.graphics.Color.parseColor(ad.colorB)) } catch (e: Exception) { Green }
        val progress by animateFloatAsState(
            if (ad.durationSec > 0)
                1f - Ads.secondsLeft.toFloat() / ad.durationSec else 1f,
            tween(900), label = "ad-progress")
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f))
            .statusBarsPadding().navigationBarsPadding()
            .padding(20.dp), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(26.dp), color = Card,
                shadowElevation = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Box(Modifier.fillMaxWidth().height(210.dp)
                        .background(Brush.linearGradient(listOf(colorA, colorB)))) {
                        if (ad.videoUrl.isNotEmpty()) {
                            val videoPlayer = remember(ad.id) {
                                ExoPlayer.Builder(ctx).build().apply {
                                    setMediaItem(MediaItem.fromUri(ad.videoUrl))
                                    repeatMode = androidx.media3.common.Player.REPEAT_MODE_ALL
                                    prepare(); playWhenReady = true
                                }
                            }
                            DisposableEffect(ad.id) {
                                onDispose { videoPlayer.release() } }
                            AndroidView(factory = { c ->
                                PlayerView(c).apply {
                                    player = videoPlayer; useController = false
                                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout
                                        .RESIZE_MODE_ZOOM
                                }
                            }, modifier = Modifier.fillMaxSize())
                        } else if (ad.imageUrl.isNotEmpty()) {
                            AsyncImage(ad.imageUrl, null, Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop)
                        } else {
                            Column(Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                val pulse = androidx.compose.animation.core
                                    .rememberInfiniteTransition(label = "ad-pulse")
                                val s by pulse.animateFloat(1f, 1.12f,
                                    androidx.compose.animation.core.infiniteRepeatable(
                                        tween(700, easing = FastOutSlowInEasing),
                                        androidx.compose.animation.core.RepeatMode.Reverse),
                                    label = "ad-scale")
                                Box(Modifier.size(84.dp)
                                    .graphicsLayer(scaleX = s, scaleY = s)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Campaign, null,
                                        tint = Color.White,
                                        modifier = Modifier.size(44.dp))
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(ad.app, color = Color.White, fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold)
                            }
                        }
                        Box(Modifier.align(Alignment.TopStart).padding(12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text("Anuncio Dimension · ${Ads.secondsLeft}s",
                                color = Color.White, fontSize = 11.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(4.dp).background(Card2)) {
                        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(colorA, colorB))))
                    }
                    Column(Modifier.padding(18.dp)) {
                        Text(ad.title, color = Color.White, fontSize = 19.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(ad.text, color = Muted, fontSize = 14.sp)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (ad.link.isNotEmpty()) {
                                Button(onClick = {
                                    try {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                            Uri.parse(ad.link)))
                                    } catch (e: Exception) { say("Nao consegui abrir") }
                                }, colors = ButtonDefaults.buttonColors(
                                    containerColor = colorA),
                                    shape = RoundedCornerShape(14.dp)) {
                                    Text("Conhecer")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { Ads.skip() },
                                enabled = Ads.canSkip,
                                shape = RoundedCornerShape(14.dp)) {
                                Text(if (Ads.canSkip) "Pular anuncio"
                                    else "Pular em ${maxOf(0, ad.skipAfterSec -
                                        (ad.durationSec - Ads.secondsLeft))}s",
                                    color = if (Ads.canSkip) Color.White else Muted)
                            }
                        }
                        TextButton(onClick = {
                            store.setAdsEnabled(false)
                            Ads.finish()
                            say("Anuncios Dimension desligados (liga em Conta)")
                        }) {
                            Text("Desligar anuncios", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
