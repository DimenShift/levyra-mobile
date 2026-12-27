package com.dimension.levyra.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

val Bg = Color(0xFF0B0614)
val Card = Color(0xFF1B1230)
val Card2 = Color(0xFF251847)
val Violet = Color(0xFF8B5CF6)
val Violet2 = Color(0xFF7C3AED)
val Green = Color(0xFF4ADE80)
val Muted = Color(0xFFB8AED6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        val store = Store(this)
        PlayerController.ensure(this)
        setContent { LevyraTheme { App(store) } }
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
fun App(store: Store) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    var showPlayer by remember { mutableStateOf(false) }
    var profileTick by remember { mutableStateOf(0) }
    var partyCode by remember { mutableStateOf(store.getString("partyCode")) }

    fun say(msg: String) { toast = msg }
    LaunchedEffect(toast) { if (toast != null) { delay(3200); toast = null } }
    // sync ao abrir, se tiver conta Dimension
    LaunchedEffect(Unit) {
        if (store.dimSession() != null) {
            try { Dimension.sync(store); profileTick++ } catch (e: Exception) { /* offline */ }
        }
    }

    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF1E0A3C), Bg, Bg)))) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> HomeScreen(store, profileTick, ::say)
                    1 -> SearchScreen(store, partyCode, ::say)
                    2 -> LibraryScreen(store, profileTick, ::say)
                    3 -> PartyScreen(store, partyCode, { partyCode = it
                        store.putString("partyCode", it) }, ::say)
                    else -> AccountScreen(store, { profileTick++ }, ::say)
                }
            }
            if (PlayerController.current != null && !showPlayer) {
                MiniPlayer(onOpen = { showPlayer = true })
            }
            NavigationBar(containerColor = Color(0xFF140B26)) {
                val tabs = listOf(
                    Triple(Icons.Filled.Home, "Inicio", 0),
                    Triple(Icons.Filled.Search, "Buscar", 1),
                    Triple(Icons.Filled.LibraryMusic, "Biblioteca", 2),
                    Triple(Icons.Filled.Celebration, "Festa", 3),
                    Triple(Icons.Filled.AccountCircle, "Conta", 4))
                tabs.forEach { (icon, label, i) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, label) }, label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White, selectedTextColor = Color.White,
                            indicatorColor = Violet2, unselectedIconColor = Muted,
                            unselectedTextColor = Muted))
                }
            }
        }
        if (showPlayer) {
            PlayerScreen(store, onClose = { showPlayer = false }, say = ::say)
        }
        toast?.let {
            Box(Modifier.fillMaxSize().padding(bottom = 150.dp),
                contentAlignment = Alignment.BottomCenter) {
                Surface(shape = RoundedCornerShape(16.dp), color = Card2,
                    shadowElevation = 8.dp) {
                    Text(it, Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun Header(title: String, sub: String) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp)) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(sub, fontSize = 13.sp, color = Muted)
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
            partyCode: String = "", trailing: (@Composable () -> Unit)? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var favTick by remember { mutableStateOf(0) }
    val isCurrent = PlayerController.current?.id == s.id
    Row(Modifier.fillMaxWidth().clickable { onPlay() }
        .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Thumb(s.thumb)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, color = if (isCurrent) Green else Color.White,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            Text(s.artist + if (s.duration.isNotEmpty()) "  ·  " + s.duration else "",
                color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
        }
        if (store.isDownloaded(s.id))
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
                            say("Baixando…")
                            try {
                                Api.downloadTo(store, s, store.downloadFile(s.id)) {}
                                store.addDownloadMeta(s); say("Baixada, ja da pra ouvir offline")
                            } catch (e: Exception) { say(e.message ?: "download falhou") }
                        } })
                }
            }
        }
    }
}

@Composable
fun HomeScreen(store: Store, profileTick: Int, say: (String) -> Unit) {
    val ctx = LocalContext.current
    var shelves by remember { mutableStateOf<List<Pair<String, List<Song>>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val history = remember(profileTick) { store.history() }
    val favorites = remember(profileTick) { store.favorites() }
    LaunchedEffect(Unit) {
        try { shelves = Api.home() } catch (e: Exception) { error = e.message }
        loading = false
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            val pr = store.activeProfile()
            Header("Levyra", "Oi, " + pr.name + " — o que vamos ouvir?")
        }
        if (history.isNotEmpty()) {
            item { SectionTitle("Ouvir de novo") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(history.take(12)) { i, s ->
                        Column(Modifier.width(120.dp).clickable {
                            PlayerController.playList(ctx, history, i) }) {
                            Thumb(s.thumb, 120, 14)
                            Spacer(Modifier.height(6.dp))
                            Text(s.title, color = Color.White, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.artist, color = Muted, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (favorites.isNotEmpty()) {
            item { SectionTitle("Teus favoritos") }
            itemsIndexed(favorites.take(5)) { i, s ->
                SongRow(store, s, { PlayerController.playList(ctx, favorites, i) }, say)
            }
        }
        if (loading) item {
            Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) {
                CircularProgressIndicator(color = Violet)
            }
        }
        error?.let { item {
            Text("Nao consegui carregar: $it", color = Muted,
                modifier = Modifier.padding(20.dp))
        } }
        shelves.forEach { (name, songs) ->
            item { SectionTitle(name) }
            itemsIndexed(songs) { i, s ->
                SongRow(store, s, { PlayerController.playList(ctx, songs, i) }, say)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SectionTitle(t: String) {
    Text(t, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp))
}

@Composable
fun SearchScreen(store: Store, partyCode: String, say: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var artists by remember { mutableStateOf<List<LibItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<LibItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var recents by remember { mutableStateOf(store.recentSearches()) }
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
                if (q.isNotEmpty()) IconButton(onClick = { doSearch(q) }) {
                    Icon(Icons.Filled.ArrowForward, "buscar", tint = Violet)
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
        if (loading) Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) {
            CircularProgressIndicator(color = Violet)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (!searched && recents.isNotEmpty()) {
                item { SectionTitle("Buscas recentes") }
                items(recents) { r ->
                    Row(Modifier.fillMaxWidth().clickable { doSearch(r) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.History, null, tint = Muted)
                        Spacer(Modifier.width(12.dp))
                        Text(r, color = Color.White, fontSize = 15.sp)
                    }
                }
            }
            if (songs.isNotEmpty()) {
                item { SectionTitle("Musicas") }
                itemsIndexed(songs) { i, s ->
                    SongRow(store, s, { PlayerController.playList(ctx, songs, i) }, say, partyCode)
                }
            }
            if (artists.isNotEmpty()) {
                item { SectionTitle("Artistas") }
                items(artists) { a ->
                    Row(Modifier.fillMaxWidth().clickable { doSearch(a.title) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape)) { Thumb(a.thumb, 52, 26) }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(a.title, color = Color.White, fontSize = 15.sp)
                            Text(a.subtitle.ifEmpty { "Artista" }, color = Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (albums.isNotEmpty()) {
                item { SectionTitle("Albuns") }
                items(albums) { a ->
                    Row(Modifier.fillMaxWidth().clickable { doSearch(a.title + " " + a.subtitle) }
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
                    }
                }
            }
            if (searched && !loading && songs.isEmpty() && artists.isEmpty())
                item { Text("Nada achei pra \"$q\"", color = Muted,
                    modifier = Modifier.padding(20.dp)) }
            item { Spacer(Modifier.height(24.dp)) }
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
    val logged = store.ytAuth() != null
    val sections = buildList {
        add("favoritos" to "Favoritos"); add("historico" to "Historico")
        add("downloads" to "Downloads"); add("fila" to "Fila")
        if (logged) {
            add("liked" to "Curtidas"); add("playlists" to "Playlists")
            add("albums" to "Albuns"); add("artists" to "Artistas")
            add("history" to "Historico da conta")
        }
    }
    fun loadLib(sec: String) {
        loading = true; openedTitle = null
        scope.launch {
            try {
                val (s, items) = Api.lib(store, sec)
                libSongs = s; libItems = items
            } catch (e: Exception) {
                say(if (e is ApiException && e.status == 401)
                    "Sessao do YouTube caiu — entra de novo em Conta" else e.message ?: "erro")
                libSongs = emptyList(); libItems = emptyList()
            }
            loading = false
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header("Biblioteca", if (logged) "Tua conta do YouTube Music + este celular"
            else "Favoritos e historico. Entra em Conta pra ver tua biblioteca do YouTube.")
        Row(Modifier.horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEach { (id, label) ->
                FilterChip(selected = section == id, onClick = {
                    section = id
                    if (id in listOf("liked", "playlists", "albums", "artists", "history"))
                        loadLib(id)
                }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Violet2, selectedLabelColor = Color.White,
                        containerColor = Card, labelColor = Muted))
            }
        }
        if (loading) Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) {
            CircularProgressIndicator(color = Violet)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            when (section) {
                "favoritos" -> {
                    val favs = store.favorites()
                    if (favs.isEmpty()) item { EmptyText("Nenhum favorito ainda. Toca nos tres pontinhos de uma musica e favorita.") }
                    itemsIndexed(favs) { i, s ->
                        SongRow(store, s, { PlayerController.playList(ctx, favs, i) }, say)
                    }
                }
                "historico" -> {
                    val h = store.history()
                    if (h.isEmpty()) item { EmptyText("Nada tocado ainda.") }
                    itemsIndexed(h) { i, s ->
                        SongRow(store, s, { PlayerController.playList(ctx, h, i) }, say)
                    }
                }
                "downloads" -> {
                    val d = store.downloads()
                    if (d.isEmpty()) item { EmptyText("Nada baixado. Baixa uma musica pra ouvir sem internet.") }
                    itemsIndexed(d) { i, s ->
                        SongRow(store, s, { PlayerController.playList(ctx, d, i) }, say,
                            trailing = {
                                IconButton(onClick = {
                                    store.removeDownload(s.id); tick++
                                    say("Download apagado")
                                }) { Icon(Icons.Filled.Delete, "apagar", tint = Muted) }
                            })
                    }
                }
                "fila" -> {
                    val q = PlayerController.queue
                    if (q.isEmpty()) item { EmptyText("Fila vazia.") }
                    itemsIndexed(q) { i, s ->
                        SongRow(store, s, { PlayerController.jumpTo(i) }, say)
                    }
                }
                else -> {
                    openedTitle?.let { item { SectionTitle(it) } }
                    if (!loading && libSongs.isEmpty() && libItems.isEmpty())
                        item { EmptyText("Nada aqui ainda na tua conta.") }
                    itemsIndexed(libSongs) { i, s ->
                        SongRow(store, s, { PlayerController.playList(ctx, libSongs, i) }, say)
                    }
                    items(libItems) { it ->
                        Row(Modifier.fillMaxWidth().clickable {
                            loading = true
                            scope.launch {
                                try {
                                    val (s, items) = Api.lib(store, "playlist",
                                        it.browseId, it.playlistId)
                                    libSongs = s; libItems = items; openedTitle = it.title
                                } catch (e: Exception) { say(e.message ?: "erro ao abrir") }
                                loading = false
                            }
                        }.padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Thumb(it.thumb)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(it.title, color = Color.White, fontSize = 15.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(it.subtitle, color = Muted, fontSize = 13.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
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
            status?.let { Text(it, color = Muted, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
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
                if (searching) Box(Modifier.fillMaxWidth().padding(20.dp), Alignment.Center) {
                    CircularProgressIndicator(color = Violet)
                }
            }
        }
        if (results.isNotEmpty()) {
            item { SectionTitle("Toca pra pedir") }
            items(results) { s ->
                SongRow(store, s, {
                    scope.launch {
                        try {
                            val pr = store.activeProfile()
                            Api.partyPush(code, s, pr.name, pr.color)
                            say("Pedido enviado: " + s.title); results = emptyList(); q = ""
                        } catch (e: Exception) { say(e.message ?: "pedido falhou") }
                    }
                }, say, partyCode = code)
            }
        }
        if (code.isNotEmpty()) {
            item { SectionTitle("Fila da festa") }
            if (songs.isEmpty()) item { EmptyText("Nenhum pedido ainda. Pede a primeira!") }
            items(songs) { it ->
                val s = Song.from(it.optJSONObject("song") ?: JSONObject())
                val seq = it.optLong("seq")
                val by = it.optJSONObject("by")?.optString("name") ?: ""
                SongRow(store, s, {}, say, trailing = {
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
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        store.setActiveProfile(pr.id); tick++; onProfileChange()
                        say("Perfil " + pr.name)
                    }) {
                    Box(Modifier.size(64.dp).clip(CircleShape)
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
        Spacer(Modifier.height(16.dp))
        Text("Levyra mobile 1.0.0 · Dimension", color = Muted, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val s = PlayerController.current ?: return
    Surface(color = Card2, shadowElevation = 10.dp,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp)).clickable { onOpen() }) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(s.thumb, 48, 10)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, color = Color.White, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(s.artist, color = Muted, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { PlayerController.prev() }) {
                Icon(Icons.Filled.SkipPrevious, "anterior", tint = Color.White)
            }
            IconButton(onClick = { PlayerController.toggle() }) {
                if (PlayerController.buffering)
                    CircularProgressIndicator(color = Violet, modifier = Modifier.size(24.dp))
                else Icon(if (PlayerController.playing) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow, "tocar/pausar", tint = Color.White)
            }
            IconButton(onClick = { PlayerController.next() }) {
                Icon(Icons.Filled.SkipNext, "proxima", tint = Color.White)
            }
        }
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
            pos = PlayerController.position(); dur = PlayerController.duration()
            delay(500)
        }
    }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF2A1052), Bg)))) {
        if (s == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text("Nada tocando", color = Muted)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onClose) { Text("Voltar") }
            }
            return@Box
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, "fechar", tint = Color.White)
                }
                Text(if (PlayerController.radioMode) "Radio" else "Tocando agora",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { showQueue = !showQueue; if (showQueue) showLyrics = false }) {
                    Icon(Icons.Filled.QueueMusic, "fila",
                        tint = if (showQueue) Green else Color.White)
                }
            }
            if (showQueue) {
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(PlayerController.queue) { i, q ->
                        SongRow(store, q, { PlayerController.jumpTo(i) }, say)
                    }
                }
            } else if (showLyrics) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        lyricsLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            CircularProgressIndicator(color = Violet)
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
                                    Text(line.text,
                                        color = when {
                                            i == currentLine -> Color.White
                                            line.timeMs >= 0 && line.timeMs < pos ->
                                                Muted.copy(alpha = 0.45f)
                                            else -> Muted
                                        },
                                        fontSize = if (i == currentLine) 24.sp else 19.sp,
                                        fontWeight = if (i == currentLine) FontWeight.Bold
                                            else FontWeight.Normal,
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable(enabled = line.timeMs >= 0) {
                                                PlayerController.seekTo(line.timeMs)
                                            }
                                            .padding(vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (s.thumb.isNotEmpty())
                        AsyncImage(s.thumb.replace("w120-h120", "w544-h544"), null,
                            Modifier.fillMaxWidth(0.86f).aspectRatio(1f)
                                .clip(RoundedCornerShape(24.dp)),
                            contentScale = ContentScale.Crop)
                    else Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp)).background(Card2),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.MusicNote, null, tint = Violet,
                            modifier = Modifier.size(90.dp))
                    }
                }
            }
            Text(s.title, color = Color.White, fontSize = 22.sp,
                fontWeight = FontWeight.Bold, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            Text(s.artist, color = Muted, fontSize = 15.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            PlayerController.error?.let {
                Text(it, color = Color(0xFFFCA5A5), fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            var sliderPos by remember(s.id) { mutableStateOf<Float?>(null) }
            Slider(
                value = sliderPos ?: if (dur > 0) pos.toFloat() / dur else 0f,
                onValueChange = { sliderPos = it },
                onValueChangeFinished = {
                    sliderPos?.let { if (dur > 0) PlayerController.seekTo((it * dur).toLong()) }
                    sliderPos = null
                },
                colors = SliderDefaults.colors(thumbColor = Color.White,
                    activeTrackColor = Violet, inactiveTrackColor = Card2),
                modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmtMs(pos), color = Muted, fontSize = 12.sp)
                Text(fmtMs(dur), color = Muted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { PlayerController.toggleShuffle() }) {
                    Icon(Icons.Filled.Shuffle, "aleatorio",
                        tint = if (PlayerController.shuffle) Green else Muted)
                }
                IconButton(onClick = { PlayerController.prev() },
                    modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.SkipPrevious, "anterior", tint = Color.White,
                        modifier = Modifier.size(40.dp))
                }
                FilledIconButton(onClick = { PlayerController.toggle() },
                    modifier = Modifier.size(72.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Violet2, contentColor = Color.White)) {
                    if (PlayerController.buffering)
                        CircularProgressIndicator(color = Color.White,
                            modifier = Modifier.size(32.dp))
                    else Icon(if (PlayerController.playing) Icons.Filled.Pause
                        else Icons.Filled.PlayArrow, "tocar/pausar",
                        modifier = Modifier.size(40.dp))
                }
                IconButton(onClick = { PlayerController.next() },
                    modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Filled.SkipNext, "proxima", tint = Color.White,
                        modifier = Modifier.size(40.dp))
                }
                IconButton(onClick = { PlayerController.cycleRepeat() }) {
                    Icon(if (PlayerController.repeat == 2) Icons.Filled.RepeatOne
                        else Icons.Filled.Repeat, "repetir",
                        tint = if (PlayerController.repeat > 0) Green else Muted)
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 26.dp),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                val fav = remember(favTick, s.id) { store.isFavorite(s.id) }
                IconButton(onClick = {
                    val now = store.toggleFavorite(s); favTick++
                    say(if (now) "Favoritada" else "Saiu dos favoritos")
                    if (store.ytAuth() != null) scope.launch {
                        try { Api.like(store, s.id, now) } catch (e: Exception) {}
                    }
                    scope.launch { try { Dimension.sync(store) } catch (e: Exception) {} }
                }) {
                    Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "favoritar", tint = if (fav) Color(0xFFEC4899) else Color.White)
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
                        tint = if (showLyrics) Green else Color.White)
                }
                IconButton(onClick = {
                    PlayerController.playList(ctx, listOf(s), 0, radio = true)
                    say("Radio desta musica")
                }) { Icon(Icons.Filled.Radio, "radio", tint = Color.White) }
                if (store.isDownloaded(s.id)) {
                    Icon(Icons.Filled.DownloadDone, "baixada", tint = Green,
                        modifier = Modifier.padding(12.dp))
                } else if (downloading != null) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { (downloading ?: 0) / 100f }, color = Violet,
                            modifier = Modifier.size(26.dp))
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
    }
}
