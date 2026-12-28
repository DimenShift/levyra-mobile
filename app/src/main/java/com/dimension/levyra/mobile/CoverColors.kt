package com.dimension.levyra.mobile

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// Cores tiradas da capa da musica: fundo escuro derivado da cor dominante,
// acento vibrante, segundo acento de outro matiz e cor clara pra letra.
// O estilo/skins continuam mandando no formato; aqui so muda a paleta.
data class CoverPalette(
    val background: Color,
    val accent: Color,
    val accent2: Color,
    val lyric: Color
)

private data class RawCoverPalette(
    val background: Color,
    val accent: Color,
    val accent2: Color,
    val lyric: Color
)

private val coverPaletteCache = ConcurrentHashMap<String, RawCoverPalette>()

private fun hsvColor(hue: Float, saturation: Float, value: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(
        floatArrayOf(h, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))
}

private fun vivid(hsv: FloatArray, minSaturation: Float = 0.55f,
                  minValue: Float = 0.68f, maxValue: Float = 0.94f): Color =
    hsvColor(hsv[0], max(hsv[1], minSaturation),
        hsv[2].coerceIn(minValue, maxValue))

private fun paletteFromBitmap(source: Bitmap): RawCoverPalette? {
    if (source.width <= 0 || source.height <= 0) return null
    val scaled = Bitmap.createScaledBitmap(source, 64, 64, true)
    try {
        // 24 baldes de matiz. Cada pixel vota com peso pela saturacao e
        // por nao ser quase preto/branco, pra capa colorida mandar na cor.
        val bins = 24
        val scores = FloatArray(bins)
        val red = FloatArray(bins)
        val green = FloatArray(bins)
        val blue = FloatArray(bins)
        var fallbackR = 0f
        var fallbackG = 0f
        var fallbackB = 0f
        var fallbackCount = 0
        val hsv = FloatArray(3)

        for (y in 0 until scaled.height step 2) {
            for (x in 0 until scaled.width step 2) {
                val pixel = scaled.getPixel(x, y)
                if (android.graphics.Color.alpha(pixel) < 128) continue
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                fallbackR += r; fallbackG += g; fallbackB += b; fallbackCount++
                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                val saturation = hsv[1]
                val value = hsv[2]
                if (saturation < 0.16f || value < 0.10f || value > 0.98f) continue
                val brightnessWeight = 1f - abs(value - 0.62f) * 0.75f
                val weight = (0.25f + saturation * 1.35f) *
                    brightnessWeight.coerceAtLeast(0.25f)
                val bin = ((hsv[0] / 360f * bins).toInt()).coerceIn(0, bins - 1)
                scores[bin] += weight
                red[bin] += r * weight
                green[bin] += g * weight
                blue[bin] += b * weight
            }
        }

        fun binHsv(bin: Int): FloatArray? {
            if (scores[bin] <= 0f) return null
            val out = FloatArray(3)
            android.graphics.Color.RGBToHSV(
                (red[bin] / scores[bin]).toInt().coerceIn(0, 255),
                (green[bin] / scores[bin]).toInt().coerceIn(0, 255),
                (blue[bin] / scores[bin]).toInt().coerceIn(0, 255), out)
            // Mantem o matiz no centro do balde vencedor; a media RGB pode
            // atravessar a borda e puxar a cor pra um vizinho sem querer.
            out[0] = (bin + 0.5f) * 360f / bins
            return out
        }

        val ranked = scores.indices.sortedByDescending { scores[it] }
        val dominantBin = ranked.firstOrNull { scores[it] > 0f }
        if (dominantBin == null) {
            if (fallbackCount == 0) return null
            val avg = FloatArray(3)
            android.graphics.Color.RGBToHSV(
                (fallbackR / fallbackCount).toInt(),
                (fallbackG / fallbackCount).toInt(),
                (fallbackB / fallbackCount).toInt(), avg)
            // Capa quase cinza: usa o matiz medio, forcando cor suficiente
            // pra interface nao ficar apagada.
            val hue = if (avg[1] < 0.05f) 265f else avg[0]
            return RawCoverPalette(
                background = hsvColor(hue, 0.48f, 0.20f),
                accent = hsvColor(hue, 0.62f, 0.82f),
                accent2 = hsvColor(hue + 42f, 0.58f, 0.86f),
                lyric = hsvColor(hue, 0.28f, 0.96f))
        }

        val dominant = binHsv(dominantBin) ?: return null
        val secondaryBin = ranked.firstOrNull { bin ->
            if (scores[bin] <= 0f) return@firstOrNull false
            val distance = min(abs(bin - dominantBin), bins - abs(bin - dominantBin))
            distance >= 3 // pelo menos ~45 graus de distancia de matiz
        }
        val secondary = secondaryBin?.let { binHsv(it) }
        val accent = vivid(dominant)
        val accent2 = if (secondary != null) vivid(secondary, 0.50f, 0.66f, 0.95f)
            else hsvColor(dominant[0] + 42f, max(dominant[1], 0.55f), 0.88f)

        return RawCoverPalette(
            background = hsvColor(dominant[0], max(dominant[1], 0.45f), 0.22f),
            accent = accent,
            accent2 = accent2,
            lyric = hsvColor(dominant[0], min(max(dominant[1] * 0.55f, 0.24f), 0.48f),
                0.97f))
    } finally {
        if (scaled !== source) scaled.recycle()
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap? {
    if (drawable is BitmapDrawable) return drawable.bitmap
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 128
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 128
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

@Composable
fun rememberCoverPalette(song: Song?, style: StyleDef): CoverPalette {
    val ctx = LocalContext.current
    val fallback = remember(style.id) {
        RawCoverPalette(
            background = lerp(Bg, style.accent, 0.22f),
            accent = style.accent,
            accent2 = style.accent2,
            lyric = Color.White)
    }
    var raw by remember(song?.id, song?.thumb) {
        mutableStateOf(song?.let {
            coverPaletteCache[it.id + "|" + it.thumb]
        } ?: fallback)
    }

    LaunchedEffect(song?.id, song?.thumb) {
        val current = song ?: return@LaunchedEffect
        val key = current.id + "|" + current.thumb
        coverPaletteCache[key]?.let {
            raw = it
            return@LaunchedEffect
        }
        if (current.thumb.isBlank()) {
            raw = fallback
            return@LaunchedEffect
        }
        val extracted = try {
            val request = ImageRequest.Builder(ctx)
                .data(current.thumb.replace("w120-h120", "w300-h300"))
                .size(256)
                .allowHardware(false)
                .build()
            val result = Coil.imageLoader(ctx).execute(request)
            if (result is SuccessResult) {
                withContext(Dispatchers.Default) {
                    drawableToBitmap(result.drawable)?.let { paletteFromBitmap(it) }
                }
            } else null
        } catch (e: Exception) {
            null
        }
        if (extracted != null) {
            coverPaletteCache[key] = extracted
            raw = extracted
        } else if (coverPaletteCache[key] == null) {
            raw = fallback
        }
    }

    // Mistura um pouco da cor do estilo escolhido: a capa manda, mas um
    // player "verde streaming"/"vermelho music" nao perde a identidade.
    val targetBackground = lerp(raw.background, style.accent, 0.10f)
    val targetAccent = lerp(raw.accent, style.accent, 0.24f)
    val targetAccent2 = lerp(raw.accent2, style.accent2, 0.24f)
    val targetLyric = lerp(raw.lyric, Color.White, 0.35f)
    val spec = tween<Color>(750, easing = FastOutSlowInEasing)
    val background by animateColorAsState(targetBackground, spec,
        label = "cover-background")
    val accent by animateColorAsState(targetAccent, spec, label = "cover-accent")
    val accent2 by animateColorAsState(targetAccent2, spec, label = "cover-accent2")
    val lyric by animateColorAsState(targetLyric, spec, label = "cover-lyric")
    return CoverPalette(background, accent, accent2, lyric)
}
