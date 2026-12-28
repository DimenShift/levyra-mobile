package com.dimension.levyra.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

// Dimen: pontos da Dimension. Ganha cantando no karaoke, em conquistas
// e (base pronta) em outros apps Dimension; gasta nos apps tambem.
// Saldo e extrato sincronizam na conta Dimension no documento
// dimen:<perfil> do levyra_sync — qualquer app Dimension logado na
// mesma conta le/escreve esse documento (formato em dimen-pontos.md).

data class DimenEntry(val id: String, val delta: Int, val reason: String,
                      val app: String, val ts: Long) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("delta", delta)
        .put("reason", reason).put("app", app).put("ts", ts)
    companion object {
        fun from(o: JSONObject) = DimenEntry(o.optString("id"), o.optInt("delta"),
            o.optString("reason"), o.optString("app", "levyra"), o.optLong("ts"))
    }
}

object Dimen {
    var balanceTick by mutableStateOf(0)
        private set

    fun bumpBalance() { balanceTick++ }

    fun ledger(store: Store): List<DimenEntry> {
        val raw = store.profileString("dimenLedger")
        if (raw.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(raw); val out = ArrayList<DimenEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val e = DimenEntry.from(o)
                if (e.id.isNotEmpty()) out.add(e)
            }
            out.sortedByDescending { it.ts }
        } catch (e: Exception) { emptyList() }
    }

    fun balance(store: Store): Int = ledger(store).sumOf { it.delta }

    fun saveLedger(store: Store, list: List<DimenEntry>) {
        val arr = JSONArray()
        list.sortedByDescending { it.ts }.take(300).forEach { arr.put(it.toJson()) }
        store.putProfileString("dimenLedger", arr.toString())
        balanceTick++
    }

    // Ganha pontos. id unico evita duplicar (conquista/karaoke do dia).
    fun award(store: Store, id: String, amount: Int, reason: String,
              app: String = "levyra"): Boolean {
        if (amount <= 0) return false
        val list = ledger(store)
        if (list.any { it.id == id }) return false
        saveLedger(store, list + DimenEntry(id, amount, reason, app,
            System.currentTimeMillis()))
        syncSoon(store)
        return true
    }

    // Gasta pontos (loja do Levyra e, pela mesma base, outros apps).
    fun spend(store: Store, amount: Int, reason: String,
              app: String = "levyra"): Boolean {
        if (amount <= 0 || balance(store) < amount) return false
        saveLedger(store, ledger(store) + DimenEntry(
            "spend:" + System.currentTimeMillis().toString(36) + ":" +
                (0..9999).random(), -amount, reason, app,
            System.currentTimeMillis()))
        syncSoon(store)
        return true
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private fun syncSoon(store: Store) {
        scope.launch {
            try { Dimension.sync(store) } catch (e: Exception) { /* offline */ }
        }
    }

    // Conquistas do Levyra (uma vez cada)
    fun checkAchievements(store: Store): List<String> {
        val won = ArrayList<String>()
        fun tryAward(id: String, amount: Int, reason: String) {
            if (award(store, "ach:$id", amount, reason)) won.add(reason)
        }
        if (store.favorites().isNotEmpty())
            tryAward("first-fav", 10, "Primeiro favorito")
        if (store.favorites().size >= 10)
            tryAward("fav-10", 25, "10 favoritos")
        if (store.totalPlays() >= 10)
            tryAward("plays-10", 20, "10 musicas tocadas")
        if (store.totalPlays() >= 50)
            tryAward("plays-50", 50, "50 musicas tocadas")
        if (store.downloads().isNotEmpty())
            tryAward("first-download", 10, "Primeiro download offline")
        if (store.localPlaylists().isNotEmpty())
            tryAward("first-playlist", 15, "Primeira playlist criada")
        if (store.history().size >= 20)
            tryAward("history-20", 20, "20 musicas no historico")
        if (store.dimSession() != null)
            tryAward("dimension-account", 20, "Conta Dimension conectada")
        return won
    }

    fun karaokeSessionsToday(store: Store): Int {
        val today = java.text.SimpleDateFormat("yyyyMMdd",
            java.util.Locale.US).format(java.util.Date())
        return ledger(store).count { it.id.startsWith("karaoke:$today:") }
    }

    fun awardKaraoke(store: Store, song: Song, score: Int): Int {
        if (karaokeSessionsToday(store) >= 3) return 0
        val dow = java.util.Calendar.getInstance()
            .get(java.util.Calendar.DAY_OF_WEEK)
        val weekend = dow == java.util.Calendar.SATURDAY ||
            dow == java.util.Calendar.SUNDAY
        val amount = ((score / 20) * if (weekend) 2 else 1).coerceIn(1, 80)
        val today = java.text.SimpleDateFormat("yyyyMMdd",
            java.util.Locale.US).format(java.util.Date())
        val id = "karaoke:$today:" + System.currentTimeMillis().toString(36)
        return if (award(store, id, amount,
                "Karaoke: " + song.title + " (" + score + " pts" +
                if (weekend) ", fim de semana x2)" else ")")) amount else 0
    }
}

// Karaoke com microfone: mede voz (volume + altura) enquanto a letra
// passa. Pontua presenca de voz, estabilidade e cantar nas linhas.
object KaraokeScorer {
    var active by mutableStateOf(false)
        private set
    var score by mutableStateOf(0)
        private set
    var combo by mutableStateOf(0)
        private set
    var level by mutableStateOf(0f) // 0..1 volume da voz
        private set
    var singing by mutableStateOf(false)
        private set
    var secondsSung by mutableStateOf(0)
        private set
    private var record: AudioRecord? = null
    private var job: kotlinx.coroutines.Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    @Volatile private var generation = 0
    @Volatile var lyricTimes: List<Long> = emptyList()

    // Nunca derruba o app: qualquer falha do microfone (permissao negada,
    // mic ocupado, AudioRecord invalido, startRecording recusado pelo
    // sistema) vira apenas "false" e a tela avisa.
    fun start(ctx: android.content.Context): Boolean = synchronized(lock) {
        if (active) return true
        val granted = try {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) { false }
        if (!granted) return false
        val sources = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT
        )
        val rates = intArrayOf(44100, 48000, 16000)
        var rec: AudioRecord? = null
        var sampleRate = 44100
        outer@ for (rate in rates) {
            val minBuf = try {
                AudioRecord.getMinBufferSize(rate,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            } catch (e: Exception) { -1 }
            if (minBuf <= 0) continue
            for (source in sources) {
                val candidate = try {
                    AudioRecord(source, rate,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(minBuf, rate / 2))
                } catch (e: Exception) { null } ?: continue
                val initialized = try {
                    candidate.state == AudioRecord.STATE_INITIALIZED
                } catch (e: Exception) { false }
                if (!initialized) {
                    try { candidate.release() } catch (e: Exception) {}
                    continue
                }
                val recording = try {
                    candidate.startRecording()
                    candidate.recordingState == AudioRecord.RECORDSTATE_RECORDING
                } catch (e: Exception) { false }
                if (!recording) {
                    try { candidate.release() } catch (e: Exception) {}
                    continue
                }
                rec = candidate
                sampleRate = rate
                break@outer
            }
        }
        val started = rec ?: return false
        record = started
        score = 0; combo = 0; secondsSung = 0; level = 0f; singing = false
        active = true
        val myGen = ++generation
        val rate = sampleRate
        job = scope.launch {
            val buf = ShortArray(2048)
            var lastPitch = 0.0
            var stableFrames = 0
            var sungMs = 0L
            var errorStreak = 0
            try {
                while (active && generation == myGen) {
                    val n = try { started.read(buf, 0, buf.size) }
                        catch (e: Exception) { -1 }
                    if (n <= 0) {
                        if (++errorStreak > 40) break
                        delay(50); continue
                    }
                    errorStreak = 0
                    var sum = 0.0
                    var crossings = 0
                    for (i in 0 until n) {
                        val v = buf[i] / 32768.0
                        sum += v * v
                        if (i > 0 && (buf[i - 1] < 0) != (buf[i] < 0)) crossings++
                    }
                    val rms = sqrt(sum / n)
                    val db = if (rms > 0) 20 * log10(rms) else -90.0
                    val voice = db > -38
                    val pitch = crossings * rate / (2.0 * n)
                    val pitchOk = pitch in 70.0..1100.0
                    val stable = pitchOk && lastPitch > 0 &&
                        abs(pitch - lastPitch) / lastPitch < 0.12
                    if (stable) stableFrames++ else stableFrames = 0
                    if (pitchOk) lastPitch = pitch
                    val frameMs = n * 1000L / rate
                    if (voice && pitchOk) {
                        sungMs += frameMs
                        combo = minOf(50, combo + 1)
                        var pts = 2 + combo / 10
                        if (stableFrames >= 3) pts += 2
                        val pos = try { PlayerController.position() }
                            catch (e: Exception) { 0L }
                        if (lyricTimes.any { abs(it - pos) < 2500 }) pts += 1
                        score += pts
                    } else {
                        combo = maxOf(0, combo - 2)
                    }
                    secondsSung = (sungMs / 1000).toInt()
                    singing = voice && pitchOk
                    level = ((db + 55) / 40).toFloat().coerceIn(0f, 1f)
                }
            } catch (e: Exception) {
                // leitura do microfone falhou: encerra sem derrubar o app
            } finally {
                try { started.stop() } catch (e: Exception) {}
                try { started.release() } catch (e: Exception) {}
                synchronized(lock) {
                    if (generation == myGen) {
                        active = false
                        singing = false; level = 0f
                        if (record === started) record = null
                        job = null
                    }
                }
            }
        }
        true
    }

    fun stop(): Int = synchronized(lock) {
        active = false
        generation++
        job?.cancel(); job = null
        // stop() destrava a leitura; quem libera o AudioRecord e a
        // coroutine dona dele (finally), pra nao liberar no meio do read.
        try { record?.stop() } catch (e: Exception) {}
        record = null
        singing = false; level = 0f
        score
    }

    fun grade(score: Int): String = when {
        score >= 2500 -> "S"
        score >= 1600 -> "A"
        score >= 900 -> "B"
        score >= 400 -> "C"
        else -> "D"
    }
}

@Composable
fun DimenChip(store: Store, onClick: () -> Unit = {}) {
    val balance = remember(Dimen.balanceTick) { Dimen.balance(store) }
    val scale by animateFloatAsState(1f, spring(dampingRatio = 0.5f,
        stiffness = 380f), label = "dimen-chip")
    Surface(shape = RoundedCornerShape(999.dp), color = Card2,
        modifier = Modifier.clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Violet, Green))),
                contentAlignment = Alignment.Center) {
                Text("D", color = Color.White, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(7.dp))
            Text("$balance Dimen", color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Bold)
        }
    }
}

// ---- extras Dimen: nivel, check-in, missoes, medalhas, roleta ----
fun Dimen.lifetimeEarned(store: Store): Int =
    ledger(store).filter { it.delta > 0 }.sumOf { it.delta }

fun Dimen.level(store: Store): Pair<String, Int> {
    val earned = lifetimeEarned(store)
    val levels = listOf(0 to "Bronze", 200 to "Prata", 500 to "Ouro",
        1200 to "Diamante", 3000 to "Dimension")
    var name = "Bronze"; var next = 200
    for ((need, label) in levels) if (earned >= need) { name = label }
    next = levels.firstOrNull { it.first > earned }?.first ?: earned
    return name to next
}

fun Dimen.checkIn(store: Store): Int {
    val fmt = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
    val today = fmt.format(java.util.Date())
    val last = store.getString("dimenCheckInLast")
    if (last == today) return 0
    val yesterday = fmt.format(java.util.Date(
        System.currentTimeMillis() - 86400000L))
    val streak = if (last == yesterday)
        (store.getString("dimenCheckInStreak").toIntOrNull() ?: 0) + 1 else 1
    store.putString("dimenCheckInLast", today)
    store.putString("dimenCheckInStreak", streak.toString())
    val amount = 5 + minOf(20, streak * 2)
    return if (award(store, "checkin:$today", amount,
            "Check-in diario (sequencia de $streak)")) amount else 0
}

fun Dimen.checkInStreak(store: Store): Int =
    store.getString("dimenCheckInStreak").toIntOrNull() ?: 0

data class DimenMission(val id: String, val title: String, val progress: Int,
                        val goal: Int, val reward: Int, val claimed: Boolean)

fun Dimen.missions(store: Store): List<DimenMission> {
    val cal = java.util.Calendar.getInstance()
    val week = "${cal.get(java.util.Calendar.YEAR)}w" +
        "${cal.get(java.util.Calendar.WEEK_OF_YEAR)}"
    val claimed = ledger(store).map { it.id }.toSet()
    fun m(id: String, title: String, progress: Int, goal: Int, reward: Int) =
        DimenMission("mission:$week:$id", title, minOf(progress, goal), goal,
            reward, "mission:$week:$id" in claimed)
    return listOf(
        m("plays", "Ouvir 20 musicas", store.totalPlays(), 20, 30),
        m("favs", "Ter 5 favoritos", store.favorites().size, 5, 20),
        m("downloads", "Baixar 3 musicas", store.downloads().size, 3, 20),
        m("playlists", "Criar 2 playlists", store.localPlaylists().size, 2, 25),
        m("history", "Historico com 15 musicas", store.history().size, 15, 25)
    )
}

fun Dimen.claimMission(store: Store, mission: DimenMission): Boolean {
    if (mission.claimed || mission.progress < mission.goal) return false
    return award(store, mission.id, mission.reward, "Missao: " + mission.title)
}

fun Dimen.badges(store: Store): List<Pair<String, Boolean>> {
    val ids = ledger(store).map { it.id }.toSet()
    return listOf(
        "Primeiro favorito" to ("ach:first-fav" in ids),
        "Colecionador" to ("ach:fav-10" in ids),
        "Ouvinte fiel" to ("ach:plays-50" in ids),
        "Offline sempre" to ("ach:first-download" in ids),
        "DJ da casa" to ("ach:first-playlist" in ids),
        "Conta Dimension" to ("ach:dimension-account" in ids),
        "Cantor de karaoke" to ids.any { it.startsWith("karaoke:") },
        "Sequencia de 7 dias" to (checkInStreak(store) >= 7)
    )
}

fun Dimen.spinWheel(store: Store): Int {
    val today = java.text.SimpleDateFormat("yyyyMMdd",
        java.util.Locale.US).format(java.util.Date())
    val prizes = listOf(5, 10, 15, 20, 30, 50)
    val amount = prizes.random()
    return if (award(store, "wheel:$today", amount, "Roleta diaria Dimen"))
        amount else 0
}

fun Dimen.wheelSpunToday(store: Store): Boolean {
    val today = java.text.SimpleDateFormat("yyyyMMdd",
        java.util.Locale.US).format(java.util.Date())
    return ledger(store).any { it.id == "wheel:$today" }
}

// Transferir Dimen pra outro perfil da mesma conta
fun Dimen.transfer(store: Store, toProfileId: String, amount: Int): Boolean {
    if (amount <= 0 || balance(store) < amount) return false
    if (!spend(store, amount, "Transferencia pra outro perfil")) return false
    val raw = store.profileString("dimenLedger", toProfileId)
    val arr = try { JSONArray(raw.ifEmpty { "[]" }) } catch (e: Exception) { JSONArray() }
    arr.put(DimenEntry("transfer:" + System.currentTimeMillis().toString(36),
        amount, "Transferencia recebida", "levyra",
        System.currentTimeMillis()).toJson())
    store.putProfileString("dimenLedger", arr.toString(), toProfileId)
    bumpBalance()
    return true
}
