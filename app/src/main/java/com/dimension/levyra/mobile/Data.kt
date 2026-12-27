package com.dimension.levyra.mobile

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Levyra mobile 1.2.0 — usa a mesma ponte (levyra-ponte) e a mesma
// conta Dimension (Supabase levyra_sync) das TVs, entao favoritos,
// historico, perfis e login do YouTube sincronizam entre aparelhos.

const val BRIDGE = "https://levyra-ponte.joaomigueljulio3.workers.dev"
const val SUPABASE_URL = "https://zbfubfxlmjjbdfgxlskn.supabase.co"
// Chave publishable (publica, quem protege e o RLS). service_role NUNCA.
const val SUPABASE_KEY = "sb_publishable_kd0R-P1JlqVLmAg3JlRoiw_zILpoB7q"

data class Song(
    val id: String, val title: String, val artist: String,
    val artistId: String = "", val duration: String = "", val thumb: String = ""
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("artist", artist)
        .put("artistId", artistId).put("duration", duration).put("thumb", thumb)
    companion object {
        fun from(o: JSONObject) = Song(
            o.optString("id"), o.optString("title"), o.optString("artist"),
            o.optString("artistId"), o.optString("duration"), o.optString("thumb"))
    }
}

data class LibItem(
    val title: String, val subtitle: String, val thumb: String,
    val browseId: String, val playlistId: String
)

data class Profile(val id: String, val name: String, val color: String)

// Clipe da musica (botao de video): url de video + audio separado quando
// so ha formato adaptativo (junta os dois no player).
data class VideoSource(val videoUrl: String, val audioUrl: String? = null,
                       val height: Int = 0)


fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

suspend fun httpJson(
    url: String, method: String = "GET", body: JSONObject? = null,
    headers: Map<String, String> = emptyMap()
): JSONObject = withContext(Dispatchers.IO) {
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = method
    c.connectTimeout = 20000; c.readTimeout = 30000
    c.setRequestProperty("Accept", "application/json")
    headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
    if (body != null) {
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
    }
    val code = c.responseCode
    val text = (if (code in 200..299) c.inputStream else c.errorStream)
        ?.bufferedReader()?.readText() ?: ""
    val json = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
    if (code !in 200..299) {
        val msg = json.optString("error").ifEmpty {
            json.optString("msg").ifEmpty { json.optString("message").ifEmpty { "erro $code" } }
        }
        throw ApiException(msg, code, json)
    }
    json
}

class ApiException(message: String, val status: Int, val json: JSONObject) : Exception(message)

fun songsOf(arr: JSONArray?): List<Song> {
    if (arr == null) return emptyList()
    val out = ArrayList<Song>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val s = Song.from(o)
        if (s.id.isNotEmpty() && s.title.isNotEmpty()) out.add(s)
    }
    return out
}

fun itemsOf(arr: JSONArray?): List<LibItem> {
    if (arr == null) return emptyList()
    val out = ArrayList<LibItem>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val it = LibItem(
            o.optString("title"), o.optString("subtitle"), o.optString("thumb"),
            o.optString("browseId"), o.optString("playlistId"))
        if (it.title.isNotEmpty() && (it.browseId.isNotEmpty() || it.playlistId.isNotEmpty()))
            out.add(it)
    }
    return out
}

class Store(ctx: Context) {
    val prefs: SharedPreferences = ctx.getSharedPreferences("levyra-mobile", Context.MODE_PRIVATE)
    private val filesDir: File = ctx.filesDir

    fun getString(k: String, def: String = ""): String = prefs.getString(k, def) ?: def
    fun putString(k: String, v: String) { prefs.edit().putString(k, v).apply() }
    fun remove(k: String) { prefs.edit().remove(k).apply() }

    // ---- perfis (mesmo formato das TVs) ----
    fun profiles(): List<Profile> {
        val raw = getString("profiles")
        if (raw.isEmpty()) {
            val p = Profile("p" + System.currentTimeMillis().toString(36), "Mody", "#7c3aed")
            saveProfiles(listOf(p)); putString("activeProfile", p.id)
            return listOf(p)
        }
        val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        val out = ArrayList<Profile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Profile(o.optString("id"), o.optString("name", "Perfil"),
                o.optString("color", "#7c3aed")))
        }
        return out.ifEmpty { listOf(Profile("p1", "Mody", "#7c3aed")) }
    }
    fun saveProfiles(list: List<Profile>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name)
            .put("color", it.color).put("theme", "aurora")) }
        putString("profiles", arr.toString())
    }
    fun activeProfile(): Profile {
        val list = profiles()
        return list.firstOrNull { it.id == getString("activeProfile") } ?: list[0]
    }
    fun setActiveProfile(id: String) = putString("activeProfile", id)

    private fun pk(key: String) = "p:" + activeProfile().id + ":" + key
    fun profileString(key: String, profileId: String = activeProfile().id): String =
        getString("p:$profileId:$key")
    fun putProfileString(key: String, v: String, profileId: String = activeProfile().id) =
        putString("p:$profileId:$key", v)

    fun songList(key: String): List<Song> {
        val raw = getString(pk(key))
        if (raw.isEmpty()) return emptyList()
        return try { songsOf(JSONArray(raw)) } catch (e: Exception) { emptyList() }
    }
    fun saveSongList(key: String, list: List<Song>) {
        val arr = JSONArray(); list.forEach { arr.put(it.toJson()) }
        putString(pk(key), arr.toString())
    }
    fun favorites() = songList("levyraFavorites")
    fun history() = songList("levyraHistory")
    fun isFavorite(id: String) = favorites().any { it.id == id }
    fun toggleFavorite(s: Song): Boolean {
        val favs = favorites().toMutableList()
        val has = favs.any { it.id == s.id }
        if (has) favs.removeAll { it.id == s.id } else favs.add(0, s)
        saveSongList("levyraFavorites", favs)
        return !has
    }
    fun addHistory(s: Song) {
        val h = history().filter { it.id != s.id }.toMutableList()
        h.add(0, s)
        saveSongList("levyraHistory", h.take(100))
    }
    fun recentSearches(): List<String> {
        val raw = getString(pk("levyraRecentSearches"))
        if (raw.isEmpty()) return emptyList()
        return try {
            val a = JSONArray(raw); List(a.length()) { a.optString(it) }.filter { it.isNotEmpty() }
        } catch (e: Exception) { emptyList() }
    }
    fun addRecentSearch(q: String) {
        val list = (listOf(q) + recentSearches().filter { !it.equals(q, true) }).take(12)
        putString(pk("levyraRecentSearches"), JSONArray(list).toString())
    }

    // ---- login YouTube do perfil {access, refresh, exp} (igual TV) ----
    fun ytAuth(): JSONObject? {
        val raw = profileString("levyraAuth")
        if (raw.isEmpty()) return null
        return try { JSONObject(raw) } catch (e: Exception) { null }
    }
    fun saveYtAuth(auth: JSONObject?) {
        if (auth == null) {
            remove("p:" + activeProfile().id + ":levyraAuth")
            putProfileString("levyraAuthCleared", System.currentTimeMillis().toString())
        } else {
            putProfileString("levyraAuth", auth.toString())
            remove("p:" + activeProfile().id + ":levyraAuthCleared")
        }
    }
    fun ytAccount(): JSONObject? {
        val raw = profileString("levyraAccount")
        return if (raw.isEmpty()) null else try { JSONObject(raw) } catch (e: Exception) { null }
    }
    fun saveYtAccount(a: JSONObject) = putProfileString("levyraAccount", a.toString())

    // ---- conta Dimension ----
    fun dimSession(): JSONObject? {
        val raw = getString("dimSession")
        return if (raw.isEmpty()) null else try { JSONObject(raw) } catch (e: Exception) { null }
    }
    fun saveDimSession(s: JSONObject?) {
        if (s == null) remove("dimSession") else putString("dimSession", s.toString())
    }

    // ---- downloads offline ----
    fun downloadFile(id: String): File = File(File(filesDir, "downloads").apply { mkdirs() }, "$id.audio")
    fun isDownloaded(id: String): Boolean = downloadFile(id).let { it.exists() && it.length() > 10000 }
    fun downloads(): List<Song> = songList("downloadsMeta").filter { isDownloaded(it.id) }
    fun addDownloadMeta(s: Song) {
        val list = songList("downloadsMeta").filter { it.id != s.id }.toMutableList()
        list.add(0, s); saveSongList("downloadsMeta", list)
    }
    fun removeDownload(id: String) {
        downloadFile(id).delete()
        saveSongList("downloadsMeta", songList("downloadsMeta").filter { it.id != id })
    }

    // ---- estado do player (sobrevive a sair/voltar e ao processo morrer) ----
    fun savePlayback(queue: List<Song>, index: Int, positionMs: Long,
                     durationMs: Long, shuffle: Boolean, repeat: Int, radio: Boolean) {
        val arr = JSONArray(); queue.forEach { arr.put(it.toJson()) }
        putString("playbackState", JSONObject()
            .put("queue", arr).put("index", index)
            .put("position", positionMs).put("duration", durationMs)
            .put("shuffle", shuffle).put("repeat", repeat).put("radio", radio)
            .toString())
    }
    fun loadPlayback(): JSONObject? {
        val raw = getString("playbackState")
        return if (raw.isEmpty()) null
        else try { JSONObject(raw) } catch (e: Exception) { null }
    }

    // ---- Canvas visual (arte animada local, SEM videoclipe) ----
    fun canvasEnabled(): Boolean = getString("canvasEnabled", "1") != "0"
    fun setCanvasEnabled(on: Boolean) = putString("canvasEnabled", if (on) "1" else "0")
}

object Api {
    suspend fun home(): List<Pair<String, List<Song>>> {
        val d = httpJson("$BRIDGE/home")
        val shelves = d.optJSONArray("shelves") ?: JSONArray()
        val out = ArrayList<Pair<String, List<Song>>>()
        for (i in 0 until shelves.length()) {
            val o = shelves.optJSONObject(i) ?: continue
            val songs = songsOf(o.optJSONArray("songs"))
            if (songs.isNotEmpty()) out.add(o.optString("name") to songs)
        }
        return out
    }
    suspend fun search(q: String): Triple<List<Song>, List<LibItem>, List<LibItem>> {
        val d = httpJson("$BRIDGE/search?q=" + enc(q))
        val artists = itemsOf(d.optJSONArray("artists"))
        val albums = itemsOf(d.optJSONArray("albums"))
        return Triple(songsOf(d.optJSONArray("songs")), artists, albums)
    }
    suspend fun radio(s: Song): List<Song> {
        val d = httpJson("$BRIDGE/radio?id=" + enc(s.id) + "&title=" + enc(s.title) +
            "&artist=" + enc(s.artist))
        return songsOf(d.optJSONArray("songs"))
    }
    suspend fun lyrics(s: Song): Pair<String, String> {
        val d = httpJson("$BRIDGE/lyrics?title=" + enc(s.title) + "&artist=" + enc(s.artist))
        return d.optString("synced") to d.optString("plain")
    }
    fun streamUrl(id: String) = "$BRIDGE/stream?id=" + enc(id)

    // Resolucao DIRETA do aparelho (IP residencial, igual a TV webOS):
    // a ponte roda em datacenter e o YouTube recusa ~metade das vezes
    // (LOGIN_REQUIRED/UNPLAYABLE -> 502). Direto do POCO nao tem
    // bot-check. VISIONOS sequencial reaproveitando visitorData.
    private const val YT_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    suspend fun resolveDirect(store: Store, id: String): String? =
        withContext(Dispatchers.IO) {
            var visitor = store.getString("levyraVisitor")
            for (round in 0 until 4) {
                try {
                    val client = JSONObject()
                        .put("clientName", "VISIONOS").put("clientVersion", "0.1")
                        .put("deviceMake", "Apple").put("deviceModel", "RealityDevice14,1")
                        .put("osName", "visionOS").put("osVersion", "1.3.21O771")
                        .put("hl", "pt").put("gl", "BR")
                    if (visitor.isNotEmpty()) client.put("visitorData", visitor)
                    val body = JSONObject()
                        .put("context", JSONObject().put("client", client))
                        .put("videoId", id).put("racyCheckOk", true)
                        .put("contentCheckOk", true)
                    val c = URL("https://www.youtube.com/youtubei/v1/player?key=" +
                        YT_KEY + "&prettyPrint=false").openConnection() as HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true
                    c.connectTimeout = 15000; c.readTimeout = 20000
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    if (c.responseCode !in 200..299) continue
                    val d = JSONObject(c.inputStream.bufferedReader().readText())
                    val vd = d.optJSONObject("responseContext")?.optString("visitorData") ?: ""
                    if (vd.isNotEmpty() && vd != visitor) {
                        visitor = vd; store.putString("levyraVisitor", vd)
                    }
                    val status = d.optJSONObject("playabilityStatus")?.optString("status")
                    if (status == "OK") {
                        val fmts = d.optJSONObject("streamingData")
                            ?.optJSONArray("adaptiveFormats") ?: JSONArray()
                        var best: String? = null; var bestScore = -1L
                        for (i in 0 until fmts.length()) {
                            val f = fmts.optJSONObject(i) ?: continue
                            val mime = f.optString("mimeType"); val url = f.optString("url")
                            if (url.isEmpty() || !mime.startsWith("audio/")) continue
                            val score = f.optLong("bitrate") +
                                if (mime.startsWith("audio/mp4")) 1000000L else 0L
                            if (score > bestScore) { bestScore = score; best = url }
                        }
                        if (best != null) return@withContext best
                    }
                } catch (e: Exception) { /* proxima rodada */ }
            }
            null
        }

    // Video (clipe) DIRETO do aparelho, igual ao audio: VISIONOS
    // sequencial com visitorData. Prefere muxed mp4 (video+audio juntos,
    // 360-720p); senao adaptativo video/mp4 <=720p + melhor audio/mp4.
    suspend fun resolveDirectVideo(store: Store, id: String): VideoSource? =
        withContext(Dispatchers.IO) {
            var visitor = store.getString("levyraVisitor")
            for (round in 0 until 4) {
                try {
                    val client = JSONObject()
                        .put("clientName", "VISIONOS").put("clientVersion", "0.1")
                        .put("deviceMake", "Apple").put("deviceModel", "RealityDevice14,1")
                        .put("osName", "visionOS").put("osVersion", "1.3.21O771")
                        .put("hl", "pt").put("gl", "BR")
                    if (visitor.isNotEmpty()) client.put("visitorData", visitor)
                    val body = JSONObject()
                        .put("context", JSONObject().put("client", client))
                        .put("videoId", id).put("racyCheckOk", true)
                        .put("contentCheckOk", true)
                    val c = URL("https://www.youtube.com/youtubei/v1/player?key=" +
                        YT_KEY + "&prettyPrint=false").openConnection() as HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true
                    c.connectTimeout = 15000; c.readTimeout = 20000
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    if (c.responseCode !in 200..299) continue
                    val d = JSONObject(c.inputStream.bufferedReader().readText())
                    val vd = d.optJSONObject("responseContext")?.optString("visitorData") ?: ""
                    if (vd.isNotEmpty() && vd != visitor) {
                        visitor = vd; store.putString("levyraVisitor", vd)
                    }
                    if (d.optJSONObject("playabilityStatus")?.optString("status") != "OK")
                        continue
                    val sd = d.optJSONObject("streamingData") ?: continue
                    // 1) muxed (formats): video+audio num arquivo so
                    val muxed = sd.optJSONArray("formats") ?: JSONArray()
                    var bestMuxed: VideoSource? = null
                    for (i in 0 until muxed.length()) {
                        val f = muxed.optJSONObject(i) ?: continue
                        val mime = f.optString("mimeType"); val url = f.optString("url")
                        val h = f.optInt("height")
                        if (url.isEmpty() || !mime.startsWith("video/mp4")) continue
                        if (h in 240..720 &&
                            (bestMuxed == null || h > bestMuxed.height))
                            bestMuxed = VideoSource(url, null, h)
                    }
                    if (bestMuxed != null) return@withContext bestMuxed
                    // 2) adaptativo: video/mp4 + audio/mp4 separados
                    val fmts = sd.optJSONArray("adaptiveFormats") ?: JSONArray()
                    var bestVideo: VideoSource? = null
                    var bestAudio: String? = null; var bestAudioBr = -1L
                    for (i in 0 until fmts.length()) {
                        val f = fmts.optJSONObject(i) ?: continue
                        val mime = f.optString("mimeType"); val url = f.optString("url")
                        if (url.isEmpty()) continue
                        if (mime.startsWith("video/mp4")) {
                            val h = f.optInt("height")
                            if (h in 240..720 &&
                                (bestVideo == null || h > bestVideo.height))
                                bestVideo = VideoSource(url, null, h)
                        } else if (mime.startsWith("audio/mp4")) {
                            val br = f.optLong("bitrate")
                            if (br > bestAudioBr) { bestAudioBr = br; bestAudio = url }
                        }
                    }
                    if (bestVideo != null && bestAudio != null)
                        return@withContext bestVideo.copy(audioUrl = bestAudio)
                } catch (e: Exception) { /* proxima rodada */ }
            }
            null
        }

    // Sonda a ponte ate ela responder 2xx (ela falha ~50% por vez;
    // quando acerta, o cache do worker segura a URL resolvida).
    suspend fun bridgeReady(id: String, tries: Int = 6): Boolean =
        withContext(Dispatchers.IO) {
            repeat(tries) {
                try {
                    val c = URL(streamUrl(id)).openConnection() as HttpURLConnection
                    c.connectTimeout = 15000; c.readTimeout = 20000
                    c.setRequestProperty("Range", "bytes=0-1023")
                    val code = c.responseCode
                    try { c.inputStream?.close() } catch (e: Exception) {}
                    c.disconnect()
                    if (code in 200..299) return@withContext true
                } catch (e: Exception) { /* tenta de novo */ }
            }
            false
        }

    suspend fun downloadTo(store: Store, s: Song, dest: File, onProgress: (Int) -> Unit) =
        withContext(Dispatchers.IO) {
            // direto do aparelho primeiro; ponte como reserva (com retry,
            // ela responde 502 em ~metade das tentativas)
            var c: HttpURLConnection? = null
            val direct = resolveDirect(store, s.id)
            val urls = listOfNotNull(direct) + List(6) { streamUrl(s.id) }
            for (u in urls) {
                try {
                    val conn = URL(u).openConnection() as HttpURLConnection
                    conn.connectTimeout = 20000; conn.readTimeout = 60000
                    conn.setRequestProperty("User-Agent", "LevyraMobile/1.1")
                    if (conn.responseCode in 200..299) { c = conn; break }
                    conn.disconnect()
                } catch (e: Exception) { /* proxima */ }
            }
            if (c == null) throw Exception("download falhou (sem stream)")
            val total = c.contentLengthLong
            val tmp = File(dest.parentFile, dest.name + ".part")
            c.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024); var done = 0L; var lastPct = -1
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                        }
                    }
                }
            }
            if (tmp.length() < 10000) { tmp.delete(); throw Exception("arquivo vazio") }
            dest.delete(); tmp.renameTo(dest)
        }

    // ---- YouTube (conta) via ponte ----
    suspend fun authStart(): JSONObject = httpJson("$BRIDGE/auth/start", "POST", JSONObject())
    suspend fun authPoll(deviceCode: String): JSONObject =
        httpJson("$BRIDGE/auth/poll", "POST", JSONObject().put("device_code", deviceCode))
    suspend fun authRefresh(refresh: String): JSONObject =
        httpJson("$BRIDGE/auth/refresh", "POST", JSONObject().put("refresh_token", refresh))

    suspend fun withAccess(store: Store, block: suspend (String) -> JSONObject): JSONObject {
        var auth = store.ytAuth() ?: throw ApiException("sem login", 401, JSONObject())
        val exp = auth.optLong("exp")
        if (System.currentTimeMillis() > exp - 60000) {
            val refresh = auth.optString("refresh")
            if (refresh.isNotEmpty()) {
                val d = authRefresh(refresh)
                auth = JSONObject()
                    .put("access", d.optString("access_token"))
                    .put("refresh", d.optString("refresh_token").ifEmpty { refresh })
                    .put("exp", System.currentTimeMillis() + d.optLong("expires_in", 3600) * 1000)
                store.saveYtAuth(auth)
            }
        }
        return block(auth.optString("access"))
    }
    suspend fun lib(store: Store, section: String, browseId: String = "",
                    playlistId: String = ""): Pair<List<Song>, List<LibItem>> {
        val d = withAccess(store) { token ->
            httpJson("$BRIDGE/lib", "POST", JSONObject()
                .put("access_token", token).put("section", section)
                .put("browseId", browseId).put("playlistId", playlistId))
        }
        return songsOf(d.optJSONArray("songs")) to itemsOf(d.optJSONArray("items"))
    }
    suspend fun account(store: Store): JSONObject = withAccess(store) { token ->
        httpJson("$BRIDGE/account", "POST", JSONObject().put("access_token", token))
    }
    suspend fun like(store: Store, videoId: String, like: Boolean) {
        withAccess(store) { token ->
            httpJson("$BRIDGE/like", "POST", JSONObject().put("access_token", token)
                .put("videoId", videoId).put("like", like))
        }
    }

    // ---- festa ----
    suspend fun partyPull(code: String, since: Long): JSONObject =
        httpJson("$BRIDGE/party/pull?code=" + enc(code) + "&since=" + since + "&_=" +
            System.currentTimeMillis())
    suspend fun partyPush(code: String, song: Song, byName: String, byColor: String) {
        httpJson("$BRIDGE/party/push", "POST", JSONObject().put("code", code)
            .put("song", song.toJson())
            .put("by", JSONObject().put("name", byName).put("color", byColor)))
    }
    suspend fun partyVote(code: String, target: Long, voter: String) {
        httpJson("$BRIDGE/party/vote", "POST", JSONObject().put("code", code)
            .put("target", target).put("voter", voter))
    }
    suspend fun partyCmd(code: String, cmd: String) {
        httpJson("$BRIDGE/party/cmd", "POST", JSONObject().put("code", code).put("cmd", cmd))
    }
}

object Dimension {
    private fun headers(token: String?) = mapOf(
        "apikey" to SUPABASE_KEY,
        "Authorization" to "Bearer " + (token ?: SUPABASE_KEY))

    suspend fun login(email: String, password: String, create: Boolean): JSONObject {
        val url = if (create) "$SUPABASE_URL/auth/v1/signup"
            else "$SUPABASE_URL/auth/v1/token?grant_type=password"
        val d = httpJson(url, "POST",
            JSONObject().put("email", email).put("password", password), headers(null))
        if (d.optString("access_token").isEmpty())
            throw Exception("conta criada, agora entra com e-mail e senha")
        return sessionOf(d, email)
    }
    private fun sessionOf(d: JSONObject, email: String): JSONObject {
        val user = d.optJSONObject("user")
        return JSONObject()
            .put("access", d.optString("access_token"))
            .put("refresh", d.optString("refresh_token"))
            .put("exp", System.currentTimeMillis() + d.optLong("expires_in", 3600) * 1000)
            .put("uid", user?.optString("id") ?: "")
            .put("email", user?.optString("email")?.ifEmpty { email } ?: email)
    }
    suspend fun freshSession(store: Store): JSONObject? {
        var s = store.dimSession() ?: return null
        if (System.currentTimeMillis() > s.optLong("exp") - 60000) {
            val refresh = s.optString("refresh")
            if (refresh.isEmpty()) return null
            val d = httpJson("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token",
                "POST", JSONObject().put("refresh_token", refresh), headers(null))
            s = sessionOf(d, s.optString("email"))
            store.saveDimSession(s)
        }
        return s
    }

    // Sync nos mesmos documentos das TVs: profiles, profile:<id>, secret:<id>.
    // Merge por uniao (favoritos/historico), vazio nunca apaga, secret sem
    // apagar login de outro aparelho.
    suspend fun sync(store: Store): String {
        val session = freshSession(store) ?: return "sem conta Dimension"
        val token = session.optString("access"); val uid = session.optString("uid")
        val rowsText = withContext(Dispatchers.IO) {
            val c = URL("$SUPABASE_URL/rest/v1/levyra_sync?select=doc_id,data,updated_at")
                .openConnection() as HttpURLConnection
            headers(token).forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.connectTimeout = 20000; c.readTimeout = 30000
            if (c.responseCode !in 200..299) throw Exception("sync falhou (${c.responseCode})")
            c.inputStream.bufferedReader().readText()
        }
        val rows = JSONArray(rowsText)
        val remote = HashMap<String, JSONObject>()
        for (i in 0 until rows.length()) {
            val r = rows.optJSONObject(i) ?: continue
            remote[r.optString("doc_id")] = r.optJSONObject("data") ?: JSONObject()
        }
        // perfis: uniao por id
        val remoteProfiles = remote["profiles"]?.optJSONArray("profiles")
        if (remoteProfiles != null && remoteProfiles.length() > 0) {
            val local = store.profiles().toMutableList()
            for (i in 0 until remoteProfiles.length()) {
                val o = remoteProfiles.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isNotEmpty() && local.none { it.id == id })
                    local.add(Profile(id, o.optString("name", "Perfil"),
                        o.optString("color", "#7c3aed")))
            }
            store.saveProfiles(local.take(5))
            // se o ativo local nao tem login e algum do servidor tem, ele vira ativo
            val active = store.activeProfile()
            if (store.profileString("levyraAuth", active.id).isEmpty()) {
                val withAuth = local.firstOrNull {
                    val sec = remote["secret:" + it.id]
                    sec != null && sec.optString("levyraAuth").contains("refresh")
                }
                if (withAuth != null) store.setActiveProfile(withAuth.id)
            }
        }
        // dados por perfil + secret
        for (pr in store.profiles()) {
            val data = remote["profile:" + pr.id]
            if (data != null) {
                for (key in listOf("levyraFavorites", "levyraHistory")) {
                    val remoteList = try {
                        songsOf(JSONArray(data.optString(key).ifEmpty { "[]" }))
                    } catch (e: Exception) { emptyList() }
                    if (remoteList.isNotEmpty()) {
                        val localRaw = store.profileString(key, pr.id)
                        val localList = try {
                            songsOf(JSONArray(localRaw.ifEmpty { "[]" }))
                        } catch (e: Exception) { emptyList() }
                        val merged = (localList + remoteList.filter { r ->
                            localList.none { it.id == r.id } }).take(100)
                        val arr = JSONArray(); merged.forEach { arr.put(it.toJson()) }
                        store.putProfileString(key, arr.toString(), pr.id)
                    }
                }
            }
            val secret = remote["secret:" + pr.id]
            if (secret != null) {
                for (key in listOf("levyraAuth", "levyraAccount")) {
                    val v = secret.optString(key)
                    if (v.isNotEmpty() && store.profileString(key, pr.id).isEmpty())
                        store.putProfileString(key, v, pr.id)
                }
            }
        }
        // sobe o estado local (merge ja feito)
        val upserts = JSONArray()
        fun upsert(docId: String, data: JSONObject) {
            upserts.put(JSONObject().put("owner", uid).put("doc_id", docId).put("data", data))
        }
        val profArr = JSONArray()
        store.profiles().forEach { profArr.put(JSONObject().put("id", it.id)
            .put("name", it.name).put("color", it.color).put("theme", "aurora")) }
        upsert("profiles", JSONObject().put("profiles", profArr)
            .put("tombstones", remote["profiles"]?.optJSONArray("tombstones") ?: JSONArray())
            .put("askProfile", true))
        for (pr in store.profiles()) {
            val data = JSONObject()
            // preserva chaves que so a TV usa (nao apaga nada do documento)
            val old = remote["profile:" + pr.id]
            if (old != null) old.keys().forEach { k -> data.put(k, old.opt(k)) }
            for (key in listOf("levyraFavorites", "levyraHistory")) {
                val v = store.profileString(key, pr.id)
                if (v.isNotEmpty() && v != "[]") data.put(key, v)
            }
            upsert("profile:" + pr.id, data)
            val secret = JSONObject()
            val oldSecret = remote["secret:" + pr.id]
            if (oldSecret != null) oldSecret.keys().forEach { k -> secret.put(k, oldSecret.opt(k)) }
            for (key in listOf("levyraAuth", "levyraAccount")) {
                val v = store.profileString(key, pr.id)
                if (v.isNotEmpty()) secret.put(key, v)
            }
            if (secret.length() > 0) upsert("secret:" + pr.id, secret)
        }
        withContext(Dispatchers.IO) {
            val c = URL("$SUPABASE_URL/rest/v1/levyra_sync?on_conflict=owner,doc_id")
                .openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true
            c.connectTimeout = 20000; c.readTimeout = 30000
            headers(token).forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            c.outputStream.use { it.write(upserts.toString().toByteArray(Charsets.UTF_8)) }
            if (c.responseCode !in 200..299)
                throw Exception("sync: envio falhou (${c.responseCode})")
        }
        return "sincronizado com a conta Dimension"
    }
}

// ---- Canvas de verdade (video curto em loop, sem som) ----
// Ordem das fontes, do nosso jeito: 1) motion artwork da Apple Music
// (editorialVideo do album), 2) catalogo comunitario de canvas
// (videos canvaz.scdn.co do Spotify, lista publica), 3) manifesto
// comunitario Vivi. Sem nada: o player usa a arte animada gerada.
object CanvasResolver {
    private var appleToken: String? = null
    private var catalog: JSONArray? = null
    private var vivi: JSONArray? = null
    private val cache = mutableMapOf<String, String?>()

    private fun norm(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ").trim()

    private fun cleanTitle(s: String): String = norm(
        s.replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
            .substringBefore(" - "))

    private fun matches(song: Song, title: String, artist: String): Boolean {
        val t = cleanTitle(song.title); val ct = cleanTitle(title)
        if (t.isEmpty() || ct.isEmpty()) return false
        val titleOk = t == ct || t.contains(ct) || ct.contains(t)
        val a = norm(song.artist); val ca = norm(artist)
        val artistOk = a.isEmpty() || ca.isEmpty() ||
            a.split(" ").any { it.length > 2 && ca.contains(it) } ||
            ca.split(" ").any { it.length > 2 && a.contains(it) }
        return titleOk && artistOk
    }

    private suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 12000; c.readTimeout = 20000
            c.setRequestProperty("User-Agent", "Mozilla/5.0")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (c.responseCode !in 200..299) throw Exception("http " + c.responseCode)
            c.inputStream.bufferedReader().readText()
        }

    private suspend fun appleToken(): String? {
        appleToken?.let { return it }
        return try {
            val html = getText("https://music.apple.com/br/browse")
            val jsPath = Regex("src=\"(/assets/index[^\"]+\\.js)\"")
                .find(html)?.groupValues?.get(1) ?: return null
            val js = getText("https://music.apple.com" + jsPath)
            val token = Regex("eyJ[A-Za-z0-9_-]+\\.eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
                .find(js)?.value
            appleToken = token
            token
        } catch (e: Exception) { null }
    }

    private suspend fun fromApple(song: Song): String? {
        return try {
            val term = enc(song.artist + " " + song.title)
            val search = JSONObject(getText(
                "https://itunes.apple.com/search?term=$term&media=music" +
                    "&entity=song&country=BR&limit=8"))
            val results = search.optJSONArray("results") ?: return null
            var collectionId = 0L
            for (i in 0 until results.length()) {
                val r = results.optJSONObject(i) ?: continue
                if (matches(song, r.optString("trackName"),
                        r.optString("artistName"))) {
                    collectionId = r.optLong("collectionId"); break
                }
            }
            if (collectionId == 0L) return null
            val token = appleToken() ?: return null
            val album = JSONObject(getText(
                "https://amp-api.music.apple.com/v1/catalog/br/albums/" +
                    collectionId + "?extend=editorialVideo",
                mapOf("Authorization" to "Bearer " + token,
                    "Origin" to "https://music.apple.com")))
            val attrs = album.optJSONArray("data")?.optJSONObject(0)
                ?.optJSONObject("attributes") ?: return null
            val ev = attrs.optJSONObject("editorialVideo") ?: return null
            val tall = ev.optJSONObject("motionDetailTall")?.optString("video")
            val square = ev.optJSONObject("motionDetailSquare")?.optString("video")
            (tall?.ifEmpty { null } ?: square?.ifEmpty { null })
        } catch (e: Exception) { null }
    }

    private suspend fun fromCatalog(song: Song): String? {
        return try {
            if (catalog == null) {
                val d = JSONObject(getText(
                    "https://raw.githubusercontent.com/LUC4N3X/Levyra-deepsound" +
                        "/canvas-data/catalog/community-canvas.json"))
                catalog = d.optJSONArray("items")
            }
            val items = catalog ?: return null
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                val url = it.optString("url")
                if (url.startsWith("https://canvaz.scdn.co/") &&
                    matches(song, it.optString("song"), it.optString("artist")))
                    return url
            }
            null
        } catch (e: Exception) { null }
    }

    private suspend fun fromVivi(song: Song): String? {
        return try {
            if (vivi == null) {
                val d = JSONObject(getText(
                    "https://vivimusicanvas.mkmdevilmi.workers.dev/canvas.json"))
                vivi = d.optJSONArray("items")
            }
            val items = vivi ?: return null
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                val url = it.optString("url")
                if (url.startsWith("https://") &&
                    matches(song, it.optString("song"), it.optString("artist")))
                    return url
            }
            null
        } catch (e: Exception) { null }
    }

    suspend fun resolve(song: Song): String? {
        val key = norm(song.artist) + "|" + cleanTitle(song.title)
        if (cache.containsKey(key)) return cache[key]
        val url = fromApple(song) ?: fromCatalog(song) ?: fromVivi(song)
        cache[key] = url
        return url
    }
}
