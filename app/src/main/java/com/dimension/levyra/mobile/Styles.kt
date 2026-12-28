package com.dimension.levyra.mobile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

// Estilos de player e de mini player — inspirados nos apps conhecidos
// e estilos unicos nossos (Aurora, Dimension, Fita cassete).
data class StyleDef(val id: String, val name: String, val desc: String,
                    val accent: Color, val accent2: Color)

val PlayerStyles = listOf(
    StyleDef("aurora", "Aurora Levyra", "Disco girando + canvas vivo (o nosso)",
        Violet, Green),
    StyleDef("spotify", "Verde streaming", "Capa quadrada grande, verde neon",
        Color(0xFF1DB954), Color(0xFF1ED760)),
    StyleDef("ytmusic", "Vermelho music", "Cartao arredondado, brilho vermelho",
        Color(0xFFFF0033), Color(0xFFFF4E45)),
    StyleDef("apple", "Vidro branco", "Capa flutuante, vidro e respiro",
        Color(0xFFFA2D48), Color(0xFFFF6482)),
    StyleDef("vinyl", "Vinil classico", "Disco preto com sulcos e rotulo",
        Color(0xFFF59E0B), Color(0xFFEF4444)),
    StyleDef("canvas", "Canvas tela cheia", "Arte ocupa tudo, controles por cima",
        Violet, Color(0xFFEC4899)),
    StyleDef("dimension", "Portal Dimension", "Aneis do portal roxo/verde (unico)",
        Violet2, Green),
    StyleDef("cassette", "Fita cassete", "Fita retro com rolos girando (unico)",
        Color(0xFFF97316), Color(0xFFFACC15)),
    StyleDef("minimal", "Minimalista", "So a capa, o resto some",
        Color.White, Muted)
)

val MiniStyles = listOf(
    StyleDef("aurora", "Aurora Levyra", "Cartao roxo flutuante (o nosso)",
        Violet, Green),
    StyleDef("spotify", "Verde streaming", "Barra escura com coracao verde",
        Color(0xFF1DB954), Color(0xFF1ED760)),
    StyleDef("ytmusic", "Vermelho music", "Barra fina com progresso no topo",
        Color(0xFFFF0033), Color(0xFFFF4E45)),
    StyleDef("apple", "Vidro branco", "Pilula de vidro flutuante",
        Color(0xFFFA2D48), Color(0xFFFF6482)),
    StyleDef("pill", "Pilula compacta", "Bolinha no centro, so o essencial",
        Violet, Green),
    StyleDef("vinyl", "Vinil girando", "Disquinho redondo rodando",
        Color(0xFFF59E0B), Color(0xFFEF4444)),
    StyleDef("dimension", "Portal Dimension", "Borda gradiente do portal (unico)",
        Violet2, Green),
    StyleDef("minimal", "Minimalista", "Texto e play, nada mais",
        Color.White, Muted)
)

fun styleDef(id: String, list: List<StyleDef>): StyleDef =
    list.firstOrNull { it.id == id } ?: list[0]

@Composable
fun CoverImage(song: Song, modifier: Modifier, round: Int = 14) {
    if (song.thumb.isNotEmpty()) {
        AsyncImage(song.thumb.replace("w120-h120", "w544-h544"), null,
            modifier.clip(RoundedCornerShape(round.dp)),
            contentScale = ContentScale.Crop)
    } else {
        Box(modifier.clip(RoundedCornerShape(round.dp)).background(Card2),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.MusicNote, null, tint = Violet,
                modifier = Modifier.size(64.dp))
        }
    }
}

@Composable
private fun useRotation(playing: Boolean, periodMs: Float = 26000f): Float {
    var rotation by remember { mutableStateOf(0f) }
    LaunchedEffect(playing) {
        if (playing) {
            var last = withFrameMillis { it }
            while (true) {
                val now = withFrameMillis { it }
                rotation = (rotation + (now - last) * 360f / periodMs) % 360f
                last = now
            }
        }
    }
    return rotation
}

@Composable
fun PlayerArtwork(styleId: String, song: Song, playing: Boolean,
                  defOverride: StyleDef? = null) {
    val def = defOverride ?: styleDef(styleId, PlayerStyles)
    val scale by animateFloatAsState(if (playing) 1f else 0.94f,
        spring(dampingRatio = 0.55f, stiffness = 260f), label = "art-scale")
    val rotation = useRotation(playing)
    Box(Modifier.fillMaxSize().padding(top = 8.dp, bottom = 20.dp),
        contentAlignment = Alignment.Center) {
        AnimatedContent(targetState = styleId + song.id, label = "artwork",
            transitionSpec = {
                (fadeIn(tween(420)) + scaleIn(
                    tween(520, easing = FastOutSlowInEasing), initialScale = 0.84f))
                    .togetherWith(fadeOut(tween(240)) + scaleOut(
                        tween(340, easing = FastOutSlowInEasing), targetScale = 1.08f))
            }) {
            when (styleId) {
                "spotify" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth(0.92f).aspectRatio(1f)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .shadow(28.dp, RoundedCornerShape(10.dp), clip = false)) {
                        CoverImage(song, Modifier.fillMaxSize(), 10)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { i ->
                            val t = rememberInfiniteTransition(label = "eq-$i")
                            val h by t.animateFloat(0.3f, 1f, infiniteRepeatable(
                                tween(380 + i * 140, easing = FastOutSlowInEasing),
                                RepeatMode.Reverse), label = "eqh-$i")
                            Box(Modifier.width(5.dp).height((22 * h).dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (playing) def.accent else Muted))
                        }
                    }
                }
                "ytmusic" -> Box(Modifier.fillMaxWidth(0.94f).aspectRatio(1f)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .shadow(30.dp, RoundedCornerShape(20.dp), clip = false)
                    .border(2.dp, def.accent.copy(alpha = 0.55f),
                        RoundedCornerShape(20.dp))) {
                    CoverImage(song, Modifier.fillMaxSize(), 20)
                    Box(Modifier.align(Alignment.BottomStart).padding(14.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text("Musica", color = Color.White, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
                "apple" -> Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .shadow(36.dp, RoundedCornerShape(30.dp), clip = false)
                    .border(1.dp, Color.White.copy(alpha = 0.35f),
                        RoundedCornerShape(30.dp))) {
                    CoverImage(song, Modifier.fillMaxSize(), 30)
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(30.dp))
                        .background(Brush.verticalGradient(listOf(
                            Color.White.copy(alpha = 0.16f), Color.Transparent,
                            Color.Black.copy(alpha = 0.18f)))))
                }
                "vinyl" -> Box(Modifier.fillMaxWidth(0.88f).aspectRatio(1f)
                    .graphicsLayer {
                        rotationZ = rotation; scaleX = scale; scaleY = scale }
                    .clip(CircleShape).background(Color(0xFF0A0A0A))
                    .border(3.dp, Color(0xFF2A2A2A), CircleShape),
                    contentAlignment = Alignment.Center) {
                    listOf(0.92f, 0.78f, 0.64f).forEach { f ->
                        Box(Modifier.fillMaxSize(f).clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape))
                    }
                    Box(Modifier.fillMaxSize(0.46f).clip(CircleShape)) {
                        CoverImage(song, Modifier.fillMaxSize(), 999)
                    }
                    Box(Modifier.size(18.dp).clip(CircleShape)
                        .background(Bg).border(2.dp, def.accent, CircleShape))
                }
                "canvas" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // capa bem visivel na frente do canvas (nunca some)
                    Box(Modifier.size(184.dp)
                        .graphicsLayer {
                            rotationZ = rotation; scaleX = scale; scaleY = scale }
                        .shadow(30.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .border(3.dp, Brush.sweepGradient(
                            listOf(def.accent, def.accent2, def.accent)), CircleShape)) {
                        CoverImage(song, Modifier.fillMaxSize(), 999)
                    }
                    Spacer(Modifier.height(12.dp))
                    PlayingBars()
                }
                "dimension" -> Box(Modifier.fillMaxWidth(0.92f).aspectRatio(1f),
                    contentAlignment = Alignment.Center) {
                    val ringRot = useRotation(playing, 14000f)
                    listOf(1f to def.accent, 0.84f to def.accent2, 0.68f to def.accent)
                        .forEachIndexed { i, (f, color) ->
                            Box(Modifier.fillMaxSize(f)
                                .graphicsLayer {
                                    rotationZ = if (i % 2 == 0) ringRot else -ringRot }
                                .clip(CircleShape)
                                .border((5 - i).dp, Brush.sweepGradient(listOf(
                                    color, Color.Transparent, color, Color.Transparent)),
                                    CircleShape))
                        }
                    Box(Modifier.fillMaxSize(0.54f)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(CircleShape)) {
                        CoverImage(song, Modifier.fillMaxSize(), 999)
                    }
                }
                "cassette" -> Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(0.96f)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(
                            Color(0xFF2B2118), Color(0xFF17110C))))
                        .border(2.dp, def.accent.copy(alpha = 0.6f),
                            RoundedCornerShape(18.dp))
                        .padding(16.dp)) {
                    Box(Modifier.fillMaxWidth().height(74.dp)
                        .clip(RoundedCornerShape(12.dp))) {
                        CoverImage(song, Modifier.fillMaxSize(), 12)
                        Box(Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f)))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically) {
                        repeat(2) {
                            Box(Modifier.size(58.dp)
                                .graphicsLayer { rotationZ = rotation * 3f }
                                .clip(CircleShape).background(Color(0xFFF5EFE6))
                                .border(4.dp, Color(0xFF3A2E22), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Settings, null,
                                    tint = Color(0xFF3A2E22),
                                    modifier = Modifier.size(38.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth(0.7f).height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(def.accent.copy(alpha = 0.75f)))
                }
                "minimal" -> Box(Modifier.fillMaxWidth(0.58f).aspectRatio(1f)
                    .graphicsLayer { scaleX = scale; scaleY = scale }) {
                    CoverImage(song, Modifier.fillMaxSize(), 6)
                }
                else -> { // aurora: disco da capa girando com brilho
                    val glow = rememberInfiniteTransition(label = "disc-glow")
                    val glowAlpha by glow.animateFloat(0.25f, 0.55f,
                        infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing),
                            RepeatMode.Reverse), label = "glow")
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxWidth(0.80f).aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = scale * 1.07f; scaleY = scale * 1.07f
                                alpha = if (playing) glowAlpha else 0.15f }
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(
                                def.accent.copy(alpha = 0.55f), Color.Transparent))))
                        Box(Modifier.fillMaxWidth(0.78f).aspectRatio(1f)
                            .graphicsLayer {
                                rotationZ = rotation; scaleX = scale; scaleY = scale }
                            .clip(CircleShape).background(Card2),
                            contentAlignment = Alignment.Center) {
                            CoverImage(song, Modifier.fillMaxSize(), 999)
                            Box(Modifier.size(54.dp).clip(CircleShape)
                                .background(Bg.copy(alpha = 0.88f)),
                                contentAlignment = Alignment.Center) {
                                Box(Modifier.size(16.dp).clip(CircleShape)
                                    .background(def.accent))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StylePickerDialog(title: String, styles: List<StyleDef>, selected: String,
                      onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1230),
        title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            LazyVerticalGrid(columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 460.dp)) {
                itemsIndexed(styles) { i, def ->
                    val sel = def.id == selected
                    val cardScale by animateFloatAsState(if (sel) 1.04f else 1f,
                        spring(dampingRatio = 0.55f, stiffness = 380f),
                        label = "style-card")
                    EnterAnim(i) {
                        Column(Modifier.graphicsLayer {
                                scaleX = cardScale; scaleY = cardScale }
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) Card2 else Card)
                            .border(if (sel) 2.dp else 1.dp,
                                if (sel) def.accent else Card2,
                                RoundedCornerShape(16.dp))
                            .clickable { onPick(def.id) }
                            .padding(12.dp)) {
                            // previa: capa + barra na cor do estilo
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp)
                                    .clip(if (def.id in listOf("vinyl", "canvas",
                                            "dimension", "pill")) CircleShape
                                        else RoundedCornerShape(8.dp))
                                    .background(Brush.linearGradient(
                                        listOf(def.accent, def.accent2))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.MusicNote, null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Box(Modifier.fillMaxWidth(0.85f).height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.85f)))
                                    Spacer(Modifier.height(5.dp))
                                    Box(Modifier.fillMaxWidth(0.55f).height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Muted.copy(alpha = 0.7f)))
                                }
                                Icon(Icons.Filled.PlayArrow, null, tint = def.accent)
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.fillMaxWidth().height(4.dp)
                                .clip(RoundedCornerShape(2.dp)).background(Card2)) {
                                Box(Modifier.fillMaxWidth(0.45f).fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Brush.horizontalGradient(
                                        listOf(def.accent, def.accent2))))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(def.name, color = Color.White, fontSize = 13.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text(def.desc, color = Muted, fontSize = 11.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (sel) Text("Usando agora", color = def.accent2,
                                fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = Violet) }
        })
}

// ---------- Mini player (barrinha enquanto escolhe musica) ----------
@Composable
private fun MiniProgress(accent: Color, accent2: Color) {
    var pos by remember { mutableStateOf(0L) }
    var dur by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            pos = PlayerController.position(); dur = PlayerController.duration()
            delay(600)
        }
    }
    val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val animFrac by animateFloatAsState(frac, tween(500), label = "mini-prog")
    Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.14f))) {
        Box(Modifier.fillMaxWidth(animFrac).fillMaxHeight()
            .background(Brush.horizontalGradient(listOf(accent, accent2))))
    }
}

@Composable
private fun MiniControls(accent: Color, compact: Boolean = false) {
    if (!compact) IconButton(onClick = { PlayerController.prev() }) {
        Icon(Icons.Filled.SkipPrevious, "anterior", tint = Color.White)
    }
    IconButton(onClick = { PlayerController.toggle() }) {
        AnimatedContent(targetState = PlayerController.playing, label = "mini-play",
            transitionSpec = {
                (fadeIn(tween(160)) + scaleIn(
                    spring(dampingRatio = 0.5f, stiffness = 500f), initialScale = 0.55f))
                    .togetherWith(fadeOut(tween(120)) +
                        scaleOut(tween(120), targetScale = 0.55f))
            }) { playing ->
            if (PlayerController.buffering)
                CircularProgressIndicator(color = accent, modifier = Modifier.size(24.dp))
            else Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                "tocar/pausar", tint = Color.White)
        }
    }
    IconButton(onClick = { PlayerController.next() }) {
        Icon(Icons.Filled.SkipNext, "proxima", tint = Color.White)
    }
}

@Composable
private fun MiniTitles(song: Song, accent: Color) {
    AnimatedContent(targetState = song.id, label = "mini-title",
        transitionSpec = {
            (fadeIn(tween(240)) + slideInVertically(tween(300)) { it / 2 })
                .togetherWith(fadeOut(tween(150)) +
                    slideOutVertically(tween(200)) { -it / 2 })
        }) {
        Column {
            Text(song.title, color = Color.White, fontSize = 14.sp,
                fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            // nome do artista abre a pagina dele, sem abrir o player
            val openArtist = LocalOpenArtist.current
            Text(artistNameOf(song), color = Muted, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = openArtist != null) {
                        openArtist?.invoke(artistRefOf(song)) }
                    .padding(vertical = 2.dp))
        }
    }
}

@Composable
fun MiniPlayer(store: Store, onOpen: () -> Unit) {
    val s = PlayerController.current ?: return
    val styleId = store.miniStyle()
    val def = styleDef(styleId, MiniStyles)
    val rotation = useRotation(PlayerController.playing, 9000f)
    val pulse = rememberInfiniteTransition(label = "mini-pulse")
    val pulseScale by pulse.animateFloat(1f,
        if (PlayerController.playing) 1.06f else 1f,
        infiniteRepeatable(tween(650, easing = FastOutSlowInEasing),
            RepeatMode.Reverse), label = "mini-scale")

    when (styleId) {
        "pill" -> Box(Modifier.fillMaxWidth().padding(horizontal = 60.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center) {
            Surface(color = Card2, shadowElevation = 12.dp,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.clickable { onOpen() }) {
                Row(Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).graphicsLayer { rotationZ = rotation }
                        .clip(CircleShape)) { CoverImage(s, Modifier.fillMaxSize(), 999) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.widthIn(max = 130.dp)) { MiniTitles(s, def.accent) }
                    MiniControls(def.accent, compact = true)
                }
            }
        }
        "minimal" -> Column(Modifier.fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.35f)).clickable { onOpen() }) {
            MiniProgress(def.accent, def.accent2)
            Row(Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                MiniControls(def.accent, compact = true)
            }
        }
        "ytmusic" -> Column(Modifier.fillMaxWidth()
            .background(Color(0xFF212121)).clickable { onOpen() }) {
            MiniProgress(def.accent, def.accent2)
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CoverImage(s, Modifier.size(46.dp), 6)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                AnimatedVisibility(visible = PlayerController.playing,
                    enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
                    PlayingBars()
                }
                MiniControls(def.accent)
            }
        }
        "spotify" -> Surface(color = Color(0xFF121212), shadowElevation = 10.dp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp)).clickable { onOpen() }) {
            Column {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoverImage(s, Modifier.size(48.dp), 6)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                    val fav = store.isFavorite(s.id)
                    Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "favorito", tint = if (fav) def.accent else Muted,
                        modifier = Modifier.size(22.dp))
                    MiniControls(def.accent)
                }
                MiniProgress(def.accent, def.accent2)
            }
        }
        "apple" -> Surface(color = Color.White.copy(alpha = 0.14f),
            shadowElevation = 14.dp, shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                .clickable { onOpen() }) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.graphicsLayer {
                    scaleX = pulseScale; scaleY = pulseScale }) {
                    CoverImage(s, Modifier.size(48.dp), 14)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                MiniControls(def.accent)
            }
        }
        "vinyl" -> Surface(color = Color(0xFF17110C), shadowElevation = 10.dp,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                .border(1.dp, def.accent.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .clickable { onOpen() }) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).graphicsLayer { rotationZ = rotation }
                    .clip(CircleShape).background(Color.Black)
                    .border(2.dp, Color(0xFF333333), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(34.dp).clip(CircleShape)) {
                        CoverImage(s, Modifier.fillMaxSize(), 999)
                    }
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Bg))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                MiniControls(def.accent)
            }
        }
        "dimension" -> Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(def.accent, def.accent2)))
            .padding(2.dp).clickable { onOpen() }) {
            Surface(color = Color(0xFF140B26), shape = RoundedCornerShape(18.dp)) {
                Column {
                    Row(Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp)
                            .graphicsLayer { rotationZ = rotation }
                            .clip(CircleShape)
                            .border(2.dp, Brush.sweepGradient(listOf(
                                def.accent, def.accent2, def.accent)), CircleShape)) {
                            CoverImage(s, Modifier.fillMaxSize(), 999)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                        AnimatedVisibility(visible = PlayerController.playing,
                            enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
                            PlayingBars()
                        }
                        MiniControls(def.accent)
                    }
                    MiniProgress(def.accent, def.accent2)
                }
            }
        }
        else -> Surface(color = Card2, shadowElevation = 10.dp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp)).clickable { onOpen() }) {
            Column {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.graphicsLayer {
                        scaleX = pulseScale; scaleY = pulseScale }) {
                        CoverImage(s, Modifier.size(48.dp), 10)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { MiniTitles(s, def.accent) }
                    AnimatedVisibility(visible = PlayerController.playing,
                        enter = fadeIn(tween(200)) +
                            scaleIn(tween(260), initialScale = 0.7f),
                        exit = fadeOut(tween(150))) { PlayingBars() }
                    MiniControls(def.accent)
                }
                MiniProgress(def.accent, def.accent2)
            }
        }
    }
}

// Opcoes do player: timer de sono, velocidade, equalizador,
// pular silencio, compartilhar.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerOptionsDialog(store: Store, song: Song, say: (String) -> Unit,
                        onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color(0xFF1B1230),
        title = { Text("Opcoes do player", color = Color.White,
            fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp)
                .let { it }) {
                Text("Timer de sono", color = Color.White, fontWeight = FontWeight.Bold)
                Row(Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 60).forEach { min ->
                        FilterChip(
                            selected = PlayerController.sleepMinutes == min,
                            onClick = {
                                PlayerController.setSleepTimer(min)
                                say(if (min == 0) "Timer desligado"
                                    else "Para de tocar em $min min")
                            },
                            label = { Text(if (min == 0) "Off" else "${min}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Violet2,
                                selectedLabelColor = Color.White,
                                containerColor = Card, labelColor = Muted))
                    }
                }
                Text("Velocidade", color = Color.White, fontWeight = FontWeight.Bold)
                Row(Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                        FilterChip(selected = PlayerController.speed == v,
                            onClick = { PlayerController.applySpeed(v)
                                say("Velocidade ${v}x") },
                            label = { Text("${v}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Violet2,
                                selectedLabelColor = Color.White,
                                containerColor = Card, labelColor = Muted))
                    }
                }
                Text("Equalizador", color = Color.White, fontWeight = FontWeight.Bold)
                Row(Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("normal" to "Normal", "grave" to "Grave",
                        "festa" to "Festa").forEach { (id, label) ->
                        FilterChip(selected = PlayerController.eqPreset == id,
                            onClick = { PlayerController.applyEqPreset(id)
                                say("Equalizador: $label") },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Violet2,
                                selectedLabelColor = Color.White,
                                containerColor = Card, labelColor = Muted))
                    }
                }
                Row(Modifier.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("agudo" to "Agudo", "voz" to "Voz",
                        "suave" to "Suave").forEach { (id, label) ->
                        FilterChip(selected = PlayerController.eqPreset == id,
                            onClick = { PlayerController.applyEqPreset(id)
                                say("Equalizador: $label") },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Violet2,
                                selectedLabelColor = Color.White,
                                containerColor = Card, labelColor = Muted))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pular silencio", color = Color.White,
                            fontWeight = FontWeight.Bold)
                        Text("Corta os trechos mudos da musica",
                            color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = PlayerController.skipSilence,
                        onCheckedChange = { PlayerController.applySkipSilence(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Violet2))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        val send = android.content.Intent(
                            android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT,
                                song.title + " — " + song.artist +
                                    "\nhttps://music.youtube.com/watch?v=" + song.id)
                        }
                        ctx.startActivity(android.content.Intent
                            .createChooser(send, "Compartilhar musica"))
                    }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.Share, null, tint = Color.White,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compartilhar", color = Color.White)
                    }
                    OutlinedButton(onClick = {
                        PlayerController.playList(ctx, listOf(song), 0, radio = true)
                        say("Radio desta musica"); onDismiss()
                    }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.Radio, null, tint = Color.White,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Radio", color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar", color = Violet) }
        })
}
