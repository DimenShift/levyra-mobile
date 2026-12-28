package com.dimension.levyra.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val Bg = Color(0xFF0B0614)
val Card = Color(0xFF1B1230)
val Card2 = Color(0xFF251847)
val Violet = Color(0xFF8B5CF6)
val Violet2 = Color(0xFF7C3AED)
val Green = Color(0xFF4ADE80)
val Muted = Color(0xFFB8AED6)

// Abrir a pagina do artista de qualquer lugar (player, mini player,
// linhas, cards, busca, biblioteca) sem passar callback por tudo.
// Tocar no nome do artista abre a pagina dele — nunca pula a musica.
data class ArtistRef(val browseId: String, val name: String, val thumb: String = "")
val LocalOpenArtist = compositionLocalOf<((ArtistRef) -> Unit)?> { null }
val LocalOpenCollection = compositionLocalOf<((LibItem) -> Unit)?> { null }

// Nome do artista limpo (a ponte as vezes manda "Artista, Titulo")
fun artistNameOf(s: Song): String =
    s.artist.substringBefore(",").trim().ifEmpty { s.artist }
fun artistRefOf(s: Song): ArtistRef =
    ArtistRef(s.artistId, artistNameOf(s), s.thumb)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        val store = Store(this)
        handleWidgetIntent(intent, store)
        PlayerController.ensure(this)
        setContent { LevyraTheme { SplashAnimada { App(store) } } }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent, Store(this))
    }
    private fun handleWidgetIntent(intent: Intent?, store: Store) {
        if (intent == null) return
        if (intent.hasExtra("tab")) {
            store.putString("pendingTab", intent.getIntExtra("tab", 0).toString())
            store.putString("pendingPlayer",
                if (intent.getBooleanExtra("openPlayer", false)) "1" else "0")
            intent.removeExtra("tab"); intent.removeExtra("openPlayer")
        }
    }
    override fun onResume() {
        super.onResume()
        // Voltou pro app: garante player vivo/restaurado (posicao e fila).
        PlayerController.ensure(this)
    }
    override fun onPause() {
        PlayerController.saveState()
        super.onPause()
    }
}

@Composable
fun SplashAnimada(content: @Composable () -> Unit) {
    var mostrar by remember { mutableStateOf(true) }
    val escala = remember { Animatable(0.6f) }
    val alfa = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alfa.animateTo(1f, tween(350))
        escala.animateTo(1.08f, spring(dampingRatio = 0.45f, stiffness = 120f))
        escala.animateTo(1f, tween(220))
        delay(650)
        alfa.animateTo(0f, tween(380))
        mostrar = false
    }
    Box(Modifier.fillMaxSize()) {
        content()
        if (mostrar) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFF1B1E4B), Color(0xFF0D0A2E)))
                ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.splash_logo),
                        contentDescription = "Levyra",
                        modifier = Modifier.size(170.dp).graphicsLayer {
                            scaleX = escala.value; scaleY = escala.value; alpha = alfa.value
                        }
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "Levyra",
                        color = Color.White.copy(alpha = alfa.value),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun LevyraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet, background = Bg, surface = Card,
            onBackground = Color.White, onSurface = Color.White,
            onPrimary = Color.White, secondary = Green),
        content = content)
}

fun fmtMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun EnterAnim(index: Int = 0, content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 14) * 38).toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(320, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 3 } +
            scaleIn(tween(380, easing = FastOutSlowInEasing), initialScale = 0.96f),
        exit = fadeOut(tween(160))
    ) { content() }
}

@Composable
fun PlayingBars() {
    val transition = rememberInfiniteTransition(label = "playing-bars")
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom, modifier = Modifier.height(16.dp)) {
        listOf(420, 560, 360).forEachIndexed { i, duration ->
            val h by transition.animateFloat(
                initialValue = 0.35f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(duration, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bar-$i")
            Box(Modifier.width(3.dp).fillMaxHeight(h)
                .clip(RoundedCornerShape(2.dp)).background(Green))
        }
    }
}

@Composable
fun App(store: Store) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(
        store.getString("pendingTab", "0").toIntOrNull()?.coerceIn(0, 4) ?: 0) }
    var toast by remember { mutableStateOf<String?>(null) }
    var showPlayer by remember { mutableStateOf(
        store.getString("pendingPlayer") == "1") }
    LaunchedEffect(Unit) {
        store.remove("pendingTab"); store.remove("pendingPlayer")
        // fonte editavel dos anuncios Dimension (manifesto remoto)
        try { Ads.refreshManifest(store) } catch (e: Exception) { /* embutidos */ }
    }
    var profileTick by remember { mutableStateOf(0) }
    var partyCode by remember { mutableStateOf(store.getString("partyCode")) }
    // pilha de paginas: artista e album/playlist por cima das abas
    var artistStack by remember { mutableStateOf<List<ArtistRef>>(emptyList()) }
    var collection by remember { mutableStateOf<LibItem?>(null) }
    fun openArtist(ref: ArtistRef) {
        showPlayer = false
        if (artistStack.lastOrNull()?.browseId != ref.browseId ||
            ref.browseId.isEmpty())
            artistStack = artistStack + ref
    }
    fun openCollection(item: LibItem) { showPlayer = false; collection = item }

    fun say(msg: String) { toast = msg }
    LaunchedEffect(toast) { if (toast != null) { delay(3200); toast = null } }
    // sync ao abrir, se tiver conta Dimension
    LaunchedEffect(Unit) {
        if (store.dimSession() != null) {
            try { Dimension.sync(store); profileTick++ } catch (e: Exception) { /* offline */ }
        }
    }

    CompositionLocalProvider(
        LocalOpenArtist provides { ref: ArtistRef -> openArtist(ref) },
        LocalOpenCollection provides { item: LibItem -> openCollection(item) }) {
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF1E0A3C), Bg, Bg)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        (fadeIn(tween(260)) + slideInHorizontally(
                            tween(340, easing = FastOutSlowInEasing)) { dir * it / 5 })
                            .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(
                                tween(260, easing = FastOutSlowInEasing)) { -dir * it / 7 })
                    }, label = "tab-transition") { currentTab ->
                    when (currentTab) {
                        0 -> HomeScreen(store, profileTick, ::say, { tab = it }, { showPlayer = true })
                        1 -> SearchScreen(store, partyCode, profileTick, ::say)
                        2 -> LibraryScreen(store, profileTick, ::say)
                        3 -> PartyScreen(store, partyCode, { partyCode = it
                            store.putString("partyCode", it) }, ::say)
                        else -> AccountScreen(store, { profileTick++ }, ::say)
                    }
                }
            }
            AnimatedVisibility(
                visible = PlayerController.current != null && !showPlayer,
                enter = fadeIn(tween(280)) + slideInVertically(
                    tween(380, easing = FastOutSlowInEasing)) { it } +
                    scaleIn(tween(380), initialScale = 0.94f),
                exit = fadeOut(tween(180)) + slideOutVertically(tween(240)) { it }) {
                MiniPlayer(store, onOpen = { showPlayer = true })
            }
            NavigationBar(containerColor = Color(0xFF140B26),
                windowInsets = NavigationBarDefaults.windowInsets) {
                val tabs = listOf(
                    Triple(Icons.Filled.Home, "Inicio", 0),
                    Triple(Icons.Filled.Search, "Buscar", 1),
                    Triple(Icons.Filled.LibraryMusic, "Biblioteca", 2),
                    Triple(Icons.Filled.Celebration, "Festa", 3),
                    Triple(Icons.Filled.AccountCircle, "Conta", 4))
                tabs.forEach { (icon, label, i) ->
                    val iconScale by animateFloatAsState(
                        if (tab == i) 1.18f else 1f,
                        spring(dampingRatio = 0.55f, stiffness = 420f), label = "nav-icon")
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, label, Modifier.graphicsLayer {
                            scaleX = iconScale; scaleY = iconScale }) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White, selectedTextColor = Color.White,
                            indicatorColor = Violet2, unselectedIconColor = Muted,
                            unselectedTextColor = Muted))
                }
            }
        }
        AnimatedVisibility(
            visible = artistStack.isNotEmpty(),
            enter = fadeIn(tween(240)) + slideInHorizontally(
                tween(380, easing = FastOutSlowInEasing)) { it / 3 },
            exit = fadeOut(tween(200)) + slideOutHorizontally(
                tween(300, easing = FastOutSlowInEasing)) { it / 3 }) {
            artistStack.lastOrNull()?.let { ref ->
                key(ref.browseId + ref.name) {
                    ArtistScreen(store, ref,
                        onBack = { artistStack = artistStack.dropLast(1) },
                        onOpenPlayer = { showPlayer = true }, say = ::say)
                }
            }
        }
        AnimatedVisibility(
            visible = collection != null,
            enter = fadeIn(tween(240)) + slideInHorizontally(
                tween(380, easing = FastOutSlowInEasing)) { it / 3 },
            exit = fadeOut(tween(200)) + slideOutHorizontally(
                tween(300, easing = FastOutSlowInEasing)) { it / 3 }) {
            collection?.let { item ->
                key(item.browseId + item.playlistId + item.title) {
                    CollectionScreen(store, item,
                        onBack = { collection = null },
                        onOpenPlayer = { showPlayer = true }, say = ::say)
                }
            }
        }
        AnimatedVisibility(
            visible = showPlayer,
            enter = fadeIn(tween(260)) + slideInVertically(
                tween(460, easing = FastOutSlowInEasing)) { it } +
                scaleIn(tween(460, easing = FastOutSlowInEasing), initialScale = 0.96f),
            exit = fadeOut(tween(220)) + slideOutVertically(
                tween(360, easing = FastOutSlowInEasing)) { it }) {
            PlayerScreen(store, onClose = { showPlayer = false }, say = ::say)
        }
        AdOverlay(store, ::say)
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(tween(220)) + slideInVertically(
                tween(320, easing = FastOutSlowInEasing)) { it / 2 } +
                scaleIn(tween(320), initialScale = 0.9f),
            exit = fadeOut(tween(200)) + slideOutVertically(tween(240)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 150.dp)) {
            Surface(shape = RoundedCornerShape(16.dp), color = Card2,
                shadowElevation = 8.dp) {
                Text(toast ?: "", Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    color = Color.White, fontSize = 14.sp)
            }
        }
    }
    }
}

@Composable
fun Header(title: String, sub: String) {
    EnterAnim {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) {
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(sub, fontSize = 13.sp, color = Muted)
        }
    }
}

@Composable
fun Thumb(url: String, size: Int = 52, round: Int = 10) {
    if (url.isNotEmpty()) {
        AsyncImage(url, null, Modifier.size(size.dp).clip(RoundedCornerShape(round.dp)),
            contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size.dp).clip(RoundedCornerShape(round.dp)).background(Card2),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.MusicNote, null, tint = Violet)
        }
    }
}

@Composable
fun SongRow(store: Store, s: Song, onPlay: () -> Unit, say: (String) -> Unit,
            partyCode: String = "", trailing: (@Composable () -> Unit)? = null,
            animIndex: Int = 0) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var favTick by remember { mutableStateOf(0) }
    var downloading by remember { mutableStateOf<Int?>(null) }
    var showPlaylists by remember { mutableStateOf(false) }
    val isCurrent = PlayerController.current?.id == s.id
    val titleColor by animateColorAsState(
        if (isCurrent) Green else Color.White, tween(300), label = "song-title")
    val thumbScale by animateFloatAsState(
        if (isCurrent && PlayerController.playing) 1.07f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 300f), label = "song-thumb")
    EnterAnim(animIndex) {
    Row(Modifier.fillMaxWidth().clickable { onPlay() }
        .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }) {
            Thumb(s.thumb)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, color = titleColor,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            // nome do artista abre a pagina dele (nao toca/pula a musica)
            val openArtist = LocalOpenArtist.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(artistNameOf(s), color = Muted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = openArtist != null) {
                            openArtist?.invoke(artistRefOf(s)) }
                        .padding(vertical = 2.dp))
                if (s.duration.isNotEmpty())
                    Text("  ·  " + s.duration, color = Muted, maxLines = 1,
                        fontSize = 13.sp)
            }
        }
        AnimatedVisibility(visible = isCurrent && PlayerController.playing,
            enter = fadeIn(tween(220)) + scaleIn(tween(280), initialScale = 0.7f),
            exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.7f)) {
            PlayingBars()
        }
        if (downloading != null) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                if ((downloading ?: 0) <= 0)
                    CircularProgressIndicator(color = Violet, modifier = Modifier.size(18.dp))
                else {
                    CircularProgressIndicator(
                        progress = { (downloading ?: 0) / 100f }, color = Violet,
                        modifier = Modifier.size(22.dp))
                    Text("${downloading}%", color = Color.White, fontSize = 7.sp)
                }
            }
        } else if (store.isDownloaded(s.id))
            Icon(Icons.Filled.DownloadDone, "baixada", tint = Green, modifier = Modifier.size(18.dp))
        if (trailing != null) trailing()
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, "opcoes", tint = Muted)
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                val fav = remember(favTick) { store.isFavorite(s.id) }
                DropdownMenuItem(
                    text = { Text(if (fav) "Tirar dos favoritos" else "Favoritar") },
                    leadingIcon = { Icon(if (fav) Icons.Filled.Favorite
                        else Icons.Filled.FavoriteBorder, null) },
                    onClick = { menu = false
                        val now = store.toggleFavorite(s); favTick++
                        say(if (now) "Favoritada" else "Saiu dos favoritos")
                        scope.launch { try { Dimension.sync(store) } catch (e: Exception) {} }
                    })
                DropdownMenuItem(text = { Text("Tocar a seguir") },
                    leadingIcon = { Icon(Icons.Filled.QueueMusic, null) },
                    onClick = { menu = false; PlayerController.playNext(s); say("Vai tocar a seguir") })
                DropdownMenuItem(text = { Text("Adicionar a fila") },
                    leadingIcon = { Icon(Icons.Filled.PlaylistAdd, null) },
                    onClick = { menu = false; PlayerController.addToQueue(s); say("Entrou na fila") })
                DropdownMenuItem(text = { Text("Adicionar a playlist") },
                    leadingIcon = { Icon(Icons.Filled.PlaylistAddCheck, null) },
                    onClick = { menu = false; showPlaylists = true })
                DropdownMenuItem(text = { Text("Compartilhar") },
                    leadingIcon = { Icon(Icons.Filled.Share, null) },
                    onClick = { menu = false
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT,
                                s.title + " — " + s.artist +
                                    "\nhttps://music.youtube.com/watch?v=" + s.id)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Compartilhar musica"))
                    })
                DropdownMenuItem(text = { Text("Radio desta musica") },
                    leadingIcon = { Icon(Icons.Filled.Radio, null) },
                    onClick = { menu = false
                        PlayerController.playList(ctx, listOf(s), 0, radio = true)
                        say("Radio ligada") })
                if (partyCode.isNotEmpty()) {
                    DropdownMenuItem(text = { Text("Pedir na festa da TV") },
                        leadingIcon = { Icon(Icons.Filled.Celebration, null) },
                        onClick = { menu = false; scope.launch {
                            try {
                                val pr = store.activeProfile()
                                Api.partyPush(partyCode, s, pr.name, pr.color)
                                say("Pedido enviado pra TV")
                            } catch (e: Exception) { say(e.message ?: "festa falhou") }
                        } })
                }
                if (!store.isDownloaded(s.id)) {
                    DropdownMenuItem(text = { Text("Baixar pra ouvir offline") },
                        leadingIcon = { Icon(Icons.Filled.Download, null) },
                        onClick = { menu = false; scope.launch {
                            downloading = 0
                            try {
                                Api.downloadTo(store, s, store.downloadFile(s.id)) {
                                    downloading = it }
                                store.addDownloadMeta(s); say("Baixada, ja da pra ouvir offline")
                            } catch (e: Exception) { say(e.message ?: "download falhou") }
                            downloading = null
                        } })
                }
            }
        }
    }
    }
    if (showPlaylists) {
        var newName by remember { mutableStateOf("") }
        var plTick by remember { mutableStateOf(0) }
        val pls = remember(plTick) { store.localPlaylists() }
        AlertDialog(onDismissRequest = { showPlaylists = false },
            containerColor = Color(0xFF1B1230),
            title = { Text("Adicionar a playlist", color = Color.White,
                fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    if (pls.isEmpty()) Text("Nenhuma playlist ainda. Cria a primeira:",
                        color = Muted, fontSize = 13.sp)
                    pls.forEach { pl ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable {
                                store.addToPlaylist(pl.id, s)
                                showPlaylists = false
                                say("Entrou em " + pl.name)
                            }.padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.QueueMusic, null, tint = Violet)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pl.name, color = Color.White, fontSize = 15.sp)
                                Text("${pl.songs.size} musicas", color = Muted,
                                    fontSize = 12.sp)
                            }
                            if (pl.songs.any { it.id == s.id })
                                Icon(Icons.Filled.Check, "ja esta", tint = Green)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("Nova playlist", color = Muted) },
                            singleLine = true, shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Violet,
                                unfocusedBorderColor = Card2,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White),
                            modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            if (newName.isBlank()) return@Button
                            store.createPlaylist(newName, s)
                            showPlaylists = false
                            say("Playlist criada com a musica")
                        }, colors = ButtonDefaults.buttonColors(
                            containerColor = Violet2),
                            shape = RoundedCornerShape(12.dp)) { Text("Criar") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylists = false }) {
                    Text("Fechar", color = Violet) }
            })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(store: Store, profileTick: Int, say: (String) -> Unit,
               onGoTab: (Int) -> Unit = {}, onOpenPlayer: () -> Unit = {}) {
    val ctx = LocalContext.current
    val pr = store.activeProfile()
    // Regra da home: so o que a pessoa logada gosta, por perfil.
    // Fontes independentes: conta Dimension/aparelho deste perfil
    // (favoritos, historico, playlists, top) e YouTube conectado
    // deste perfil (home-auth). Nada generico, nada de outro perfil:
    // trocar de perfil limpa e recarrega tudo daqui.
    val history = remember(pr.id, profileTick) { store.history() }
    val favorites = remember(pr.id, profileTick) { store.favorites() }
    val downloads = remember(pr.id, profileTick) { store.downloads() }
    val top = remember(pr.id, profileTick) { store.topSongs(10) }
    val playlists = remember(pr.id, profileTick) { store.localPlaylists() }
    val ytConnected = remember(pr.id, profileTick) { store.ytAuth() != null }
    var ytShelves by remember(pr.id) {
        mutableStateOf<List<HomeShelf>>(emptyList()) }
    var ytLoading by remember(pr.id) { mutableStateOf(false) }
    var ytError by remember(pr.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(pr.id, profileTick) {
        val won = Dimen.checkAchievements(store)
        if (won.isNotEmpty()) say("Conquista Dimen: " + won.first())
        ytShelves = emptyList(); ytError = null
        if (store.ytAuth() != null) {
            ytLoading = true
            try { ytShelves = Api.homeAuth(store) }
            catch (e: Exception) {
                ytError = if (e is ApiException && e.status == 401)
                    "Sessao do YouTube caiu — entra de novo em Conta"
                    else e.message
            }
            ytLoading = false
        }
    }
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        in 18..23 -> "Boa noite"
        else -> "Madrugada de musica"
    }
    // Mix do dia: deterministico por data e perfil, so com musicas
    // que este perfil ja favoritou/ouviu/baixou/colocou em playlist
    val daySeed = java.util.Calendar.getInstance().let {
        it.get(java.util.Calendar.YEAR) * 1000 + it.get(java.util.Calendar.DAY_OF_YEAR) }
    val allKnown = (favorites + history + top.map { it.first } + downloads +
        playlists.flatMap { it.songs }).distinctBy { it.id }
    val dailyMix = remember(pr.id, allKnown.size, daySeed) {
        allKnown.shuffled(kotlin.random.Random(
            daySeed.toLong() + pr.id.hashCode())).take(25) }
    val quickPicks = (history + favorites).distinctBy { it.id }.take(8)
    val artists = allKnown.groupBy { artistNameOf(it) }
        .entries.filter { it.key.isNotEmpty() }
        .sortedByDescending { it.value.size }.take(10)
    val openArtist = LocalOpenArtist.current
    val openCollection = LocalOpenCollection.current
    val hasPersonal = allKnown.isNotEmpty() || playlists.isNotEmpty()

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            EnterAnim {
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(CircleShape)
                        .background(Color(android.graphics.Color.parseColor(pr.color))),
                        contentAlignment = Alignment.Center) {
                        Text(pr.name.take(1).uppercase(), color = Color.White,
                            fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        GlowingName(store, "$greeting, ${pr.name}" +
                            if (Skins.founderBadge(store)) " ★" else "", 24)
                        Text("So o que tu gosta, ${pr.name}", fontSize = 13.sp, color = Muted)
                    }
                    DimenChip(store) { onGoTab(4) }
                    IconButton(onClick = { onGoTab(1) }) {
                        Icon(Icons.Filled.Search, "buscar", tint = Color.White)
                    }
                    IconButton(onClick = { onGoTab(4) }) {
                        Icon(Icons.Filled.Settings, "conta", tint = Color.White)
                    }
                }
            }
        }
        // continuar ouvindo / tocando agora
        PlayerController.current?.let { cur ->
            item {
                EnterAnim(1) {
                    Surface(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(22.dp)).clickable { onOpenPlayer() },
                        shape = RoundedCornerShape(22.dp), color = Card2) {
                        Row(Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            CoverImage(cur, Modifier.size(64.dp), 14)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (PlayerController.playing) "Tocando agora"
                                    else "Continuar ouvindo", color = Green,
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(cur.title, color = Color.White, fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text(artistNameOf(cur), color = Muted,
                                    fontSize = 13.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            openArtist?.invoke(artistRefOf(cur)) }
                                        .padding(vertical = 2.dp))
                            }
                            if (PlayerController.playing) PlayingBars()
                            IconButton(onClick = { PlayerController.toggle() }) {
                                Icon(if (PlayerController.playing) Icons.Filled.Pause
                                    else Icons.Filled.PlayArrow, "tocar/pausar",
                                    tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                }
            }
        }
        // atalhos rapidos em grade 2x4 (estilo Spotify)
        if (quickPicks.isNotEmpty()) {
            item { SectionTitle("Atalhos rapidos") }
            item {
                Column(Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickPicks.chunked(2).forEachIndexed { rowIdx, pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEachIndexed { colIdx, s ->
                                val idx = rowIdx * 2 + colIdx
                                EnterAnim(idx) {
                                    Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                        .background(Card2)
                                        .clickable {
                                            PlayerController.playList(ctx, quickPicks, idx) }
                                        .padding(end = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        CoverImage(s, Modifier.size(52.dp), 0)
                                        Spacer(Modifier.width(10.dp))
                                        Text(s.title, color = Color.White, fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        // cards grandes: mix do dia, favoritos, festa, downloads
        item { SectionTitle("Feito pra ti") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item { EnterAnim(0) {
                    MixCard("Mix do dia", "Mistura nova todo dia",
                        listOf(Violet2, Color(0xFFEC4899)),
                        dailyMix.firstOrNull()?.thumb ?: "") {
                        if (dailyMix.isNotEmpty())
                            PlayerController.playList(ctx, dailyMix, 0)
                        else say("Ouve umas musicas primeiro")
                    } } }
                item { EnterAnim(1) {
                    MixCard("Teus favoritos", "${favorites.size} musicas",
                        listOf(Color(0xFFDB2777), Violet2),
                        favorites.firstOrNull()?.thumb ?: "") {
                        if (favorites.isNotEmpty())
                            PlayerController.playList(ctx, favorites, 0)
                        else say("Nenhum favorito ainda")
                    } } }
                item { EnterAnim(2) {
                    MixCard("Mais tocadas", "${store.totalPlays()} plays no total",
                        listOf(Color(0xFF0284C7), Green),
                        top.firstOrNull()?.first?.thumb ?: "") {
                        if (top.isNotEmpty())
                            PlayerController.playList(ctx, top.map { it.first }, 0)
                        else say("Toca uma musica pra comecar a contar")
                    } } }
                item { EnterAnim(3) {
                    MixCard("Festa na TV", "Pede musica pelo celular",
                        listOf(Color(0xFFD97706), Color(0xFFEF4444)), "") {
                        onGoTab(3)
                    } } }
                item { EnterAnim(4) {
                    MixCard("Downloads", "${downloads.size} offline",
                        listOf(Color(0xFF059669), Color(0xFF0284C7)),
                        downloads.firstOrNull()?.thumb ?: "") {
                        if (downloads.isNotEmpty())
                            PlayerController.playList(ctx, downloads, 0)
                        else onGoTab(2)
                    } } }
            }
        }
        if (playlists.isNotEmpty()) {
            item { SectionTitle("Tuas playlists") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(playlists) { i, pl ->
                        EnterAnim(i) {
                            Column(Modifier.width(132.dp).clickable {
                                if (pl.songs.isNotEmpty())
                                    PlayerController.playList(ctx, pl.songs, 0)
                                else say("Playlist vazia") }) {
                                Box(Modifier.size(132.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(
                                        listOf(Violet2, Green)))) {
                                    val cover = pl.songs.firstOrNull()?.thumb ?: ""
                                    if (cover.isNotEmpty())
                                        CoverImage(pl.songs[0], Modifier.fillMaxSize(), 16)
                                    else Icon(Icons.Filled.QueueMusic, null,
                                        tint = Color.White,
                                        modifier = Modifier.align(Alignment.Center)
                                            .size(48.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(pl.name, color = Color.White, fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text("${pl.songs.size} musicas", color = Muted,
                                    fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        if (history.isNotEmpty()) {
            item { SectionTitle("Ouvir de novo") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(history.take(12)) { i, s ->
                        EnterAnim(i) {
                        Column(Modifier.width(120.dp).clickable {
                            PlayerController.playList(ctx, history, i) }) {
                            Thumb(s.thumb, 120, 14)
                            Spacer(Modifier.height(6.dp))
                            Text(s.title, color = Color.White, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(artistNameOf(s), color = Muted, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        openArtist?.invoke(artistRefOf(s)) }
                                    .padding(vertical = 2.dp))
                        }
                        }
                    }
                }
            }
        }
        if (artists.isNotEmpty()) {
            item { SectionTitle("Artistas que tu ouve") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(artists) { i, (name, songs) ->
                        EnterAnim(i) {
                            Column(Modifier.width(84.dp).clickable {
                                // abre a pagina do artista
                                val refSong = songs.firstOrNull {
                                    it.artistId.isNotEmpty() } ?: songs[0]
                                openArtist?.invoke(ArtistRef(
                                    refSong.artistId, name, refSong.thumb)) },
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(80.dp).clip(CircleShape)
                                    .border(2.dp, Violet, CircleShape)) {
                                    CoverImage(songs[0], Modifier.fillMaxSize(), 999)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(name, color = Color.White, fontSize = 12.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${songs.size} musicas", color = Muted,
                                    fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        if (top.isNotEmpty()) {
            item { SectionTitle("Teu top 10") }
            itemsIndexed(top) { i, (s, count) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", color = if (i < 3) Green else Muted,
                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 20.dp).width(26.dp))
                    Box(Modifier.weight(1f)) {
                        SongRow(store, s,
                            { PlayerController.playList(ctx, top.map { it.first }, i) },
                            say, animIndex = i, trailing = {
                                Text("${count}x", color = Muted, fontSize = 12.sp)
                            })
                    }
                }
            }
        }
        // Do YouTube conectado DESTE perfil (home personalizada da
        // conta dele). Sem login, sem prateleira generica no lugar.
        if (ytConnected) {
            item { SectionTitle("Do teu YouTube") }
            if (ytLoading) item {
                Box(Modifier.fillMaxWidth().padding(36.dp), Alignment.Center) {
                    CircularProgressIndicator(color = Violet)
                }
            }
            ytError?.let { item {
                Text(it, color = Muted, modifier = Modifier.padding(
                    horizontal = 20.dp, vertical = 6.dp), fontSize = 13.sp)
            } }
            ytShelves.forEach { shelf ->
                item { SectionTitle(shelf.name) }
                itemsIndexed(shelf.songs) { i, s ->
                    SongRow(store, s,
                        { PlayerController.playList(ctx, shelf.songs, i) },
                        say, animIndex = i)
                }
                if (shelf.items.isNotEmpty()) item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(shelf.items) { i, a ->
                            EnterAnim(i) {
                                val isArtist = a.browseId.startsWith("UC") ||
                                    a.browseId.startsWith("MPLA")
                                Column(Modifier.width(132.dp).clickable {
                                    if (isArtist) openArtist?.invoke(
                                        ArtistRef(a.browseId, a.title, a.thumb))
                                    else openCollection?.invoke(a)
                                },
                                    horizontalAlignment =
                                        if (isArtist) Alignment.CenterHorizontally
                                        else Alignment.Start) {
                                    if (isArtist)
                                        Box(Modifier.size(110.dp).clip(CircleShape)
                                            .border(2.dp, Violet, CircleShape)) {
                                            Thumb(a.thumb, 110, 55) }
                                    else Thumb(a.thumb, 132, 16)
                                    Spacer(Modifier.height(6.dp))
                                    Text(a.title, color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis)
                                    Text(a.subtitle, color = Muted,
                                        fontSize = 12.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!hasPersonal && ytShelves.isEmpty() && !ytLoading) {
            item {
                Surface(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp), color = Card) {
                    Column(Modifier.padding(20.dp)) {
                        Text("A home de ${pr.name} ta vazia por enquanto",
                            color = Color.White, fontSize = 17.sp,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Aqui so aparece o que tu gosta: conecta o " +
                            "YouTube deste perfil e/ou entra na conta " +
                            "Dimension na aba Conta. Ou busca uma musica " +
                            "e favorita pra comecar.",
                            color = Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { onGoTab(4) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Violet2),
                                shape = RoundedCornerShape(999.dp)) {
                                Text("Conectar na Conta")
                            }
                            OutlinedButton(onClick = { onGoTab(1) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White)) {
                                Text("Buscar musica")
                            }
                        }
                    }
                }
            }
        } else if (!ytConnected) {
            item {
                Text("Conecta o YouTube de ${pr.name} na Conta pra home " +
                    "ganhar as prateleiras da tua conta tambem.",
                    color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        .clickable { onGoTab(4) })
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun MixCard(title: String, sub: String, colors: List<Color>, thumb: String,
            onClick: () -> Unit) {
    Box(Modifier.width(168.dp).height(168.dp).clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(colors)).clickable { onClick() }) {
        if (thumb.isNotEmpty()) {
            AsyncImage(thumb.replace("w120-h120", "w300-h300"), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.45f)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(title, color = Color.White, fontSize = 19.sp,
                fontWeight = FontWeight.Bold, maxLines = 2)
            Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(40.dp)
            .clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, "tocar", tint = Color.Black)
        }
    }
}

@Composable
fun SectionTitle(t: String) {
    EnterAnim {
        Text(t, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(store: Store, partyCode: String, profileTick: Int,
                 say: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var artists by remember { mutableStateOf<List<LibItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<LibItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    // buscas recentes sao do perfil ativo (trocar de perfil troca)
    var recents by remember(profileTick) {
        mutableStateOf(store.recentSearches()) }
    val openArtist = LocalOpenArtist.current
    val openCollection = LocalOpenCollection.current
    var filter by remember { mutableStateOf("tudo") }
    fun doSearch(query: String) {
        if (query.isBlank()) return
        q = query; loading = true; searched = true
        store.addRecentSearch(query); recents = store.recentSearches()
        scope.launch {
            try {
                val (s, a, al) = Api.search(query)
                songs = s; artists = a; albums = al
            } catch (e: Exception) { say(e.message ?: "busca falhou") }
            loading = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header("Buscar", "Musica, artista ou album")
        OutlinedTextField(
            value = q, onValueChange = { q = it },
            placeholder = { Text("O que tu quer ouvir?", color = Muted) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Muted) },
            trailingIcon = {
                AnimatedVisibility(visible = q.isNotEmpty(),
                    enter = fadeIn(tween(180)) + scaleIn(
                        spring(dampingRatio = 0.5f, stiffness = 400f), initialScale = 0.5f),
                    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.5f)) {
                    IconButton(onClick = { doSearch(q) }) {
                        Icon(Icons.Filled.ArrowForward, "buscar", tint = Violet)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onSearch = { doSearch(q) }),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                focusedContainerColor = Card, unfocusedContainerColor = Card,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        if (searched) {
            Row(Modifier.horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("tudo" to "Tudo", "musicas" to "Musicas",
                    "artistas" to "Artistas", "albuns" to "Albuns").forEach { (id, label) ->
                    FilterChip(selected = filter == id, onClick = { filter = id },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White,
                            selectedLabelColor = Color.Black,
                            containerColor = Card2, labelColor = Color.White))
                }
            }
        }
        AnimatedVisibility(visible = loading,
            enter = fadeIn(tween(200)) + scaleIn(tween(260), initialScale = 0.8f),
            exit = fadeOut(tween(160))) {
            Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) {
                CircularProgressIndicator(color = Violet)
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (!searched && recents.isNotEmpty()) {
                item { SectionTitle("Buscas recentes") }
                itemsIndexed(recents) { i, r ->
                    EnterAnim(i) { Row(Modifier.fillMaxWidth().clickable { doSearch(r) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.History, null, tint = Muted)
                        Spacer(Modifier.width(12.dp))
                        Text(r, color = Color.White, fontSize = 15.sp)
                    } }
                }
            }
            if (songs.isNotEmpty() && filter in listOf("tudo", "musicas")) {
                item { SectionTitle("Musicas") }
                itemsIndexed(songs) { i, s ->
                    SongRow(store, s, { PlayerController.playList(ctx, songs, i) }, say, partyCode, animIndex = i)
                }
            }
            if (artists.isNotEmpty() && filter in listOf("tudo", "artistas")) {
                item { SectionTitle("Artistas") }
                itemsIndexed(artists) { i, a ->
                    // resultado de artista abre a pagina dele
                    EnterAnim(i) { Row(Modifier.fillMaxWidth().clickable {
                        openArtist?.invoke(ArtistRef(a.browseId, a.title, a.thumb)) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape)) { Thumb(a.thumb, 52, 26) }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(a.title, color = Color.White, fontSize = 15.sp)
                            Text(a.subtitle.ifEmpty { "Artista" }, color = Muted, fontSize = 13.sp)
                        }
                    } }
                }
            }
            if (albums.isNotEmpty() && filter in listOf("tudo", "albuns")) {
                item { SectionTitle("Albuns") }
                itemsIndexed(albums) { i, a ->
                    EnterAnim(i) { Row(Modifier.fillMaxWidth().clickable {
                        openCollection?.invoke(a) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Thumb(a.thumb)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(a.title, color = Color.White, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(a.subtitle, color = Muted, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } }
                }
            }
            if (searched && !loading && songs.isEmpty() && artists.isEmpty())
                item { Text("Nada achei pra \"$q\"", color = Muted,
                    modifier = Modifier.padding(20.dp)) }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun SongCard(store: Store, s: Song, onPlay: () -> Unit, say: (String) -> Unit,
             animIndex: Int = 0, badge: String = "") {
    val isCurrent = PlayerController.current?.id == s.id
    val cardScale by animateFloatAsState(
        if (isCurrent && PlayerController.playing) 1.03f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 320f), label = "card-scale")
    EnterAnim(animIndex) {
        Column(Modifier.graphicsLayer { scaleX = cardScale; scaleY = cardScale }
            .clip(RoundedCornerShape(18.dp)).background(Card)
            .border(if (isCurrent) 2.dp else 1.dp,
                if (isCurrent) Green else Card2, RoundedCornerShape(18.dp))
            .clickable { onPlay() }.padding(10.dp)) {
            Box {
                CoverImage(s, Modifier.fillMaxWidth().aspectRatio(1f), 14)
                if (isCurrent && PlayerController.playing) {
                    Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 5.dp)) {
                        PlayingBars()
                    }
                }
                if (badge.isNotEmpty()) {
                    Box(Modifier.align(Alignment.TopStart).padding(8.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Violet2)
                        .padding(horizontal = 7.dp, vertical = 3.dp)) {
                        Text(badge, color = Color.White, fontSize = 10.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
                if (store.isDownloaded(s.id)) {
                    Icon(Icons.Filled.DownloadDone, "baixada", tint = Green,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                            .size(20.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(s.title, color = if (isCurrent) Green else Color.White,
                fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            val openArtist = LocalOpenArtist.current
            Text(artistNameOf(s), color = Muted, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = openArtist != null) {
                        openArtist?.invoke(artistRefOf(s)) }
                    .padding(vertical = 2.dp))
            if (s.duration.isNotEmpty())
                Text(s.duration, color = Muted.copy(alpha = 0.75f), fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(store: Store, profileTick: Int, say: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf("favoritos") }
    var libSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var libItems by remember { mutableStateOf<List<LibItem>>(emptyList()) }
    var openedTitle by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    var grid by remember { mutableStateOf(store.libraryGrid()) }
    var sortAz by remember { mutableStateOf(false) }
    var newPlaylist by remember { mutableStateOf("") }
    var openedPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }
    val logged = store.ytAuth() != null
    val openArtist = LocalOpenArtist.current
    // trocar de perfil limpa a biblioteca: nada do perfil anterior
    LaunchedEffect(profileTick) {
        section = "favoritos"; libSongs = emptyList(); libItems = emptyList()
        openedTitle = null; openedPlaylist = null; loading = false
    }
    val sections = buildList {
        add("favoritos" to "Favoritos"); add("playlists" to "Playlists")
        add("historico" to "Historico"); add("downloads" to "Downloads")
        add("fila" to "Fila"); add("top" to "Mais tocadas")
        if (logged) {
            add("liked" to "Curtidas"); add("ytplaylists" to "Playlists YT")
            add("albums" to "Albuns"); add("artists" to "Artistas")
            add("history" to "Historico da conta")
        }
    }
    fun loadLib(sec: String) {
        loading = true; openedTitle = null
        val real = if (sec == "ytplaylists") "playlists" else sec
        scope.launch {
            try {
                val (s, items) = Api.lib(store, real)
                libSongs = s; libItems = items
            } catch (e: Exception) {
                say(if (e is ApiException && e.status == 401)
                    "Sessao do YouTube caiu — entra de novo em Conta" else e.message ?: "erro")
                libSongs = emptyList(); libItems = emptyList()
            }
            loading = false
        }
    }
    fun sorted(list: List<Song>) =
        if (sortAz) list.sortedBy { it.title.lowercase() } else list

    @Composable
    fun SongCollection(list: List<Song>, emptyMsg: String,
                       badgeFor: (Song) -> String = { "" }) {
        if (list.isEmpty()) { EmptyText(emptyMsg); return }
        if (grid) {
            LazyVerticalGrid(columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()) {
                gridItemsIndexed(list) { i, s ->
                    SongCard(store, s,
                        { PlayerController.playList(ctx, list, i) }, say, i,
                        badgeFor(s))
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(list) { i, s ->
                    SongRow(store, s,
                        { PlayerController.playList(ctx, list, i) }, say,
                        animIndex = i)
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Header("Biblioteca", if (logged)
                    "Tua conta do YouTube Music + este celular"
                    else "Favoritos, playlists e historico neste celular")
            }
            IconButton(onClick = { sortAz = !sortAz
                say(if (sortAz) "Ordenado de A a Z" else "Ordem recente") }) {
                Icon(Icons.Filled.SortByAlpha, "ordenar",
                    tint = if (sortAz) Green else Color.White)
            }
            IconButton(onClick = {
                grid = !grid; store.setLibraryGrid(grid)
                say(if (grid) "Biblioteca em quadrados" else "Biblioteca em lista")
            }) {
                AnimatedContent(targetState = grid, label = "grid-toggle",
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(
                            spring(dampingRatio = 0.5f, stiffness = 450f),
                            initialScale = 0.6f)).togetherWith(
                            fadeOut(tween(130)) + scaleOut(tween(130), targetScale = 0.6f))
                    }) { isGrid ->
                    Icon(if (isGrid) Icons.Filled.ViewList else Icons.Filled.GridView,
                        if (isGrid) "ver em lista" else "ver em quadrados",
                        tint = Color.White)
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEach { (id, label) ->
                val chipScale by animateFloatAsState(if (section == id) 1.06f else 1f,
                    spring(dampingRatio = 0.55f, stiffness = 420f), label = "chip")
                FilterChip(selected = section == id, modifier = Modifier.graphicsLayer {
                    scaleX = chipScale; scaleY = chipScale }, onClick = {
                    section = id; openedPlaylist = null
                    if (id in listOf("liked", "ytplaylists", "albums", "artists", "history"))
                        loadLib(id)
                }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Violet2, selectedLabelColor = Color.White,
                        containerColor = Card, labelColor = Muted))
            }
        }
        AnimatedVisibility(visible = loading,
            enter = fadeIn(tween(200)) + scaleIn(tween(260), initialScale = 0.8f),
            exit = fadeOut(tween(160))) {
            Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) {
                CircularProgressIndicator(color = Violet)
            }
        }
        AnimatedContent(targetState = section + (openedPlaylist?.id ?: ""),
            transitionSpec = {
                (fadeIn(tween(240)) + slideInHorizontally(
                    tween(320, easing = FastOutSlowInEasing)) { it / 6 })
                    .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(
                        tween(220, easing = FastOutSlowInEasing)) { -it / 8 })
            }, label = "library-section") { _ ->
            Box(Modifier.fillMaxSize()) {
                when {
                    openedPlaylist != null -> {
                        val pl = store.localPlaylists()
                            .firstOrNull { it.id == openedPlaylist!!.id }
                            ?: openedPlaylist!!
                        Column(Modifier.fillMaxSize()) {
                            Row(Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { openedPlaylist = null }) {
                                    Icon(Icons.Filled.ArrowBack, "voltar",
                                        tint = Color.White)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(pl.name, color = Color.White, fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                    Text("${pl.songs.size} musicas", color = Muted,
                                        fontSize = 13.sp)
                                }
                                if (pl.songs.isNotEmpty()) {
                                    FilledIconButton(onClick = {
                                        PlayerController.playList(ctx,
                                            pl.songs.shuffled(), 0)
                                        say("Aleatorio ligado na playlist")
                                    }, colors = IconButtonDefaults
                                        .filledIconButtonColors(containerColor = Green,
                                            contentColor = Color.Black)) {
                                        Icon(Icons.Filled.Shuffle, "aleatorio")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    FilledIconButton(onClick = {
                                        PlayerController.playList(ctx, pl.songs, 0)
                                    }, colors = IconButtonDefaults
                                        .filledIconButtonColors(containerColor = Violet2,
                                            contentColor = Color.White)) {
                                        Icon(Icons.Filled.PlayArrow, "tocar")
                                    }
                                }
                                IconButton(onClick = {
                                    store.deletePlaylist(pl.id); tick++
                                    openedPlaylist = null; say("Playlist apagada")
                                }) { Icon(Icons.Filled.Delete, "apagar playlist",
                                    tint = Muted) }
                            }
                            Box(Modifier.weight(1f)) {
                                SongCollection(sorted(pl.songs),
                                    "Playlist vazia. Adiciona musicas pelos tres pontinhos.")
                            }
                        }
                    }
                    section == "favoritos" -> SongCollection(
                        sorted(store.favorites()),
                        "Nenhum favorito ainda. Toca nos tres pontinhos de uma musica e favorita.")
                    section == "historico" -> SongCollection(
                        sorted(store.history()), "Nada tocado ainda.")
                    section == "downloads" -> SongCollection(
                        sorted(store.downloads()),
                        "Nada baixado. Baixa uma musica pra ouvir sem internet.") { "offline" }
                    section == "top" -> {
                        val top = store.topSongs(30)
                        val counts = top.associate { it.first.id to it.second }
                        SongCollection(top.map { it.first },
                            "Toca umas musicas que o top aparece aqui.") { s ->
                            "${counts[s.id] ?: 0}x" }
                    }
                    section == "playlists" -> {
                        val pls = remember(tick) { store.localPlaylists() }
                        Column(Modifier.fillMaxSize()) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = newPlaylist,
                                    onValueChange = { newPlaylist = it },
                                    placeholder = { Text("Nova playlist", color = Muted) },
                                    singleLine = true, shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Violet,
                                        unfocusedBorderColor = Card2,
                                        focusedContainerColor = Card,
                                        unfocusedContainerColor = Card,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White),
                                    modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(10.dp))
                                Button(onClick = {
                                    if (newPlaylist.isBlank()) return@Button
                                    store.createPlaylist(newPlaylist)
                                    newPlaylist = ""; tick++
                                    say("Playlist criada")
                                }, colors = ButtonDefaults.buttonColors(
                                    containerColor = Violet2),
                                    shape = RoundedCornerShape(14.dp)) { Text("Criar") }
                            }
                            if (pls.isEmpty()) EmptyText(
                                "Nenhuma playlist ainda. Cria uma ou adiciona uma musica pelos tres pontinhos.")
                            else LazyVerticalGrid(columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()) {
                                gridItemsIndexed(pls) { i, pl ->
                                    EnterAnim(i) {
                                        Column(Modifier.clip(RoundedCornerShape(18.dp))
                                            .background(Card)
                                            .border(1.dp, Card2, RoundedCornerShape(18.dp))
                                            .clickable { openedPlaylist = pl }
                                            .padding(10.dp)) {
                                            Box(Modifier.fillMaxWidth().aspectRatio(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Brush.linearGradient(
                                                    listOf(Violet2, Green))),
                                                contentAlignment = Alignment.Center) {
                                                val cover = pl.songs.firstOrNull()
                                                if (cover != null)
                                                    CoverImage(cover,
                                                        Modifier.fillMaxSize(), 14)
                                                else Icon(Icons.Filled.QueueMusic, null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(52.dp))
                                                Box(Modifier.align(Alignment.BottomEnd)
                                                    .padding(8.dp).size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                                    .clickable {
                                                        if (pl.songs.isNotEmpty())
                                                            PlayerController.playList(
                                                                ctx, pl.songs, 0)
                                                    }, contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.PlayArrow, "tocar",
                                                        tint = Color.Black)
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Text(pl.name, color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold, maxLines = 1,
                                                overflow = TextOverflow.Ellipsis)
                                            Text("${pl.songs.size} musicas",
                                                color = Muted, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    section == "fila" -> {
                        val q = PlayerController.queue
                        if (q.isEmpty()) EmptyText("Fila vazia.")
                        else LazyColumn(Modifier.fillMaxSize()) {
                            itemsIndexed(q) { i, s ->
                                SongRow(store, s, { PlayerController.jumpTo(i) }, say,
                                    animIndex = i, trailing = {
                                        Row {
                                            IconButton(onClick = {
                                                PlayerController.moveInQueue(i, i - 1)
                                            }, enabled = i > 0) {
                                                Icon(Icons.Filled.KeyboardArrowUp,
                                                    "subir", tint = Muted)
                                            }
                                            IconButton(onClick = {
                                                PlayerController.moveInQueue(i, i + 1)
                                            }, enabled = i < q.size - 1) {
                                                Icon(Icons.Filled.KeyboardArrowDown,
                                                    "descer", tint = Muted)
                                            }
                                            IconButton(onClick = {
                                                PlayerController.removeFromQueue(i)
                                                say("Saiu da fila")
                                            }) {
                                                Icon(Icons.Filled.Close, "tirar",
                                                    tint = Muted)
                                            }
                                        }
                                    })
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                    else -> {
                        Column(Modifier.fillMaxSize()) {
                            openedTitle?.let { SectionTitle(it) }
                            if (!loading && libSongs.isEmpty() && libItems.isEmpty())
                                EmptyText("Nada aqui ainda na tua conta.")
                            if (libSongs.isNotEmpty())
                                Box(Modifier.weight(1f)) {
                                    SongCollection(sorted(libSongs), "")
                                }
                            if (libItems.isNotEmpty())
                                LazyVerticalGrid(columns = GridCells.Fixed(2),
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()) {
                                    gridItemsIndexed(libItems) { i, it ->
                                        EnterAnim(i) {
                                            Column(Modifier.clip(RoundedCornerShape(18.dp))
                                                .background(Card)
                                                .border(1.dp, Card2,
                                                    RoundedCornerShape(18.dp))
                                                .clickable {
                                                    // artista abre a pagina dele
                                                    if (section == "artists" ||
                                                        it.browseId.startsWith("UC") ||
                                                        it.browseId.startsWith("MPLA")) {
                                                        openArtist?.invoke(ArtistRef(
                                                            it.browseId, it.title,
                                                            it.thumb))
                                                        return@clickable
                                                    }
                                                    loading = true
                                                    scope.launch {
                                                        try {
                                                            val (s, items) = Api.lib(store,
                                                                "playlist", it.browseId,
                                                                it.playlistId)
                                                            libSongs = s; libItems = items
                                                            openedTitle = it.title
                                                        } catch (e: Exception) {
                                                            say(e.message ?: "erro ao abrir")
                                                        }
                                                        loading = false
                                                    }
                                                }.padding(10.dp)) {
                                                if (it.thumb.isNotEmpty())
                                                    AsyncImage(it.thumb, null,
                                                        Modifier.fillMaxWidth()
                                                            .aspectRatio(1f)
                                                            .clip(RoundedCornerShape(14.dp)),
                                                        contentScale = ContentScale.Crop)
                                                else Box(Modifier.fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Card2),
                                                    contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.LibraryMusic, null,
                                                        tint = Violet,
                                                        modifier = Modifier.size(48.dp))
                                                }
                                                Spacer(Modifier.height(8.dp))
                                                Text(it.title, color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis)
                                                Text(it.subtitle, color = Muted,
                                                    fontSize = 12.sp, maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyText(t: String) {
    Text(t, color = Muted, modifier = Modifier.padding(20.dp), fontSize = 14.sp)
}

@Composable
fun PartyScreen(store: Store, code: String, setCode: (String) -> Unit, say: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(code) }
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val voter = remember {
        store.getString("voterId").ifEmpty {
            val v = "cel" + System.currentTimeMillis().toString(36)
            store.putString("voterId", v); v
        }
    }
    LaunchedEffect(code) {
        if (code.isEmpty()) { items = emptyList(); status = null; return@LaunchedEffect }
        while (true) {
            try {
                val d = Api.partyPull(code, 0)
                val arr = d.optJSONArray("items")
                val list = ArrayList<JSONObject>()
                if (arr != null) for (i in 0 until arr.length())
                    arr.optJSONObject(i)?.let { list.add(it) }
                items = list
                status = "Na sala " + code + " — pedidos vao pra TV"
            } catch (e: Exception) {
                status = e.message ?: "sala nao encontrada"
            }
            delay(4000)
        }
    }
    val songs = items.filter { it.optString("type") == "song" }
    val votes = items.filter { it.optString("type") == "vote" }
        .groupingBy { it.optLong("target") }.eachCount()
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Header("Festa", "Entra na sala da TV e pede musica pelo celular")
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = input, onValueChange = { input = it.uppercase().take(6) },
                    placeholder = { Text("Codigo da TV", color = Muted) }, singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                        focusedContainerColor = Card, unfocusedContainerColor = Card,
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Button(onClick = { setCode(input.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                    shape = RoundedCornerShape(16.dp)) { Text("Entrar") }
            }
            AnimatedContent(targetState = status, label = "party-status",
                transitionSpec = { fadeIn(tween(240)).togetherWith(fadeOut(tween(160))) }) { st ->
                if (st != null) Text(st, color = Muted, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            if (code.isNotEmpty()) {
                Row(Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("prev" to Icons.Filled.SkipPrevious,
                        "toggle" to Icons.Filled.PlayArrow,
                        "next" to Icons.Filled.SkipNext).forEach { (cmd, icon) ->
                        FilledTonalButton(onClick = { scope.launch {
                            try { Api.partyCmd(code, cmd) } catch (e: Exception) {
                                say(e.message ?: "comando falhou") }
                        } }, colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Card2, contentColor = Color.White)) {
                            Icon(icon, cmd)
                        }
                    }
                    OutlinedButton(onClick = { setCode(""); input = "" }) {
                        Text("Sair da sala", color = Muted)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = q, onValueChange = { q = it },
                        placeholder = { Text("Pedir uma musica…", color = Muted) },
                        singleLine = true, shape = RoundedCornerShape(16.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSearch = {
                                searching = true
                                scope.launch {
                                    try { results = Api.search(q).first }
                                    catch (e: Exception) { say(e.message ?: "busca falhou") }
                                    searching = false
                                }
                            }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                            focusedContainerColor = Card, unfocusedContainerColor = Card,
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Button(onClick = {
                        searching = true
                        scope.launch {
                            try { results = Api.search(q).first }
                            catch (e: Exception) { say(e.message ?: "busca falhou") }
                            searching = false
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(16.dp)) { Text("Buscar") }
                }
                AnimatedVisibility(visible = searching,
                    enter = fadeIn(tween(200)) + scaleIn(tween(260), initialScale = 0.8f),
                    exit = fadeOut(tween(160))) {
                    Box(Modifier.fillMaxWidth().padding(20.dp), Alignment.Center) {
                        CircularProgressIndicator(color = Violet)
                    }
                }
            }
        }
        if (results.isNotEmpty()) {
            item { SectionTitle("Toca pra pedir") }
            itemsIndexed(results) { i, s ->
                SongRow(store, s, {
                    scope.launch {
                        try {
                            val pr = store.activeProfile()
                            Api.partyPush(code, s, pr.name, pr.color)
                            say("Pedido enviado: " + s.title); results = emptyList(); q = ""
                        } catch (e: Exception) { say(e.message ?: "pedido falhou") }
                    }
                }, say, partyCode = code, animIndex = i)
            }
        }
        if (code.isNotEmpty()) {
            item { SectionTitle("Fila da festa") }
            if (songs.isEmpty()) item { EmptyText("Nenhum pedido ainda. Pede a primeira!") }
            itemsIndexed(songs) { i, it ->
                val s = Song.from(it.optJSONObject("song") ?: JSONObject())
                val seq = it.optLong("seq")
                val by = it.optJSONObject("by")?.optString("name") ?: ""
                SongRow(store, s, {}, say, animIndex = i, trailing = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { scope.launch {
                            try { Api.partyVote(code, seq, voter); say("Voto enviado") }
                            catch (e: Exception) { say(e.message ?: "voto falhou") }
                        } }) { Icon(Icons.Filled.ThumbUp, "votar", tint = Violet) }
                        val v = votes[seq] ?: 0
                        if (v > 0) Text("$v", color = Muted, fontSize = 11.sp)
                        if (by.isNotEmpty()) Text(by, color = Muted, fontSize = 10.sp,
                            maxLines = 1)
                    }
                })
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(store: Store, onProfileChange: () -> Unit, say: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var ytCode by remember { mutableStateOf<String?>(null) }
    var ytUrl by remember { mutableStateOf<String?>(null) }
    var newProfile by remember { mutableStateOf("") }

    val dim = remember(tick) { store.dimSession() }
    val yt = remember(tick) { store.ytAuth() }
    val ytAcc = remember(tick) { store.ytAccount() }
    val profiles = remember(tick) { store.profiles() }
    val active = remember(tick) { store.activeProfile() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Conta", "Dimension sincroniza tudo entre celular e TVs")

        // Perfis
        SectionTitle("Quem esta ouvindo?")
        Row(Modifier.horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            profiles.forEach { pr ->
                val selected = pr.id == active.id
                val avatarScale by animateFloatAsState(if (selected) 1.12f else 1f,
                    spring(dampingRatio = 0.5f, stiffness = 380f), label = "profile")
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        store.setActiveProfile(pr.id); tick++; onProfileChange()
                        say("Perfil " + pr.name)
                    }) {
                    Box(Modifier.size(64.dp).graphicsLayer {
                            scaleX = avatarScale; scaleY = avatarScale }
                        .clip(CircleShape)
                        .background(Color(android.graphics.Color.parseColor(pr.color))),
                        contentAlignment = Alignment.Center) {
                        Text(pr.name.take(1).uppercase(), color = Color.White,
                            fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(pr.name, color = if (selected) Green else Color.White,
                        fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold
                        else FontWeight.Normal)
                }
            }
        }
        if (profiles.size < 5) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newProfile, onValueChange = { newProfile = it },
                    placeholder = { Text("Novo perfil", color = Muted) }, singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                        focusedContainerColor = Card, unfocusedContainerColor = Card,
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Button(onClick = {
                    if (newProfile.isBlank()) return@Button
                    val colors = listOf("#7c3aed", "#db2777", "#0284c7", "#059669", "#d97706")
                    val pr = Profile("p" + System.currentTimeMillis().toString(36),
                        newProfile.trim(), colors[profiles.size % colors.size])
                    store.saveProfiles(profiles + pr)
                    store.setActiveProfile(pr.id); newProfile = ""; tick++; onProfileChange()
                    scope.launch { try { Dimension.sync(store) } catch (e: Exception) {} }
                }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                    shape = RoundedCornerShape(14.dp)) { Text("Criar") }
            }
        }

        // Conta Dimension
        SectionTitle("Conta Dimension")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            Column(Modifier.padding(18.dp)) {
                if (dim != null) {
                    Text(dim.optString("email"), color = Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Favoritos, historico, perfis e login do YouTube sincronizam " +
                        "com as TVs.", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { scope.launch {
                            busy = true
                            try { say(Dimension.sync(store)); tick++; onProfileChange() }
                            catch (e: Exception) { say(e.message ?: "sync falhou") }
                            busy = false
                        } }, enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                            shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Filled.Sync, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("Sincronizar agora")
                        }
                        OutlinedButton(onClick = {
                            store.saveDimSession(null); tick++; say("Saiu da conta Dimension")
                        }, shape = RoundedCornerShape(14.dp)) {
                            Text("Sair", color = Muted)
                        }
                    }
                } else {
                    Text("Entra com e-mail e senha. Sem conta, tudo fica so neste celular.",
                        color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it },
                        label = { Text("E-mail") }, singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = password, onValueChange = { password = it },
                        label = { Text("Senha") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { scope.launch {
                            busy = true
                            try {
                                val s = Dimension.login(email.trim(), password, false)
                                store.saveDimSession(s)
                                say(Dimension.sync(store)); tick++; onProfileChange()
                            } catch (e: Exception) { say(e.message ?: "login falhou") }
                            busy = false
                        } }, enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                            shape = RoundedCornerShape(14.dp)) { Text("Entrar") }
                        OutlinedButton(onClick = { scope.launch {
                            busy = true
                            try {
                                val s = Dimension.login(email.trim(), password, true)
                                store.saveDimSession(s)
                                say(Dimension.sync(store)); tick++; onProfileChange()
                            } catch (e: Exception) { say(e.message ?: "cadastro falhou") }
                            busy = false
                        } }, enabled = !busy && email.isNotBlank() && password.length >= 6,
                            shape = RoundedCornerShape(14.dp)) {
                            Text("Criar conta", color = Color.White)
                        }
                    }
                }
            }
        }

        // Google / YouTube — so sincroniza biblioteca, nunca e login da Dimension
        SectionTitle("Google / YouTube")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            Column(Modifier.padding(18.dp)) {
                if (yt != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val photo = ytAcc?.optString("photo") ?: ""
                        if (photo.isNotEmpty())
                            Box(Modifier.size(48.dp).clip(CircleShape)) { Thumb(photo, 48, 24) }
                        else Icon(Icons.Filled.AccountCircle, null, tint = Violet,
                            modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(ytAcc?.optString("name")?.ifEmpty { "Conta conectada" }
                                ?: "Conta conectada", color = Color.White,
                                fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Biblioteca e curtidas no perfil " + active.name,
                                color = Muted, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = {
                        store.saveYtAuth(null); tick++
                        scope.launch { try { Dimension.sync(store) } catch (e: Exception) {} }
                        say("Desconectou o YouTube deste perfil")
                    }, shape = RoundedCornerShape(14.dp)) {
                        Text("Desconectar YouTube", color = Muted)
                    }
                } else if (ytCode != null) {
                    Text("Abre o link, digita o codigo e confirma:", color = Muted,
                        fontSize = 13.sp)
                    Text(ytCode!!, color = Color.White, fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 10.dp))
                    Button(onClick = {
                        val url = ytUrl ?: "https://www.google.com/device"
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.OpenInBrowser, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp)); Text("Abrir pagina do Google")
                    }
                    Text("Esperando tu confirmar…", color = Muted, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 10.dp))
                } else {
                    Text("Conectar o Google so sincroniza tua biblioteca do YouTube " +
                        "Music neste perfil — nao e login da conta Dimension.",
                        color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { scope.launch {
                        busy = true
                        try {
                            val d = Api.authStart()
                            ytCode = d.optString("user_code")
                            ytUrl = d.optString("verification_url_complete")
                                .ifEmpty { d.optString("verification_url") }
                            val deviceCode = d.optString("device_code")
                            var interval = maxOf(3, d.optInt("interval", 5))
                            val deadline = System.currentTimeMillis() +
                                d.optLong("expires_in", 1800) * 1000
                            while (System.currentTimeMillis() < deadline) {
                                delay(interval * 1000L)
                                val p = Api.authPoll(deviceCode)
                                if (p.optBoolean("pending")) {
                                    if (p.optBoolean("slow_down")) interval += 5
                                    continue
                                }
                                if (p.optString("access_token").isNotEmpty()) {
                                    store.saveYtAuth(JSONObject()
                                        .put("access", p.optString("access_token"))
                                        .put("refresh", p.optString("refresh_token"))
                                        .put("exp", System.currentTimeMillis() +
                                            p.optLong("expires_in", 3600) * 1000))
                                    try {
                                        val a = Api.account(store)
                                        store.saveYtAccount(JSONObject()
                                            .put("name", a.optString("name"))
                                            .put("photo", a.optString("photo")))
                                    } catch (e: Exception) { /* nome e enfeite */ }
                                    ytCode = null; tick++; onProfileChange()
                                    say("YouTube conectado no perfil " + active.name)
                                    scope.launch {
                                        try { Dimension.sync(store) } catch (e: Exception) {}
                                    }
                                    break
                                }
                            }
                            if (ytCode != null) { ytCode = null; say("O codigo expirou, tenta de novo") }
                        } catch (e: Exception) {
                            ytCode = null; say(e.message ?: "login do Google falhou")
                        }
                        busy = false
                    } }, enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) { Text("Conectar Google") }
                }
            }
        }
        // Carteira Dimen + loja de skins + passe + caixa + sorteio
        SectionTitle("Dimen — pontos Dimension")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            var walletTick by remember { mutableStateOf(0) }
            var themeCode by remember { mutableStateOf("") }
            var importCode by remember { mutableStateOf("") }
            val balance = remember(walletTick, Dimen.balanceTick) { Dimen.balance(store) }
            val (levelName, nextLevel) = remember(walletTick) { Dimen.level(store) }
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Violet, Green))),
                        contentAlignment = Alignment.Center) {
                        Text("D", color = Color.White, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("$balance Dimen", color = Color.White, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold)
                        Text("Nivel $levelName · proximo em $nextLevel ganhos" +
                            if (Skins.founderBadge(store)) " · Fundador" else "",
                            color = Muted, fontSize = 12.sp)
                    }
                    DimenChip(store)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        val got = Dimen.checkIn(store); walletTick++
                        say(if (got > 0) "Check-in: +$got Dimen (sequencia " +
                            "${Dimen.checkInStreak(store)})" else "Check-in de hoje ja feito")
                    }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) { Text("Check-in diario") }
                    OutlinedButton(onClick = {
                        val got = Dimen.spinWheel(store); walletTick++
                        say(if (got > 0) "Roleta: +$got Dimen" else "Roleta de hoje ja girou")
                    }, shape = RoundedCornerShape(14.dp)) {
                        Text("Roleta diaria", color = Color.White)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        say(Skins.openMysteryBox(store)); walletTick++
                    }, enabled = Skins.mysteryAvailable(store),
                        shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.CardGiftcard, null, tint = Color.White,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (Skins.mysteryAvailable(store))
                            "Caixa misteriosa da semana" else "Caixa aberta",
                            color = Color.White)
                    }
                    OutlinedButton(onClick = {
                        if (Skins.claimFounder(store)) {
                            walletTick++; say("Emblema de fundador +25 Dimen")
                        } else say("Tu ja e fundador")
                    }, shape = RoundedCornerShape(14.dp)) {
                        Text("Emblema fundador", color = Color.White)
                    }
                }
                // missoes da semana
                Spacer(Modifier.height(14.dp))
                Text("Missoes da semana", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Dimen.missions(store).forEach { mission ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(mission.title, color = Color.White, fontSize = 13.sp)
                            Box(Modifier.fillMaxWidth().height(6.dp)
                                .clip(RoundedCornerShape(3.dp)).background(Card2)) {
                                val frac = if (mission.goal > 0)
                                    mission.progress.toFloat() / mission.goal else 0f
                                val animFrac by animateFloatAsState(frac, tween(600),
                                    label = "mission")
                                Box(Modifier.fillMaxWidth(animFrac).fillMaxHeight()
                                    .background(Brush.horizontalGradient(
                                        listOf(Violet, Green))))
                            }
                            Text("${mission.progress}/${mission.goal} · " +
                                "+${mission.reward} Dimen", color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(onClick = {
                            if (Dimen.claimMission(store, mission)) {
                                walletTick++; say("+${mission.reward} Dimen")
                            }
                        }, enabled = !mission.claimed &&
                            mission.progress >= mission.goal,
                            colors = ButtonDefaults.buttonColors(containerColor = Green,
                                contentColor = Color.Black,
                                disabledContainerColor = Card2,
                                disabledContentColor = Muted),
                            shape = RoundedCornerShape(12.dp)) {
                            Text(if (mission.claimed) "Feita" else "Pegar")
                        }
                    }
                }
                // passe Dimension
                Spacer(Modifier.height(10.dp))
                Text("Passe Dimension", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(if (Skins.passPremium(store)) "Premium ativo: recompensas dobradas"
                    else "Premium por 200 Dimen: recompensas extras em cada nivel",
                    color = Muted, fontSize = 12.sp)
                if (!Skins.passPremium(store)) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        if (Skins.buyPass(store)) { walletTick++; say("Passe premium ativo") }
                        else say("Dimen insuficiente (200)")
                    }, colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706)),
                        shape = RoundedCornerShape(14.dp)) { Text("Comprar passe — 200") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Skins.passTiers.forEachIndexed { tier, need ->
                        val reached = Dimen.lifetimeEarned(store) >= need
                        Surface(shape = RoundedCornerShape(14.dp),
                            color = if (reached) Card2 else Card,
                            modifier = Modifier.clickable(enabled = reached) {
                                val got = Skins.claimPassTier(store, tier)
                                walletTick++
                                say(if (got > 0) "Passe nivel ${tier + 1}: +$got Dimen"
                                    else "Recompensa ja pega")
                            }) {
                            Column(Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(if (reached) Icons.Filled.EmojiEvents
                                    else Icons.Filled.Lock, null,
                                    tint = if (reached) Color(0xFFFACC15) else Muted)
                                Text("Nivel ${tier + 1}", color = Color.White,
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("$need ganhos", color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
                // sorteio semanal
                Text("Sorteio Dimension da semana", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                val ticket = Skins.drawTicket(store)
                Text(if (ticket >= 0)
                    "Teu bilhete: $ticket · numero sorteado: ${Skins.drawWinningNumber()}"
                    else "Bilhete por 10 Dimen. Acerto cheio: 300 Dimen.",
                    color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ticket < 0) Button(onClick = {
                        val n = Skins.buyDrawTicket(store); walletTick++
                        say(if (n >= 0) "Bilhete $n comprado" else "Dimen insuficiente")
                    }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) { Text("Comprar bilhete — 10") }
                    else Button(onClick = {
                        val prize = Skins.claimDrawPrize(store); walletTick++
                        say(if (prize > 0) "Ganhou $prize Dimen no sorteio"
                            else "Sem premio dessa vez")
                    }, colors = ButtonDefaults.buttonColors(containerColor = Green,
                        contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp)) { Text("Conferir premio") }
                }
                // medalhas
                Spacer(Modifier.height(14.dp))
                Text("Medalhas", color = Color.White, fontWeight = FontWeight.Bold,
                    fontSize = 15.sp)
                Row(Modifier.horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dimen.badges(store).forEach { (name, unlocked) ->
                        Surface(shape = RoundedCornerShape(14.dp),
                            color = if (unlocked) Card2 else Card) {
                            Column(Modifier.padding(10.dp).width(92.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(if (unlocked) Icons.Filled.MilitaryTech
                                    else Icons.Filled.Lock, null,
                                    tint = if (unlocked) Color(0xFFFACC15) else Muted)
                                Text(name, color = if (unlocked) Color.White else Muted,
                                    fontSize = 11.sp, maxLines = 2)
                            }
                        }
                    }
                }
                // transferir pra outro perfil
                val others = store.profiles().filter { it.id != store.activeProfile().id }
                if (others.isNotEmpty()) {
                    Text("Transferir Dimen", color = Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        others.forEach { other ->
                            OutlinedButton(onClick = {
                                if (Dimen.transfer(store, other.id, 20)) {
                                    walletTick++; say("20 Dimen pra " + other.name)
                                } else say("Dimen insuficiente")
                            }, shape = RoundedCornerShape(14.dp)) {
                                Text("20 pra " + other.name, color = Color.White)
                            }
                        }
                    }
                }
                // troca de temas entre amigos
                Text("Trocar tema com amigos", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Gera um codigo do teu tema (estilos + skins equipadas) " +
                    "ou cola o codigo de um amigo.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        themeCode = Skins.exportThemeCode(store)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT,
                                "Meu tema do Levyra: $themeCode")
                        }
                        ctx.startActivity(Intent.createChooser(send, "Enviar tema"))
                    }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) { Text("Enviar meu tema") }
                }
                if (themeCode.isNotEmpty())
                    Text(themeCode, color = Muted, fontSize = 10.sp,
                        modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = importCode,
                        onValueChange = { importCode = it }, singleLine = true,
                        placeholder = { Text("Cola o codigo do tema", color = Muted) },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White),
                        modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        say(Skins.importThemeCode(store, importCode)); walletTick++
                    }, colors = ButtonDefaults.buttonColors(containerColor = Green,
                        contentColor = Color.Black),
                        shape = RoundedCornerShape(14.dp)) { Text("Aplicar") }
                }
                // extrato
                Spacer(Modifier.height(14.dp))
                Text("Extrato recente", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp)
                val entries = Dimen.ledger(store).take(8)
                if (entries.isEmpty()) Text("Nada ainda. Canta no karaoke!",
                    color = Muted, fontSize = 12.sp)
                entries.forEach { e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(e.reason, color = Muted, fontSize = 12.sp,
                            modifier = Modifier.weight(1f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text((if (e.delta > 0) "+" else "") + e.delta,
                            color = if (e.delta > 0) Green else Color(0xFFFCA5A5),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Loja de skins
        SectionTitle("Loja de skins")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            var shopTick by remember { mutableStateOf(0) }
            var kindFilter by remember { mutableStateOf("frame") }
            Column(Modifier.padding(18.dp)) {
                Text("Compra com Dimen, coleciona e equipa. " +
                    "Saldo: ${Dimen.balance(store)} Dimen",
                    color = Muted, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("frame" to "Molduras", "bg" to "Fundos vivos",
                        "name" to "Nome", "pet" to "Pets",
                        "sound" to "Sons de play").forEach { (id, label) ->
                        FilterChip(selected = kindFilter == id,
                            onClick = { kindFilter = id }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Violet2,
                                selectedLabelColor = Color.White,
                                containerColor = Card2, labelColor = Muted))
                    }
                }
                val owned = remember(shopTick, Skins.tick) { Skins.owned(store) }
                SkinCatalog.filter { it.kind == kindFilter }.forEach { item ->
                    val isOwned = item.id in owned
                    val isEquipped = Skins.equipped(store, item.kind) == item.id
                    EnterAnim(0) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(
                                listOf(item.colorA, item.colorB))),
                            contentAlignment = Alignment.Center) {
                            Icon(when (item.kind) {
                                "frame" -> Icons.Filled.CropSquare
                                "bg" -> Icons.Filled.Wallpaper
                                "name" -> Icons.Filled.TextFields
                                "pet" -> Icons.Filled.Pets
                                else -> Icons.Filled.MusicNote
                            }, null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, color = Color.White, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold)
                            Text(item.desc, color = Muted, fontSize = 12.sp)
                        }
                        when {
                            isEquipped -> OutlinedButton(onClick = {
                                Skins.unequip(store, item.kind); shopTick++
                                say(item.name + " guardada")
                            }, shape = RoundedCornerShape(12.dp)) {
                                Text("Equipada", color = Green)
                            }
                            isOwned -> Button(onClick = {
                                Skins.equip(store, item); shopTick++
                                say(item.name + " equipada")
                            }, colors = ButtonDefaults.buttonColors(
                                containerColor = Green, contentColor = Color.Black),
                                shape = RoundedCornerShape(12.dp)) { Text("Equipar") }
                            else -> Button(onClick = {
                                if (Skins.buy(store, item)) {
                                    shopTick++; say(item.name + " comprada e equipada")
                                } else say("Dimen insuficiente (" + item.price + ")")
                            }, colors = ButtonDefaults.buttonColors(
                                containerColor = Violet2),
                                shape = RoundedCornerShape(12.dp)) {
                                Text("${item.price} Dimen")
                            }
                        }
                    }
                    }
                }
                Text("Colecao: ${owned.size}/${SkinCatalog.size} skins",
                    color = Muted, fontSize = 12.sp)
            }
        }

        // Aparencia: estilos de player/mini player + biblioteca em grade
        SectionTitle("Aparencia")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            var playerStyle by remember { mutableStateOf(store.playerStyle()) }
            var miniStyle by remember { mutableStateOf(store.miniStyle()) }
            var gridOn by remember { mutableStateOf(store.libraryGrid()) }
            var pickPlayer by remember { mutableStateOf(false) }
            var pickMini by remember { mutableStateOf(false) }
            Column(Modifier.padding(18.dp)) {
                Row(Modifier.fillMaxWidth().clickable { pickPlayer = true }
                    .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Palette, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Estilo do player", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(styleDef(playerStyle, PlayerStyles).name + " — " +
                            styleDef(playerStyle, PlayerStyles).desc,
                            color = Muted, fontSize = 13.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
                Row(Modifier.fillMaxWidth().clickable { pickMini = true }
                    .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ViewAgenda, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Estilo do mini player", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(styleDef(miniStyle, MiniStyles).name + " — a barrinha " +
                            "de baixo enquanto escolhe musica",
                            color = Muted, fontSize = 13.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.GridView, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Biblioteca em quadrados", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Grade bonitinha em vez de lista",
                            color = Muted, fontSize = 13.sp)
                    }
                    Switch(checked = gridOn, onCheckedChange = {
                        gridOn = it; store.setLibraryGrid(it)
                    }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White,
                        checkedTrackColor = Violet2))
                }
                if (pickPlayer) StylePickerDialog("Estilo do player", PlayerStyles,
                    playerStyle, onPick = {
                        playerStyle = it; store.setPlayerStyle(it); pickPlayer = false
                        say("Player: " + styleDef(it, PlayerStyles).name)
                    }, onDismiss = { pickPlayer = false })
                if (pickMini) StylePickerDialog("Estilo do mini player", MiniStyles,
                    miniStyle, onPick = {
                        miniStyle = it; store.setMiniStyle(it); pickMini = false
                        say("Mini player: " + styleDef(it, MiniStyles).name)
                    }, onDismiss = { pickMini = false })
            }
        }

        // Anuncios dos apps da Dimension (fonte editavel)
        SectionTitle("Anuncios Dimension")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            var adsOn by remember { mutableStateOf(store.adsEnabled()) }
            var manifestUrl by remember { mutableStateOf(store.adsManifestUrl()) }
            var adsBusy by remember { mutableStateOf(false) }
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Campaign, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Anuncios dos apps Dimension", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Um anuncio aleatorio (Violet.Play, Retro, Tempo " +
                            "Browser...) quando a playlist acaba. Com botao de pular.",
                            color = Muted, fontSize = 13.sp)
                    }
                    Switch(checked = adsOn, onCheckedChange = {
                        adsOn = it; store.setAdsEnabled(it)
                        say(if (it) "Anuncios Dimension ligados"
                            else "Anuncios Dimension desligados")
                    }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White,
                        checkedTrackColor = Violet2))
                }
                Spacer(Modifier.height(12.dp))
                Text("Fonte dos anuncios (manifesto JSON editavel)",
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Troca a URL ou edita o arquivo no site pra mudar os " +
                    "anuncios sem atualizar o app.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = manifestUrl,
                    onValueChange = { manifestUrl = it }, singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Violet, unfocusedBorderColor = Card2,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { scope.launch {
                        adsBusy = true
                        store.setAdsManifestUrl(manifestUrl)
                        try {
                            val n = Ads.refreshManifest(store)
                            say("Fonte atualizada: $n anuncios")
                        } catch (e: Exception) {
                            say("Nao consegui ler a fonte (uso os embutidos): " +
                                (e.message ?: "erro"))
                        }
                        adsBusy = false
                    } }, enabled = !adsBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) {
                        Text(if (adsBusy) "Buscando…" else "Salvar e atualizar")
                    }
                    OutlinedButton(onClick = {
                        manifestUrl = DEFAULT_ADS_MANIFEST
                        store.setAdsManifestUrl(DEFAULT_ADS_MANIFEST)
                        store.remove("adsManifestCache")
                        say("Fonte padrao restaurada")
                    }, shape = RoundedCornerShape(14.dp)) {
                        Text("Padrao", color = Muted)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { Ads.playNow(store) },
                    shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Color.White,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ouvir um anuncio agora", color = Color.White)
                }
            }
        }

        // Estatisticas + widgets
        SectionTitle("Teu Levyra")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            Column(Modifier.padding(18.dp)) {
                val top = store.topSongs(3)
                Text("${store.totalPlays()} plays · ${store.favorites().size} " +
                    "favoritos · ${store.downloads().size} downloads · " +
                    "${store.localPlaylists().size} playlists",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (top.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    top.forEachIndexed { i, (s, count) ->
                        Text("${i + 1}. ${s.title} — ${count}x",
                            color = Muted, fontSize = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(12.dp))
                var autoDl by remember {
                    mutableStateOf(store.getString("autoDownloadFavs") == "1") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Download, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Baixar favoritos sozinho", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Favoritou, baixou pra ouvir offline",
                            color = Muted, fontSize = 13.sp)
                    }
                    Switch(checked = autoDl, onCheckedChange = {
                        autoDl = it
                        store.putString("autoDownloadFavs", if (it) "1" else "0")
                        if (it) scope.launch {
                            store.favorites().filter { !store.isDownloaded(it.id) }
                                .forEach { fav ->
                                    try {
                                        Api.downloadTo(store, fav,
                                            store.downloadFile(fav.id)) {}
                                        store.addDownloadMeta(fav)
                                    } catch (e: Exception) {}
                                }
                            say("Favoritos baixados")
                        }
                    }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White,
                        checkedTrackColor = Violet2))
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Widgets, null, tint = Violet)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Widgets na tela inicial", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Segura um espaco vazio da tela inicial > Widgets > " +
                            "Levyra: tocando agora, controles e atalhos.",
                            color = Muted, fontSize = 13.sp)
                    }
                }
            }
        }

        SectionTitle("Notificacao de musica")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            var notifTick by remember { mutableStateOf(0) }
            val notifOn = remember(notifTick) {
                androidx.core.app.NotificationManagerCompat.from(ctx)
                    .areNotificationsEnabled() }
            val notifLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()) { notifTick++ }
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, null,
                    tint = if (notifOn) Green else Color(0xFFFCA5A5))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (notifOn) "Tocando agora ligado"
                        else "Tocando agora desligado",
                        color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = 15.sp)
                    Text("Notificacao com controles na tela de bloqueio e " +
                        "no notch do aparelho.", color = Muted, fontSize = 13.sp)
                }
                if (!notifOn) Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS)
                    else ctx.startActivity(Intent(
                        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,
                            ctx.packageName))
                }, colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                    shape = RoundedCornerShape(14.dp)) { Text("Ligar") }
            }
        }

        SectionTitle("Canvas")
        Surface(Modifier.padding(horizontal = 16.dp), shape = RoundedCornerShape(20.dp),
            color = Card) {
            var canvasOn by remember { mutableStateOf(store.canvasEnabled()) }
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, null, tint = Violet)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Arte animada no player", color = Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Capa viva, aurora e visualizador atras da musica. " +
                        "Desliga se pesar no aparelho.", color = Muted, fontSize = 13.sp)
                }
                Switch(checked = canvasOn, onCheckedChange = {
                    canvasOn = it; store.setCanvasEnabled(it)
                    say(if (it) "Canvas ligado" else "Canvas desligado")
                }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White,
                    checkedTrackColor = Violet2))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Levyra mobile 1.3.2 · Dimension", color = Muted, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(30.dp))
    }
}

data class LyricLine(val timeMs: Long, val text: String)

fun parseLyrics(synced: String, plain: String): List<LyricLine> {
    val out = ArrayList<LyricLine>()
    val re = Regex("""\[(\d+):(\d+)(?:[.:](\d+))?]""")
    synced.lines().forEach { line ->
        val m = re.find(line) ?: return@forEach
        val text = line.replace(re, "").trim()
        if (text.isEmpty()) return@forEach
        val ms = m.groupValues[1].toLong() * 60000 + m.groupValues[2].toLong() * 1000 +
            (m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0)
        out.add(LyricLine(ms, text))
    }
    if (out.isNotEmpty()) return out.sortedBy { it.timeMs }
    return plain.lines().filter { it.isNotBlank() }.map { LyricLine(-1, it.trim()) }
}

// Fundo sem canvas: imagem estatica da capa, escurecida, atras de tudo.
// A capa de verdade continua visivel na arte do player, na frente.
@Composable
fun StaticCoverBackground(song: Song, background: Color = Bg) {
    Box(Modifier.fillMaxSize()) {
        if (song.thumb.isNotEmpty()) {
            AsyncImage(song.thumb.replace("w120-h120", "w544-h544"), null,
                Modifier.fillMaxSize().graphicsLayer { alpha = 0.5f },
                contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(
                Color.Black.copy(alpha = 0.25f), Color.Transparent,
                background.copy(alpha = 0.55f),
                background.copy(alpha = 0.92f)))))
    }
}

// Canvas visual: arte animada gerada no aparelho a partir da capa.
// NADA de videoclipe — capa viva (zoom/pan lento), aurora, particulas,
// aneis e visualizador. Estilo muda por musica (hash do id).
@Composable
fun CanvasArt(song: Song, playing: Boolean, dimmed: Boolean,
              cover: CoverPalette? = null) {
    val style = ((song.id.hashCode() % 3) + 3) % 3
    val energy by animateFloatAsState(if (playing) 1f else 0.25f,
        tween(700, easing = FastOutSlowInEasing), label = "canvas-energy")
    val dim by animateFloatAsState(if (dimmed) 0.45f else 1f,
        tween(450), label = "canvas-dim")
    val transition = rememberInfiniteTransition(label = "canvas")
    val phase by transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "phase")
    val breathe by transition.animateFloat(0f, 1f,
        infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse), label = "breathe")
    val palette = if (cover != null) listOf(cover.accent, cover.accent2, cover.lyric)
    else when (style) {
        0 -> listOf(Violet, Green, Color(0xFFEC4899))
        1 -> listOf(Color(0xFF38BDF8), Violet, Green)
        else -> listOf(Color(0xFFF59E0B), Color(0xFFEC4899), Violet)
    }
    Box(Modifier.fillMaxSize()) {
        if (song.thumb.isNotEmpty()) {
            AsyncImage(song.thumb.replace("w120-h120", "w544-h544"), null,
                Modifier.fillMaxSize().graphicsLayer {
                    val zoom = 1.18f + breathe * 0.30f * energy
                    scaleX = zoom; scaleY = zoom
                    translationX = sin(phase * 2 * PI).toFloat() * 90f * energy
                    translationY = cos(phase * 2 * PI).toFloat() * 64f * energy
                    rotationZ = sin(phase * 2 * PI).toFloat() * 4f * energy
                    alpha = 0.62f * dim
                }, contentScale = ContentScale.Crop)
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            // aurora: manchas de cor vagando
            palette.forEachIndexed { i, color ->
                val cx = w * (0.22f + 0.28f * i) +
                    sin((phase + i * 0.33f) * 2 * PI).toFloat() * w * 0.20f * energy
                val cy = h * (0.20f + 0.16f * i) +
                    cos((phase * 0.8f + i * 0.4f) * 2 * PI).toFloat() * h * 0.14f * energy
                val r = w * (0.55f + breathe * 0.16f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(color.copy(alpha = 0.50f * dim * energy),
                            Color.Transparent),
                        center = Offset(cx, cy), radius = r),
                    radius = r, center = Offset(cx, cy))
            }
            // aneis pulsando do centro
            for (ring in 0..2) {
                val p = (phase * 3f + ring / 3f) % 1f
                drawCircle(
                    color = palette[ring].copy(alpha = (1f - p) * 0.40f * dim * energy),
                    radius = w * (0.16f + p * 0.42f),
                    center = Offset(w / 2f, h * 0.38f),
                    style = Stroke(width = 5f))
            }
            // particulas subindo (posicoes fixas por musica)
            val seed = song.id.hashCode()
            for (i in 0 until 80) {
                val rnd = ((seed * 31 + i * 2654435761L) % 1000).toFloat() / 1000f
                val rnd2 = ((seed * 17 + i * 40503L) % 1000).toFloat() / 1000f
                val x = (rnd * 1.7f % 1f) * w +
                    sin((phase * 4f + i) * 2 * PI).toFloat() * 30f * energy
                val y = h - ((phase * (0.6f + rnd2 * 0.9f) + rnd) % 1f) * h
                val tw = 0.35f + 0.65f *
                    (0.5f + 0.5f * sin((phase * 6f + i * 1.7f) * 2 * PI).toFloat())
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f * tw * dim * energy),
                    radius = 2.4f + rnd2 * 4.4f, center = Offset(x, y))
            }
            // visualizador embaixo
            val bars = 28
            val barW = w / (bars * 1.7f)
            for (i in 0 until bars) {
                val v = 0.18f + 0.82f * energy *
                    (0.5f + 0.5f * sin((phase * 14f + i * 0.85f) * 2 * PI).toFloat()) *
                    (0.55f + 0.45f * sin((phase * 4f + i * 0.31f) * 2 * PI).toFloat())
                val bh = h * 0.24f * v
                val x = w * 0.06f + i * (w * 0.88f / bars)
                drawRoundRect(
                    color = palette[i % palette.size].copy(alpha = 0.60f * dim),
                    topLeft = Offset(x, h - bh),
                    size = androidx.compose.ui.geometry.Size(barW, bh),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f))
            }
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(
                Color.Black.copy(alpha = 0.08f), Color.Transparent,
                (cover?.background ?: Bg).copy(alpha = 0.45f),
                (cover?.background ?: Bg).copy(alpha = 0.85f)))))
    }
}

// PlayerView com TextureView (surface_type no XML; setSurfaceType e
// privado no media3). TextureView nao fura por cima do Compose, entao
// capa e controles ficam na frente do canvas/video.
fun texturePlayerView(c: android.content.Context): PlayerView =
    android.view.LayoutInflater.from(c)
        .inflate(R.layout.player_texture, null) as PlayerView

// Canvas de verdade: video curto mudo em loop atras dos controles.
@Composable
fun CanvasVideo(url: String, playing: Boolean, dimmed: Boolean,
                background: Color = Bg) {
    val ctx = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(ctx).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ALL
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(url) { onDispose { player.release() } }
    LaunchedEffect(playing) { player.playWhenReady = playing }
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { c ->
            texturePlayerView(c).apply {
                this.player = player
                useController = false
                // TextureView (XML): SurfaceView desenhava por cima da
                // capa do player e a foto da musica sumia com canvas
                resizeMode = androidx.media3.ui.AspectRatioFrameLayout
                    .RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        }, modifier = Modifier.fillMaxSize().graphicsLayer {
            alpha = if (dimmed) 0.35f else 0.85f
        })
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(
                Color.Black.copy(alpha = 0.25f), Color.Transparent,
                background.copy(alpha = 0.55f),
                background.copy(alpha = 0.9f)))))
    }
}

fun parseDurationMs(text: String): Long {
    val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
        2 -> (parts[0] * 60 + parts[1]) * 1000
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000
        else -> 0
    }
}

// Barra de progresso propria (a do Material quebrava no POCO: traco solto,
// trilho sem preenchimento). Trilho + preenchimento + bolinha, toque e
// arraste pra buscar.
@Composable
fun ProgressBar(pos: Long, dur: Long, accent: Color = Violet,
                accent2: Color = Green, onSeek: (Long) -> Unit) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val fraction = dragFraction ?: if (dur > 0)
        (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val shownPos = if (dragFraction != null && dur > 0)
        (dragFraction!! * dur).toLong() else pos
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(30.dp)
            .pointerInput(dur) {
                if (dur <= 0) return@pointerInput
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width).coerceIn(0f, 1f)
                        .let { (it * dur).toLong() })
                }
            }
            .pointerInput(dur) {
                if (dur <= 0) return@pointerInput
                detectDragGestures(
                    onDragStart = { dragFraction =
                        (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        dragFraction?.let { onSeek((it * dur).toLong()) }
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null }
                ) { change, _ ->
                    dragFraction = (change.position.x / size.width)
                        .coerceIn(0f, 1f)
                }
            }, contentAlignment = Alignment.CenterStart) {
            val width = maxWidth
            Box(Modifier.fillMaxWidth().height(5.dp)
                .clip(RoundedCornerShape(3.dp)).background(Card2))
            Box(Modifier.width(width * fraction).height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Brush.horizontalGradient(listOf(accent, accent2))))
            Box(Modifier.offset(x = (width - 16.dp) * fraction)
                .size(16.dp).clip(CircleShape).background(Color.White))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtMs(shownPos), color = Muted, fontSize = 12.sp)
            Text(fmtMs(dur), color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun PlayerScreen(store: Store, onClose: () -> Unit, say: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = PlayerController.current
    var pos by remember { mutableStateOf(0L) }
    var dur by remember { mutableStateOf(0L) }
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var favTick by remember { mutableStateOf(0) }
    var downloading by remember { mutableStateOf<Int?>(null) }
    var canvasOn by remember { mutableStateOf(store.canvasEnabled()) }
    var showVideo by remember { mutableStateOf(false) }
    var canvasUrl by remember { mutableStateOf<String?>(null) }
    var styleId by remember { mutableStateOf(store.playerStyle()) }
    var showStylePicker by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    val styleDef = styleDef(styleId, PlayerStyles)
    val cover = rememberCoverPalette(s, styleDef)
    val effectiveStyle = styleDef.copy(accent = cover.accent, accent2 = cover.accent2)
    var karaokeResult by remember { mutableStateOf<String?>(null) }
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            KaraokeScorer.lyricTimes = lyrics.map { it.timeMs }.filter { it >= 0 }
            if (!KaraokeScorer.start(ctx)) say("Nao consegui abrir o microfone")
            else say("Canta! Valendo Dimen")
        } else say("Sem microfone nao tem karaoke")
    }
    DisposableEffect(s?.id) {
        onDispose { if (KaraokeScorer.active) KaraokeScorer.stop() }
    }
    LaunchedEffect(s?.id, canvasOn) {
        canvasUrl = null
        if (canvasOn && s != null) {
            canvasUrl = try { CanvasResolver.resolve(s) }
                catch (e: Exception) { null }
        }
    }
    // pre-busca o clipe oficial em segundo plano: o botao de video
    // abre quase na hora, sem dois carregamentos
    LaunchedEffect(s?.id) {
        if (s != null) { delay(3000); Api.prefetchVideo(store, s) }
    }

    LaunchedEffect(PlayerController.index, PlayerController.queue) {
        lyrics = emptyList()
        if (showLyrics && s != null) {
            lyricsLoading = true
            try {
                val (synced, plain) = Api.lyrics(s)
                lyrics = parseLyrics(synced, plain)
            } catch (e: Exception) { lyrics = emptyList() }
            lyricsLoading = false
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            pos = PlayerController.position()
            dur = PlayerController.duration().takeIf { it > 0 }
                ?: PlayerController.current?.let { parseDurationMs(it.duration) } ?: 0
            delay(500)
        }
    }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(cover.background, Bg)))) {
        LiveBackground(store, PlayerController.playing)
        if (s != null) {
            // sem canvas: fundo com a imagem estatica da capa
            AnimatedVisibility(visible = !canvasOn && styleId != "canvas",
                enter = fadeIn(tween(700)), exit = fadeOut(tween(450))) {
                StaticCoverBackground(s, cover.background)
            }
            AnimatedVisibility(visible = canvasOn || styleId == "canvas",
                enter = fadeIn(tween(700)) + scaleIn(tween(900), initialScale = 1.06f),
                exit = fadeOut(tween(450))) {
                if (canvasUrl != null) {
                    CanvasVideo(canvasUrl!!, PlayerController.playing,
                        showLyrics || showQueue, cover.background)
                } else {
                    CanvasArt(s, PlayerController.playing,
                        showLyrics || showQueue, cover)
                }
            }
        }
        if (s == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text("Nada tocando", color = Muted)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onClose) { Text("Voltar") }
            }
            return@Box
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, "fechar", tint = Color.White)
                }
                Text(if (PlayerController.radioMode) "Radio" else "Tocando agora",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { showStylePicker = true }) {
                    Icon(Icons.Filled.Palette, "estilo do player", tint = cover.accent2)
                }
                IconButton(onClick = { showQueue = !showQueue; if (showQueue) showLyrics = false }) {
                    Icon(Icons.Filled.QueueMusic, "fila",
                        tint = if (showQueue) cover.accent2 else Color.White)
                }
                IconButton(onClick = { showOptions = true }) {
                    Icon(Icons.Filled.MoreVert, "opcoes", tint = Color.White)
                }
            }
            if (showQueue) {
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(PlayerController.queue) { i, q ->
                        SongRow(store, q, { PlayerController.jumpTo(i) }, say,
                            animIndex = i, trailing = {
                                Row {
                                    IconButton(onClick = {
                                        PlayerController.moveInQueue(i, i - 1)
                                    }, enabled = i > 0) {
                                        Icon(Icons.Filled.KeyboardArrowUp, "subir",
                                            tint = Muted) }
                                    IconButton(onClick = {
                                        PlayerController.moveInQueue(i, i + 1)
                                    }, enabled = i < PlayerController.queue.size - 1) {
                                        Icon(Icons.Filled.KeyboardArrowDown, "descer",
                                            tint = Muted) }
                                    IconButton(onClick = {
                                        PlayerController.removeFromQueue(i)
                                        say("Saiu da fila") }) {
                                        Icon(Icons.Filled.Close, "tirar", tint = Muted) }
                                }
                            })
                    }
                }
            } else if (showLyrics) {
                Column(Modifier.weight(1f).fillMaxWidth()) {
                    // Karaoke com microfone: pontuacao ao vivo valendo Dimen
                    Surface(shape = RoundedCornerShape(18.dp),
                        color = cover.background.copy(alpha = 0.88f),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Row(Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (!KaraokeScorer.active) {
                                FilledIconButton(onClick = {
                                    KaraokeScorer.lyricTimes =
                                        lyrics.map { it.timeMs }.filter { it >= 0 }
                                    val micOk = try {
                                        ctx.checkSelfPermission(
                                            android.Manifest.permission.RECORD_AUDIO) ==
                                            PackageManager.PERMISSION_GRANTED
                                    } catch (e: Exception) { false }
                                    if (!micOk) micLauncher.launch(
                                        android.Manifest.permission.RECORD_AUDIO)
                                    else if (KaraokeScorer.start(ctx))
                                        say("Canta! Valendo Dimen")
                                    else say("Nao consegui abrir o microfone")
                                }, colors = IconButtonDefaults
                                    .filledIconButtonColors(containerColor = cover.accent,
                                        contentColor = Color.White)) {
                                    Icon(Icons.Filled.Mic, "karaoke")
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Karaoke valendo Dimen", color = Color.White,
                                        fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Canta junto e ganha pontos " +
                                        "(ate 3x por dia, x2 no fim de semana)",
                                        color = Muted, fontSize = 12.sp)
                                }
                                DimenChip(store)
                            } else {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${KaraokeScorer.score} pts",
                                            color = cover.accent2, fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(10.dp))
                                        if (KaraokeScorer.combo >= 10)
                                            Text("combo x${KaraokeScorer.combo / 10 + 1}",
                                                color = Color(0xFFFACC15),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(10.dp))
                                        Text(if (KaraokeScorer.singing) "cantando"
                                            else "…", color = Muted, fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Box(Modifier.fillMaxWidth().height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Card2)) {
                                        val lvl by animateFloatAsState(
                                            KaraokeScorer.level, tween(120),
                                            label = "mic-level")
                                        Box(Modifier.fillMaxWidth(lvl)
                                            .fillMaxHeight()
                                            .background(Brush.horizontalGradient(
                                                listOf(cover.accent, cover.accent2))))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Button(onClick = {
                                    val finalScore = KaraokeScorer.stop()
                                    val sung = KaraokeScorer.secondsSung
                                    val earned = if (sung >= 15)
                                        Dimen.awardKaraoke(store, s, finalScore) else 0
                                    karaokeResult = "Nota " +
                                        KaraokeScorer.grade(finalScore) + " · " +
                                        finalScore + " pts" +
                                        if (earned > 0) " · +$earned Dimen"
                                        else if (sung < 15)
                                            " · canta pelo menos 15s pra ganhar"
                                        else " · limite de hoje atingido"
                                }, colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFDB2777)),
                                    shape = RoundedCornerShape(14.dp)) {
                                    Text("Terminar")
                                }
                            }
                        }
                    }
                    karaokeResult?.let { result ->
                        Surface(shape = RoundedCornerShape(14.dp),
                            color = cover.background.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                .clickable { karaokeResult = null }) {
                            Text(result, color = Color.White, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp))
                        }
                    }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        lyricsLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            CircularProgressIndicator(color = cover.accent)
                        }
                        lyrics.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Text("Sem letra pra essa musica", color = Muted)
                        }
                        else -> {
                            val currentLine = lyrics.indexOfLast {
                                it.timeMs in 0..pos }
                            val listState = rememberLazyListState()
                            LaunchedEffect(currentLine) {
                                if (currentLine >= 0)
                                    listState.animateScrollToItem(maxOf(0, currentLine - 2))
                            }
                            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 40.dp)) {
                                itemsIndexed(lyrics) { i, line ->
                                    val lineColor by animateColorAsState(when {
                                            i == currentLine -> cover.lyric
                                            line.timeMs >= 0 && line.timeMs < pos ->
                                                Muted.copy(alpha = 0.45f)
                                            else -> Muted
                                        }, tween(350), label = "lyric-color")
                                    val lineScale by animateFloatAsState(
                                        if (i == currentLine) 1.06f else 1f,
                                        spring(dampingRatio = 0.6f, stiffness = 320f),
                                        label = "lyric-scale")
                                    Text(line.text,
                                        color = lineColor,
                                        fontSize = if (i == currentLine) 24.sp else 19.sp,
                                        fontWeight = if (i == currentLine) FontWeight.Bold
                                            else FontWeight.Normal,
                                        modifier = Modifier.fillMaxWidth()
                                            .graphicsLayer {
                                                scaleX = lineScale; scaleY = lineScale
                                                transformOrigin =
                                                    androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                            }
                                            .clickable(enabled = line.timeMs >= 0) {
                                                PlayerController.seekTo(line.timeMs)
                                            }
                                            .padding(vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()
                    .pointerInput(s.id) {
                        var totalX = 0f
                        detectDragGestures(
                            onDragStart = { totalX = 0f },
                            onDragEnd = {
                                if (totalX < -140f) PlayerController.next()
                                else if (totalX > 140f) PlayerController.prev()
                            }) { _, drag -> totalX += drag.x }
                    }
                    .pointerInput(s.id) {
                        detectTapGestures(onDoubleTap = { offset ->
                            val delta = if (offset.x < size.width / 2) -10000L
                                else 10000L
                            PlayerController.seekTo(
                                maxOf(0L, PlayerController.position() + delta))
                            say(if (delta < 0) "-10s" else "+10s")
                        })
                    }) {
                    PlayerArtwork(styleId, s, PlayerController.playing, effectiveStyle)
                }
            }
            AnimatedContent(targetState = s.id, label = "player-title",
                transitionSpec = {
                    (fadeIn(tween(300)) + slideInVertically(
                        tween(380, easing = FastOutSlowInEasing)) { it / 2 })
                        .togetherWith(fadeOut(tween(180)) +
                            slideOutVertically(tween(240)) { -it / 2 })
                }) {
                Column {
                    Text(s.title, color = Color.White, fontSize = 22.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    // tocar no nome do artista abre a pagina dele
                    val openArtist = LocalOpenArtist.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(artistNameOf(s),
                            color = cover.lyric.copy(alpha = 0.85f),
                            fontSize = 15.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = openArtist != null) {
                                    openArtist?.invoke(artistRefOf(s)) }
                                .padding(vertical = 4.dp, horizontal = 2.dp))
                        Icon(Icons.Filled.ChevronRight, "pagina do artista",
                            tint = cover.lyric.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp))
                    }
                }
            }
            PlayerController.error?.let {
                Text(it, color = Color(0xFFFCA5A5), fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
            ProgressBar(pos, dur, cover.accent, cover.accent2) { PlayerController.seekTo(it) }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { PlayerController.toggleShuffle() }) {
                    Icon(Icons.Filled.Shuffle, "aleatorio",
                        tint = if (PlayerController.shuffle) cover.accent2 else Muted)
                }
                IconButton(onClick = { PlayerController.prev() },
                    modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.SkipPrevious, "anterior", tint = Color.White,
                        modifier = Modifier.size(40.dp))
                }
                val playScale by animateFloatAsState(
                    if (PlayerController.playing) 1.06f else 1f,
                    spring(dampingRatio = 0.45f, stiffness = 380f), label = "play-scale")
                FilledIconButton(onClick = { PlayerController.toggle() },
                    modifier = Modifier.size(72.dp).graphicsLayer {
                        scaleX = playScale; scaleY = playScale },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = cover.accent,
                        contentColor = if (cover.accent.red * 0.299f +
                                cover.accent.green * 0.587f +
                                cover.accent.blue * 0.114f > 0.62f)
                            Color.Black else Color.White)) {
                    AnimatedContent(targetState = PlayerController.playing,
                        label = "play-icon",
                        transitionSpec = {
                            (fadeIn(tween(160)) + scaleIn(
                                spring(dampingRatio = 0.45f, stiffness = 520f),
                                initialScale = 0.5f)).togetherWith(
                                fadeOut(tween(120)) +
                                    scaleOut(tween(120), targetScale = 0.5f))
                        }) { playing ->
                        if (PlayerController.buffering)
                            CircularProgressIndicator(color = cover.lyric,
                                modifier = Modifier.size(32.dp))
                        else Icon(if (playing) Icons.Filled.Pause
                            else Icons.Filled.PlayArrow, "tocar/pausar",
                            modifier = Modifier.size(40.dp))
                    }
                }
                IconButton(onClick = { PlayerController.next() },
                    modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.SkipNext, "proxima", tint = Color.White,
                        modifier = Modifier.size(40.dp))
                }
                IconButton(onClick = { PlayerController.cycleRepeat() }) {
                    Icon(if (PlayerController.repeat == 2) Icons.Filled.RepeatOne
                        else Icons.Filled.Repeat, "repetir",
                        tint = if (PlayerController.repeat > 0) cover.accent2 else Muted)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                val fav = remember(favTick, s.id) { store.isFavorite(s.id) }
                val favPop = remember { Animatable(1f) }
                LaunchedEffect(fav) {
                    if (fav) { favPop.snapTo(1.45f)
                        favPop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 420f)) }
                }
                IconButton(onClick = {
                    val now = store.toggleFavorite(s); favTick++
                    say(if (now) "Favoritada" else "Saiu dos favoritos")
                    if (store.ytAuth() != null) scope.launch {
                        try { Api.like(store, s.id, now) } catch (e: Exception) {}
                    }
                    scope.launch { try { Dimension.sync(store) } catch (e: Exception) {} }
                }) {
                    Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "favoritar", tint = if (fav) cover.accent else Color.White,
                        modifier = Modifier.graphicsLayer {
                            scaleX = favPop.value; scaleY = favPop.value })
                }
                IconButton(onClick = {
                    showLyrics = !showLyrics; if (showLyrics) showQueue = false
                    if (showLyrics && lyrics.isEmpty()) scope.launch {
                        lyricsLoading = true
                        try {
                            val (synced, plain) = Api.lyrics(s)
                            lyrics = parseLyrics(synced, plain)
                        } catch (e: Exception) { lyrics = emptyList() }
                        lyricsLoading = false
                    }
                }) {
                    Icon(Icons.Filled.Lyrics, "letra",
                        tint = if (showLyrics) cover.lyric else Color.White)
                }
                IconButton(onClick = {
                    PlayerController.playList(ctx, listOf(s), 0, radio = true)
                    say("Radio desta musica")
                }) { Icon(Icons.Filled.Radio, "radio", tint = Color.White) }
                IconButton(onClick = { showVideo = true }) {
                    Icon(Icons.Filled.Movie, "ver o clipe", tint = Color.White)
                }
                IconButton(onClick = {
                    canvasOn = !canvasOn
                    store.setCanvasEnabled(canvasOn)
                    say(if (canvasOn) "Canvas ligado" else "Canvas desligado")
                }) {
                    Icon(Icons.Filled.AutoAwesome, "canvas",
                        tint = if (canvasOn) cover.accent2 else Muted)
                }
                if (store.isDownloaded(s.id)) {
                    Icon(Icons.Filled.DownloadDone, "baixada", tint = cover.accent2,
                        modifier = Modifier.padding(12.dp))
                } else if (downloading != null) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        if ((downloading ?: 0) <= 0)
                            CircularProgressIndicator(color = cover.accent,
                                modifier = Modifier.size(26.dp))
                        else {
                            CircularProgressIndicator(
                                progress = { (downloading ?: 0) / 100f }, color = cover.accent,
                                modifier = Modifier.size(34.dp))
                            Text("${downloading}%", color = Color.White, fontSize = 9.sp)
                        }
                    }
                } else {
                    IconButton(onClick = { scope.launch {
                        downloading = 0
                        try {
                            Api.downloadTo(store, s, store.downloadFile(s.id)) { downloading = it }
                            store.addDownloadMeta(s); say("Baixada pra ouvir offline")
                        } catch (e: Exception) { say(e.message ?: "download falhou") }
                        downloading = null
                    } }) { Icon(Icons.Filled.Download, "baixar", tint = Color.White) }
                }
            }
        }
        FrameOverlay(store)
        PetView(store, PlayerController.playing,
            Modifier.align(Alignment.BottomEnd)
                .navigationBarsPadding().padding(end = 14.dp, bottom = 120.dp))
        if (showStylePicker) {
            StylePickerDialog("Estilo do player", PlayerStyles, styleId,
                onPick = { picked ->
                    styleId = picked; store.setPlayerStyle(picked)
                    showStylePicker = false
                    say("Estilo: " + styleDef(picked, PlayerStyles).name)
                }, onDismiss = { showStylePicker = false })
        }
        if (showOptions) {
            PlayerOptionsDialog(store, s, say) { showOptions = false }
        }
        AnimatedVisibility(visible = showVideo,
            enter = fadeIn(tween(300)) + slideInVertically(
                tween(440, easing = FastOutSlowInEasing)) { it / 3 } +
                scaleIn(tween(440, easing = FastOutSlowInEasing), initialScale = 0.94f),
            exit = fadeOut(tween(240)) + slideOutVertically(tween(320)) { it / 3 }) {
            VideoScreen(store, s, onClose = { showVideo = false }, say = say)
        }
    }
}

// Pagina do artista: foto, seguidores, seguir (conta do YouTube deste
// perfil), top musicas, albuns e relacionados. Abre pelo nome do
// artista em qualquer lugar e pelo resultado de artista na busca.
@Composable
fun ArtistScreen(store: Store, ref: ArtistRef, onBack: () -> Unit,
                 onOpenPlayer: () -> Unit, say: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf<ArtistPage?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var subscribed by remember { mutableStateOf<Boolean?>(null) }
    var descOpen by remember { mutableStateOf(false) }
    val openArtist = LocalOpenArtist.current
    val openCollection = LocalOpenCollection.current
    LaunchedEffect(ref.browseId, ref.name) {
        loading = true; error = null
        try {
            var browseId = ref.browseId
            if (!browseId.startsWith("UC") && !browseId.startsWith("MPLA")) {
                // sem id do artista: acha pelo nome na busca de artistas
                val found = Api.search(ref.name).second
                browseId = (found.firstOrNull {
                    it.title.equals(ref.name, true) } ?: found.firstOrNull())
                    ?.browseId ?: ""
            }
            if (browseId.isEmpty())
                throw Exception("Nao achei a pagina de ${ref.name}")
            val p = Api.artist(store, browseId)
            page = p; subscribed = p.subscribed
        } catch (e: Exception) {
            error = e.message ?: "nao consegui abrir o artista"
        }
        loading = false
    }
    Column(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF1E0A3C), Bg, Bg)))
        .navigationBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when {
                loading -> Column(Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = Violet)
                    Spacer(Modifier.height(14.dp))
                    Text("Abrindo ${ref.name}…", color = Muted, fontSize = 14.sp)
                }
                error != null || page == null -> Column(Modifier.fillMaxSize()
                    .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Text(error ?: "Artista nao encontrado", color = Color.White,
                        fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onBack,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Violet2)) { Text("Voltar") }
                }
                else -> {
                    val p = page!!
                    LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            Box(Modifier.fillMaxWidth().height(250.dp)) {
                                val banner = p.banner.ifEmpty { p.photo }
                                    .ifEmpty { ref.thumb }
                                if (banner.isNotEmpty())
                                    AsyncImage(banner, null, Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(listOf(
                                        Color.Black.copy(alpha = 0.35f),
                                        Color.Transparent, Bg))))
                                Column(Modifier.align(Alignment.BottomStart)
                                    .padding(start = 20.dp, end = 20.dp,
                                        bottom = 14.dp)) {
                                    if (p.photo.isNotEmpty())
                                        AsyncImage(p.photo, null,
                                            Modifier.size(84.dp).clip(CircleShape)
                                                .border(3.dp, Violet, CircleShape),
                                            contentScale = ContentScale.Crop)
                                    Spacer(Modifier.height(8.dp))
                                    Text(p.name.ifEmpty { ref.name },
                                        color = Color.White, fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis)
                                    if (p.subscribers.isNotEmpty())
                                        Text(p.subscribers + " seguidores",
                                            color = Muted, fontSize = 13.sp)
                                }
                            }
                        }
                        item {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = {
                                    if (p.topSongs.isNotEmpty())
                                        PlayerController.playList(ctx, p.topSongs, 0)
                                    else say("Sem musicas pra tocar")
                                }, colors = ButtonDefaults.buttonColors(
                                    containerColor = Green, contentColor = Color.Black),
                                    shape = RoundedCornerShape(999.dp)) {
                                    Icon(Icons.Filled.PlayArrow, null,
                                        modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tocar", fontWeight = FontWeight.Bold)
                                }
                                FilledIconButton(onClick = {
                                    if (p.topSongs.isNotEmpty()) {
                                        PlayerController.playList(ctx,
                                            p.topSongs.shuffled(), 0)
                                        say("Aleatorio do artista")
                                    }
                                }, colors = IconButtonDefaults
                                    .filledIconButtonColors(containerColor = Card2,
                                        contentColor = Color.White)) {
                                    Icon(Icons.Filled.Shuffle, "aleatorio")
                                }
                                if (p.channelId.isNotEmpty()) {
                                    val following = subscribed == true
                                    OutlinedButton(onClick = {
                                        if (store.ytAuth() == null) {
                                            say("Conecta o YouTube na Conta pra seguir")
                                        } else scope.launch {
                                            try {
                                                Api.subscribe(store, p.channelId,
                                                    !following)
                                                subscribed = !following
                                                say(if (!following)
                                                    "Seguindo ${p.name}"
                                                    else "Deixou de seguir")
                                            } catch (e: Exception) {
                                                say(e.message ?: "nao deu pra seguir")
                                            }
                                        }
                                    }, shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = if (following) Green
                                                else Color.White)) {
                                        Icon(if (following) Icons.Filled.Check
                                            else Icons.Filled.PersonAdd, null,
                                            modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (following) "Seguindo" else "Seguir")
                                    }
                                }
                            }
                            if (p.description.isNotEmpty()) {
                                Text(p.description, color = Muted, fontSize = 13.sp,
                                    maxLines = if (descOpen) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                        .clickable { descOpen = !descOpen })
                            }
                        }
                        if (p.topSongs.isNotEmpty()) {
                            item { SectionTitle("Top musicas") }
                            itemsIndexed(p.topSongs) { i, s ->
                                SongRow(store, s,
                                    { PlayerController.playList(ctx, p.topSongs, i) },
                                    say, animIndex = i)
                            }
                        }
                        if (p.albums.isNotEmpty()) {
                            item { SectionTitle("Albuns e singles") }
                            item {
                                LazyRow(contentPadding =
                                    PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(12.dp)) {
                                    itemsIndexed(p.albums) { i, a ->
                                        EnterAnim(i) {
                                            Column(Modifier.width(132.dp)
                                                .clickable {
                                                    openCollection?.invoke(a) }) {
                                                Thumb(a.thumb, 132, 16)
                                                Spacer(Modifier.height(6.dp))
                                                Text(a.title, color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis)
                                                Text(a.subtitle, color = Muted,
                                                    fontSize = 12.sp, maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        p.shelves.filter { (name, _) ->
                            !name.contains("Top", true) }.forEach { (name, songs) ->
                            item { SectionTitle(name) }
                            itemsIndexed(songs) { i, s ->
                                SongRow(store, s,
                                    { PlayerController.playList(ctx, songs, i) },
                                    say, animIndex = i)
                            }
                        }
                        if (p.related.isNotEmpty()) {
                            item { SectionTitle("Os fas tambem gostam") }
                            item {
                                LazyRow(contentPadding =
                                    PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(14.dp)) {
                                    itemsIndexed(p.related) { i, a ->
                                        EnterAnim(i) {
                                            Column(Modifier.width(84.dp).clickable {
                                                openArtist?.invoke(ArtistRef(
                                                    a.browseId, a.title, a.thumb)) },
                                                horizontalAlignment =
                                                    Alignment.CenterHorizontally) {
                                                Box(Modifier.size(80.dp)
                                                    .clip(CircleShape)
                                                    .border(2.dp, Violet,
                                                        CircleShape)) {
                                                    Thumb(a.thumb, 80, 40)
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Text(a.title, color = Color.White,
                                                    fontSize = 12.sp, maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(28.dp)) }
                    }
                }
            }
            IconButton(onClick = onBack,
                modifier = Modifier.statusBarsPadding()
                    .padding(start = 8.dp, top = 8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))) {
                Icon(Icons.Filled.ArrowBack, "voltar", tint = Color.White)
            }
        }
        if (PlayerController.current != null)
            MiniPlayer(store, onOpen = onOpenPlayer)
    }
}

// Pagina de album/playlist (da pagina do artista, da busca e da home
// do YouTube conectado): musicas da colecao, tocar tudo ou aleatorio.
@Composable
fun CollectionScreen(store: Store, item: LibItem, onBack: () -> Unit,
                     onOpenPlayer: () -> Unit, say: (String) -> Unit) {
    val ctx = LocalContext.current
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(item.browseId, item.playlistId, item.title) {
        loading = true
        var found: List<Song> = emptyList()
        if (store.ytAuth() != null) {
            try {
                val section = if (item.browseId.startsWith("MPRE") ||
                    item.browseId.startsWith("OLAK")) "album" else "playlist"
                found = Api.lib(store, section, item.browseId,
                    item.playlistId).first
            } catch (e: Exception) { /* cai pra busca */ }
        }
        if (found.isEmpty()) {
            try {
                found = Api.search(item.title + " " + item.subtitle).first
            } catch (e: Exception) { say(e.message ?: "nao consegui abrir") }
        }
        songs = found; loading = false
    }
    Column(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF1E0A3C), Bg, Bg)))
        .navigationBarsPadding()) {
        Box(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Thumb(item.thumb, 180, 20)
                        Spacer(Modifier.height(14.dp))
                        Text(item.title, color = Color.White, fontSize = 24.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        if (item.subtitle.isNotEmpty())
                            Text(item.subtitle, color = Muted, fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                if (songs.isNotEmpty())
                                    PlayerController.playList(ctx, songs, 0)
                                else say("Ainda carregando")
                            }, colors = ButtonDefaults.buttonColors(
                                containerColor = Green, contentColor = Color.Black),
                                shape = RoundedCornerShape(999.dp)) {
                                Icon(Icons.Filled.PlayArrow, null,
                                    modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tocar", fontWeight = FontWeight.Bold)
                            }
                            FilledIconButton(onClick = {
                                if (songs.isNotEmpty()) {
                                    PlayerController.playList(ctx,
                                        songs.shuffled(), 0)
                                    say("Aleatorio ligado")
                                }
                            }, colors = IconButtonDefaults
                                .filledIconButtonColors(containerColor = Card2,
                                    contentColor = Color.White)) {
                                Icon(Icons.Filled.Shuffle, "aleatorio")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if (loading) item {
                    Box(Modifier.fillMaxWidth().padding(36.dp), Alignment.Center) {
                        CircularProgressIndicator(color = Violet) }
                } else if (songs.isEmpty()) item {
                    EmptyText("Nenhuma musica achei nessa colecao.")
                }
                itemsIndexed(songs) { i, s ->
                    SongRow(store, s,
                        { PlayerController.playList(ctx, songs, i) }, say,
                        animIndex = i)
                }
                item { Spacer(Modifier.height(28.dp)) }
            }
            IconButton(onClick = onBack,
                modifier = Modifier.statusBarsPadding()
                    .padding(start = 8.dp, top = 8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))) {
                Icon(Icons.Filled.ArrowBack, "voltar", tint = Color.White)
            }
        }
        if (PlayerController.current != null)
            MiniPlayer(store, onOpen = onOpenPlayer)
    }
}

// Botao de video: acha o CLIPE oficial (o id da faixa e foto estatica
// do YouTube Music), resolve direto do aparelho e toca na proporcao
// real do video. Um carregamento so, do clique ate o primeiro frame.
// A musica pausa e volta ao fechar.
@Composable
fun VideoScreen(store: Store, song: Song, onClose: () -> Unit, say: (String) -> Unit) {
    val ctx = LocalContext.current
    var source by remember { mutableStateOf<VideoSource?>(null) }
    var clip by remember { mutableStateOf<Song?>(null) }
    var failures by remember { mutableStateOf(0) }
    var firstFrame by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var aspect by remember { mutableStateOf(16f / 9f) }
    val wasPlaying = remember { PlayerController.playing }

    val player = remember {
        ExoPlayer.Builder(ctx).build().apply { playWhenReady = true }
    }
    DisposableEffect(Unit) {
        if (wasPlaying && PlayerController.playing) PlayerController.toggle()
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { firstFrame = true }
            override fun onVideoSizeChanged(size: androidx.media3.common.VideoSize) {
                if (size.width > 0 && size.height > 0)
                    aspect = size.width * size.pixelWidthHeightRatio / size.height
            }
            override fun onPlayerError(e: PlaybackException) {
                if (!firstFrame && failures < 2) failures++
                else if (!firstFrame) error = "Nao consegui tocar o clipe dessa musica"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            if (wasPlaying && !PlayerController.playing) PlayerController.toggle()
        }
    }
    // busca o clipe oficial + resolve (pre-buscado pelo player, entao
    // normalmente ja esta em cache); no maximo 3 tentativas no total
    LaunchedEffect(failures) {
        if (firstFrame) return@LaunchedEffect
        error = null; source = null
        val found = Api.findClip(store, song)
        if (found == null) {
            if (failures < 2) { delay(500); failures++ }
            else error = "Nao achei o clipe oficial dessa musica"
            return@LaunchedEffect
        }
        clip = found
        val src = Api.resolveDirectVideo(store, found.id, force = failures > 0)
        if (src == null) {
            if (failures < 2) { delay(500); failures++ }
            else error = "Sem clipe disponivel pra essa musica"
        } else {
            if (src.width > 0 && src.height > 0)
                aspect = src.width.toFloat() / src.height
            source = src
        }
    }
    LaunchedEffect(source) {
        val src = source ?: return@LaunchedEffect
        val factory = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(ctx))
        val videoSource = factory.createMediaSource(MediaItem.fromUri(src.videoUrl))
        val mediaSource = if (src.audioUrl != null)
            MergingMediaSource(videoSource,
                factory.createMediaSource(MediaItem.fromUri(src.audioUrl)))
            else videoSource
        player.setMediaSource(mediaSource)
        player.prepare()
        player.play()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)
        .statusBarsPadding().navigationBarsPadding()) {
        // video na proporcao real (16:9, vertical, o que for), centrado
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val maxW = maxWidth; val maxH = maxHeight
            val w = if (maxW / aspect <= maxH) maxW else maxH * aspect
            val h = w / aspect
            AndroidView(factory = { c ->
                texturePlayerView(c).apply {
                    this.player = player
                    useController = true
                    // TextureView (XML) pra nao desenhar por cima dos controles
                    // sem o spinner proprio: um carregamento so (o nosso)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode =
                        androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            }, modifier = Modifier.size(w, h))
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, start = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.KeyboardArrowDown, "fechar video",
                    tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(clip?.title ?: song.title, color = Color.White, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text((clip?.artist ?: song.artist) + (source?.let {
                    if (it.height > 0) "  ·  " + it.height + "p" else "" } ?: ""),
                    color = Muted, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        // UM carregamento so: do clique ate o primeiro frame
        if (!firstFrame && error == null) {
            Column(Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Violet)
                Spacer(Modifier.height(10.dp))
                Text(if (source == null) "Buscando o clipe oficial…"
                    else "Carregando o clipe…",
                    color = Color.White, fontSize = 13.sp)
            }
        }
        error?.let { msg ->
            Column(Modifier.align(Alignment.Center).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Movie, null, tint = Muted,
                    modifier = Modifier.size(52.dp))
                Spacer(Modifier.height(12.dp))
                Text(msg, color = Color.White, fontSize = 16.sp)
                Text("A musica continua tocando no player.",
                    color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { firstFrame = false; failures = 0 },
                        colors = ButtonDefaults.buttonColors(containerColor = Violet2),
                        shape = RoundedCornerShape(14.dp)) { Text("Tentar de novo") }
                    OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp)) {
                        Text("Voltar", color = Color.White)
                    }
                }
            }
        }
    }
}
