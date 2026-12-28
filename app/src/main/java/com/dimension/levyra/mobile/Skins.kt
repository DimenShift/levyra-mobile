package com.dimension.levyra.mobile

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Base64
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Sistema de skins da Dimension: compra com Dimen, coleciona e equipa.
// Molduras animadas, fundos vivos, nome brilhante, pet no player e
// sons de play raros. Passe Dimension, caixa misteriosa semanal,
// sorteio semanal, emblema de fundador e troca de temas por codigo.

data class SkinItem(val id: String, val name: String, val kind: String,
                    val price: Int, val desc: String,
                    val colorA: Color, val colorB: Color)

val SkinCatalog = listOf(
    // molduras animadas (em volta da capa)
    SkinItem("frame-neon", "Moldura Neon", "frame", 60,
        "Borda neon pulsante roxo/verde", Violet, Green),
    SkinItem("frame-fogo", "Moldura Fogo", "frame", 90,
        "Chamas laranja/vermelho girando", Color(0xFFF97316), Color(0xFFEF4444)),
    SkinItem("frame-gelo", "Moldura Gelo", "frame", 90,
        "Cristais azuis brilhando", Color(0xFF38BDF8), Color(0xFFE0F2FE)),
    SkinItem("frame-arcoiris", "Moldura Arco-iris", "frame", 140,
        "Todas as cores rodando", Color(0xFFEC4899), Color(0xFFFACC15)),
    SkinItem("frame-ouro", "Moldura Ouro", "frame", 200,
        "Ouro de fundador", Color(0xFFFACC15), Color(0xFFD97706)),
    // fundos vivos do player
    SkinItem("bg-galaxia", "Fundo Galaxia", "bg", 120,
        "Estrelas e nebulosa atras do player", Violet2, Color(0xFFEC4899)),
    SkinItem("bg-chuva", "Chuva Neon", "bg", 100,
        "Gotas neon caindo", Color(0xFF38BDF8), Green),
    SkinItem("bg-aurora", "Aurora Boreal", "bg", 130,
        "Ondas verdes do ceu", Green, Color(0xFF38BDF8)),
    SkinItem("bg-confete", "Confete de Festa", "bg", 80,
        "Confete caindo sem parar", Color(0xFFEC4899), Color(0xFFFACC15)),
    // nome brilhante
    SkinItem("name-violeta", "Nome Violeta Brilhante", "name", 50,
        "Teu nome brilha roxo/verde", Violet, Green),
    SkinItem("name-ouro", "Nome Dourado", "name", 110,
        "Nome de ouro puro", Color(0xFFFACC15), Color(0xFFD97706)),
    SkinItem("name-rosa", "Nome Rosa Neon", "name", 70,
        "Rosa neon chamativo", Color(0xFFEC4899), Color(0xFFA855F7)),
    // pets do player
    SkinItem("pet-azedin", "Pet Azedin", "pet", 150,
        "Um bichinho verde dancando no player", Green, Violet),
    SkinItem("pet-gato", "Pet Gatinho", "pet", 100,
        "Gatinho roxo balancando a cabeca", Violet, Color(0xFFEC4899)),
    SkinItem("pet-robo", "Pet Robo DJ", "pet", 120,
        "Robozinho com fone de ouvido", Color(0xFF38BDF8), Violet2),
    // sons de play raros
    SkinItem("sound-sino", "Som Sino Magico", "sound", 60,
        "Sininho ao apertar play", Color(0xFFFACC15), Green),
    SkinItem("sound-arcade", "Som Arcade", "sound", 80,
        "Moeda de fliperama no play", Color(0xFFF97316), Color(0xFFEF4444)),
    SkinItem("sound-portal", "Som Portal", "sound", 110,
        "Portal Dimension abrindo", Violet2, Green)
)

object Skins {
    var tick by mutableStateOf(0)
        private set

    fun owned(store: Store): Set<String> {
        val raw = store.profileString("ownedSkins")
        if (raw.isEmpty()) return emptySet()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.optString(it) }.toSet()
        } catch (e: Exception) { emptySet() }
    }

    fun grant(store: Store, skinId: String) {
        val set = owned(store) + skinId
        store.putProfileString("ownedSkins", JSONArray(set.toList()).toString())
        tick++
    }

    fun buy(store: Store, item: SkinItem): Boolean {
        if (item.id in owned(store)) return false
        if (!Dimen.spend(store, item.price, "Skin: " + item.name)) return false
        grant(store, item.id)
        equip(store, item)
        return true
    }

    fun equipped(store: Store, kind: String): String =
        store.profileString("equipped:$kind")

    fun equip(store: Store, item: SkinItem) {
        store.putProfileString("equipped:" + item.kind, item.id)
        tick++
    }

    fun unequip(store: Store, kind: String) {
        store.putProfileString("equipped:$kind", "")
        tick++
    }

    fun equippedItem(store: Store, kind: String): SkinItem? =
        SkinCatalog.firstOrNull { it.id == equipped(store, kind) }

    // ---- Passe Dimension ----
    fun passPremium(store: Store): Boolean =
        store.profileString("passPremium") == "1"

    fun buyPass(store: Store): Boolean {
        if (passPremium(store)) return false
        if (!Dimen.spend(store, 200, "Passe Dimension premium")) return false
        store.putProfileString("passPremium", "1")
        tick++
        return true
    }

    // niveis do passe por Dimen ganho na vida
    val passTiers = listOf(100, 300, 600, 1000, 1600, 2500)

    fun claimPassTier(store: Store, tier: Int): Int {
        val earned = Dimen.lifetimeEarned(store)
        if (tier !in passTiers.indices || earned < passTiers[tier]) return 0
        var total = 0
        if (Dimen.award(store, "pass:free:$tier", 15 + tier * 10,
                "Passe Dimension nivel ${tier + 1}")) total += 15 + tier * 10
        if (passPremium(store) &&
            Dimen.award(store, "pass:premium:$tier", 40 + tier * 20,
                "Passe premium nivel ${tier + 1}")) total += 40 + tier * 20
        return total
    }

    // ---- Caixa misteriosa semanal ----
    fun mysteryWeek(): String {
        val cal = java.util.Calendar.getInstance()
        return "${cal.get(java.util.Calendar.YEAR)}w" +
            "${cal.get(java.util.Calendar.WEEK_OF_YEAR)}"
    }

    fun mysteryAvailable(store: Store): Boolean =
        Dimen.ledger(store).none { it.id.startsWith("mystery:" + mysteryWeek()) } &&
            store.profileString("mysteryOpened") != mysteryWeek()

    fun openMysteryBox(store: Store): String {
        if (!mysteryAvailable(store)) return "Caixa da semana ja aberta"
        store.putProfileString("mysteryOpened", mysteryWeek())
        val unowned = SkinCatalog.filter { it.id !in owned(store) }
        return if (unowned.isNotEmpty() && (0..2).random() == 0) {
            val skin = unowned.random()
            grant(store, skin.id)
            "Skin gratis: " + skin.name
        } else {
            val amount = listOf(20, 30, 40, 60, 100).random()
            Dimen.award(store, "mystery:" + mysteryWeek(), amount,
                "Caixa misteriosa semanal")
            "+$amount Dimen"
        }
    }

    // ---- Sorteio Dimension semanal ----
    fun drawTicket(store: Store): Int =
        store.profileString("drawTicket:" + mysteryWeek()).toIntOrNull() ?: -1

    fun buyDrawTicket(store: Store): Int {
        if (drawTicket(store) >= 0) return drawTicket(store)
        if (!Dimen.spend(store, 10, "Bilhete do sorteio Dimension")) return -1
        val number = (0..99).random()
        store.putProfileString("drawTicket:" + mysteryWeek(), number.toString())
        tick++
        return number
    }

    fun drawWinningNumber(): Int =
        (mysteryWeek().hashCode().let { if (it < 0) -it else it }) % 100

    fun claimDrawPrize(store: Store): Int {
        val ticket = drawTicket(store)
        if (ticket < 0) return 0
        val win = drawWinningNumber()
        val prize = when {
            ticket == win -> 300
            ticket % 10 == win % 10 -> 30
            else -> 0
        }
        if (prize > 0 && Dimen.award(store, "draw:" + mysteryWeek(), prize,
                "Sorteio Dimension (bilhete $ticket)")) return prize
        return 0
    }

    // ---- Emblema de fundador ----
    fun founderBadge(store: Store): Boolean =
        store.profileString("founderBadge") == "1"

    fun claimFounder(store: Store): Boolean {
        if (founderBadge(store)) return false
        store.putProfileString("founderBadge", "1")
        Dimen.award(store, "ach:founder", 25, "Emblema de fundador")
        tick++
        return true
    }

    // ---- Troca de temas entre amigos (codigo) ----
    fun exportThemeCode(store: Store): String {
        val obj = JSONObject()
            .put("playerStyle", store.playerStyle())
            .put("miniStyle", store.miniStyle())
            .put("frame", equipped(store, "frame"))
            .put("bg", equipped(store, "bg"))
            .put("name", equipped(store, "name"))
            .put("pet", equipped(store, "pet"))
            .put("sound", equipped(store, "sound"))
        return "DIMEN1:" + Base64.encodeToString(
            obj.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun importThemeCode(store: Store, code: String): String {
        return try {
            val clean = code.trim().removePrefix("DIMEN1:")
            val obj = JSONObject(String(
                Base64.decode(clean, Base64.DEFAULT), Charsets.UTF_8))
            obj.optString("playerStyle").ifEmpty { null }?.let {
                store.setPlayerStyle(it) }
            obj.optString("miniStyle").ifEmpty { null }?.let {
                store.setMiniStyle(it) }
            var missing = 0
            listOf("frame", "bg", "name", "pet", "sound").forEach { kind ->
                val id = obj.optString(kind)
                if (id.isNotEmpty()) {
                    val item = SkinCatalog.firstOrNull { it.id == id }
                    if (item != null && id in owned(store)) equip(store, item)
                    else if (item != null) missing++
                }
            }
            tick++
            if (missing > 0) "Tema aplicado (faltam $missing skins na tua colecao)"
            else "Tema do amigo aplicado"
        } catch (e: Exception) { "Codigo de tema invalido" }
    }

    // ---- Som de play raro ----
    fun playSound(store: Store) {
        val id = equipped(store, "sound")
        if (id.isEmpty()) return
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 50)
            val notes = when (id) {
                "sound-sino" -> listOf(ToneGenerator.TONE_DTMF_9,
                    ToneGenerator.TONE_DTMF_6, ToneGenerator.TONE_DTMF_3)
                "sound-arcade" -> listOf(ToneGenerator.TONE_DTMF_1,
                    ToneGenerator.TONE_DTMF_2, ToneGenerator.TONE_DTMF_3,
                    ToneGenerator.TONE_DTMF_6)
                else -> listOf(ToneGenerator.TONE_DTMF_7, ToneGenerator.TONE_DTMF_4,
                    ToneGenerator.TONE_DTMF_8, ToneGenerator.TONE_DTMF_5)
            }
            Thread {
                try {
                    notes.forEach { n -> tg.startTone(n, 180); Thread.sleep(200) }
                    Thread.sleep(250); tg.release()
                } catch (e: Exception) { try { tg.release() } catch (_: Exception) {} }
            }.start()
        } catch (e: Exception) { /* som e enfeite */ }
    }
}

// Moldura animada em volta da capa (overlay no player)
@Composable
fun FrameOverlay(store: Store) {
    val item = Skins.equippedItem(store, "frame") ?: return
    val transition = rememberInfiniteTransition(label = "frame")
    val phase by transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "frame-phase")
    val pulse by transition.animateFloat(0.55f, 1f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing),
            RepeatMode.Reverse), label = "frame-pulse")
    Box(Modifier.fillMaxSize().padding(18.dp)
        .border(5.dp, Brush.sweepGradient(listOf(
            item.colorA.copy(alpha = pulse), item.colorB,
            item.colorA.copy(alpha = pulse), Color.Transparent,
            item.colorB.copy(alpha = pulse))),
            RoundedCornerShape(30.dp))
        .graphicsLayer { alpha = 0.85f })
    // faiscas nos cantos
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        for (i in 0 until 24) {
            val t = (phase + i / 24f) % 1f
            val x = when {
                t < 0.25f -> w * (t * 4)
                t < 0.5f -> w
                t < 0.75f -> w * (1 - (t - 0.5f) * 4)
                else -> 0f
            }
            val y = when {
                t < 0.25f -> 0f
                t < 0.5f -> h * ((t - 0.25f) * 4)
                t < 0.75f -> h
                else -> h * (1 - (t - 0.75f) * 4)
            }
            drawCircle(color = item.colorB.copy(alpha = 0.8f), radius = 5f,
                center = Offset(x, y))
        }
    }
}

// Fundo vivo comprado (atras de tudo no player)
@Composable
fun LiveBackground(store: Store, playing: Boolean) {
    val item = Skins.equippedItem(store, "bg") ?: return
    val transition = rememberInfiniteTransition(label = "live-bg")
    val phase by transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "bg-phase")
    val energy = if (playing) 1f else 0.4f
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        when (item.id) {
            "bg-chuva" -> for (i in 0 until 70) {
                val x = (i * 137 % 100) / 100f * w
                val y = ((phase * (1.2f + (i % 5) * 0.25f) + i * 0.37f) % 1f) * h
                drawLine(color = item.colorA.copy(alpha = 0.55f * energy),
                    start = Offset(x, y), end = Offset(x - 8f, y + 46f),
                    strokeWidth = 3f)
            }
            "bg-confete" -> for (i in 0 until 60) {
                val x = (i * 89 % 100) / 100f * w +
                    sin((phase * 6f + i) * 2 * PI).toFloat() * 24f
                val y = ((phase * (0.7f + (i % 4) * 0.2f) + i * 0.53f) % 1f) * h
                drawRect(color = listOf(item.colorA, item.colorB, Green, Violet)[i % 4]
                    .copy(alpha = 0.75f * energy),
                    topLeft = Offset(x, y),
                    size = androidx.compose.ui.geometry.Size(12f, 7f))
            }
            "bg-aurora" -> for (band in 0..3) {
                for (xStep in 0..40) {
                    val x = w * xStep / 40f
                    val y = h * (0.16f + band * 0.13f) +
                        sin((phase * 2f + xStep * 0.22f + band) * 2 * PI)
                            .toFloat() * h * 0.07f * energy
                    drawCircle(color = item.colorA.copy(alpha = 0.16f * energy),
                        radius = w * 0.09f, center = Offset(x, y))
                }
            }
            else -> { // galaxia
                for (i in 0 until 110) {
                    val x = (i * 173 % 100) / 100f * w
                    val y = (i * 257 % 100) / 100f * h
                    val tw = 0.35f + 0.65f * (0.5f + 0.5f *
                        sin((phase * 8f + i * 1.3f) * 2 * PI).toFloat())
                    drawCircle(color = Color.White.copy(alpha = 0.8f * tw * energy),
                        radius = 1.6f + (i % 3), center = Offset(x, y))
                }
                drawCircle(brush = Brush.radialGradient(listOf(
                    item.colorA.copy(alpha = 0.35f * energy), Color.Transparent),
                    center = Offset(w * 0.75f, h * 0.22f), radius = w * 0.55f),
                    radius = w * 0.55f, center = Offset(w * 0.75f, h * 0.22f))
                drawCircle(brush = Brush.radialGradient(listOf(
                    item.colorB.copy(alpha = 0.28f * energy), Color.Transparent),
                    center = Offset(w * 0.2f, h * 0.7f), radius = w * 0.5f),
                    radius = w * 0.5f, center = Offset(w * 0.2f, h * 0.7f))
            }
        }
    }
}

// Pet dancando no canto do player (desenhado, sem imagem externa)
@Composable
fun PetView(store: Store, playing: Boolean, modifier: Modifier = Modifier) {
    val item = Skins.equippedItem(store, "pet") ?: return
    val transition = rememberInfiniteTransition(label = "pet")
    val bounce by transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(if (playing) 420 else 1400,
            easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pet-bounce")
    val tilt by transition.animateFloat(-8f, 8f,
        infiniteRepeatable(tween(if (playing) 560 else 1800,
            easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pet-tilt")
    Column(modifier.graphicsLayer {
            translationY = -bounce * if (playing) 22f else 6f
            rotationZ = tilt
        }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            // orelhas
            Box(Modifier.align(Alignment.TopStart).offset(x = 6.dp, y = 2.dp)
                .size(20.dp).clip(CircleShape).background(item.colorA))
            Box(Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 2.dp)
                .size(20.dp).clip(CircleShape).background(item.colorA))
            // corpo/cabeca
            Box(Modifier.size(56.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(item.colorA, item.colorB)))
                .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape)
                            .background(Color.White))
                        Box(Modifier.size(8.dp).clip(CircleShape)
                            .background(Color.White))
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.width(18.dp).height(8.dp)
                        .clip(RoundedCornerShape(0.dp, 0.dp, 9.dp, 9.dp))
                        .background(Color.White.copy(alpha = 0.9f)))
                }
            }
            if (item.id == "pet-robo") {
                Icon(Icons.Filled.Headphones, null, tint = Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).size(30.dp))
            }
        }
        Text(item.name.removePrefix("Pet "), color = Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

// Nome brilhante (gradiente animado) quando a skin esta equipada
@Composable
fun GlowingName(store: Store, name: String, fontSize: Int = 24) {
    val item = Skins.equippedItem(store, "name")
    if (item == null) {
        Text(name, color = Color.White, fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        return
    }
    val transition = rememberInfiniteTransition(label = "name-glow")
    val phase by transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "name-phase")
    val colors = listOf(item.colorA, item.colorB, Color.White, item.colorA)
    val shifted = colors.drop((phase * colors.size).toInt() % colors.size) +
        colors.take((phase * colors.size).toInt() % colors.size)
    Text(name, fontSize = fontSize.sp, fontWeight = FontWeight.Bold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = androidx.compose.ui.text.TextStyle(
            brush = Brush.horizontalGradient(shifted)))
}
