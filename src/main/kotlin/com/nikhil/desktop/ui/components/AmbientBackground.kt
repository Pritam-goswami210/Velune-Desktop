package com.nikhil.desktop.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.nikhil.desktop.model.DesktopTrack
import com.nikhil.desktop.ui.theme.VelunePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Mood hint derived from keyword metadata only — never a claim of real emotion detection. */
enum class AmbientMood { Neutral, Energetic, Romantic, Emotional, Chill }

/** Which screen is rendering the palette. Same palette, different light composition. */
enum class AmbientMode { NowPlaying, Lyrics }

private val EnergeticWords = setOf(
    "party", "dance", "remix", "bass", "club", "edm", "rock", "dhamaka", "beat", "beats",
    "workout", "hype", "anthem", "festival", "rave",
)
private val RomanticWords = setOf(
    "love", "romance", "heart", "kiss", "valentine", "ishq", "pyar", "pyaar", "kadhal",
    "dil", "sanam", "sweetheart", "darling", "forever",
)
private val EmotionalWords = setOf(
    "sad", "tears", "broke", "cry", "lonely", "goodbye", "memories", "yaad", "alone",
    "regret", "broken", "miss", "without", "pain", "hurt", "lullaby",
)
private val ChillWords = setOf(
    "chill", "lofi", "lo-fi", "acoustic", "calm", "sleep", "relax", "rain", "ocean",
    "ambient", "study", "coffee", "night", "slow", "soft", "dream",
)

/**
 * Keyword hint from the track's own text (title / album / artist). Returns Neutral when no
 * keyword matches. This is deliberately a simple lookup, not sentiment analysis.
 */
internal fun ambientMoodFor(vararg text: String?): AmbientMood {
    val haystack = text.filterNotNull().joinToString(" ").lowercase()
    if (haystack.isBlank()) return AmbientMood.Neutral
    val words = Regex("[a-z]+").findAll(haystack).map { it.value }.toSet()
    fun hasAny(set: Set<String>) = words.any { it in set }
    return when {
        hasAny(RomanticWords) -> AmbientMood.Romantic
        hasAny(ChillWords) -> AmbientMood.Chill
        hasAny(EmotionalWords) -> AmbientMood.Emotional
        hasAny(EnergeticWords) -> AmbientMood.Energetic
        else -> AmbientMood.Neutral
    }
}

/** Artwork-derived ambient colours. [fallback] is true when no usable artwork was available. */
data class AmbientPalette(
    val primary: Color,
    val secondary: Color,
    val fallback: Boolean = false,
    val mood: AmbientMood = AmbientMood.Neutral,
)

/** Resolved ambience for a track: a composed, screen-independent colour palette. */
data class AmbientArtwork(
    val palette: AmbientPalette,
) {
    companion object {
        val Fallback = AmbientArtwork(
            palette = AmbientPalette(
                primary = Color(0xFF3F6B4E),
                secondary = Color(0xFF2C4A63),
                fallback = true,
            ),
        )
    }
}

/** sRGB channel to linear light. */
private fun srgbToLinear(c: Float): Float =
    if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

/** OKLab L/a/b from linear sRGB — perceptual lightness and chroma without extra dependencies. */
private fun oklab(r: Float, g: Float, b: Float): FloatArray {
    val lr = srgbToLinear(r)
    val lg = srgbToLinear(g)
    val lb = srgbToLinear(b)
    val l = 0.4122214708f * lr + 0.5363325363f * lg + 0.0514459929f * lb
    val m = 0.2119034982f * lr + 0.6806995451f * lg + 0.1073969566f * lb
    val s = 0.0883024619f * lr + 0.2817188376f * lg + 0.6299787005f * lb
    val l_ = l.pow(1f / 3f)
    val m_ = m.pow(1f / 3f)
    val s_ = s.pow(1f / 3f)
    return floatArrayOf(
        0.2104542553f * l_ + 0.7936177850f * m_ - 0.0040720468f * s_,
        1.9779984951f * l_ - 2.4285922050f * m_ + 0.4505937099f * s_,
        0.0259040371f * l_ + 0.7827717662f * m_ - 0.8086757660f * s_,
    )
}

/** OKLab L/a/b to 0..1 sRGB. */
private fun oklabToRgb(L: Float, a: Float, b: Float): FloatArray {
    val l_ = L + 0.3963377774f * a + 0.2158037573f * b
    val m_ = L - 0.1055613458f * a - 0.0638541728f * b
    val s_ = L - 0.0894841775f * a - 1.2914855480f * b
    val l = l_ * l_ * l_
    val m = m_ * m_ * m_
    val s = s_ * s_ * s_
    fun linearToSrgb(c: Float): Float {
        val cl = c.coerceIn(0f, 1f)
        return if (cl <= 0.0031308f) 12.92f * cl else 1.055f * cl.pow(1f / 2.4f) - 0.055f
    }
    return floatArrayOf(
        linearToSrgb(+4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s),
        linearToSrgb(-1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s),
        linearToSrgb(-0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s),
    )
}

/**
 * Maps an artwork cluster into a restrained light colour suitable for a dark canvas:
 * hue comes from the artwork, chroma is moderated, and OKLab lightness is capped so the
 * result is luminous but never muddy, neon or glare-inducing.
 */
internal fun ambientLightColor(r: Int, g: Int, b: Int, mood: AmbientMood = AmbientMood.Neutral): Color {
    val lab = oklab(r / 255f, g / 255f, b / 255f)
    val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
    val chromaScale = when (mood) {
        AmbientMood.Energetic -> 1.10f
        AmbientMood.Romantic -> 0.95f
        AmbientMood.Emotional -> 0.72f
        AmbientMood.Chill -> 0.82f
        AmbientMood.Neutral -> 0.95f
    }
    val targetChroma = (chroma * chromaScale).coerceIn(0.035f, 0.135f)
    val ratio = if (chroma > 0.0001f) targetChroma / chroma else 0f
    val lightness = (0.48f + lab[0] * 0.24f).coerceIn(0.42f, 0.66f)
    val rgb = oklabToRgb(lightness, lab[1] * ratio, lab[2] * ratio)
    return Color(rgb[0], rgb[1], rgb[2])
}

/**
 * Extracts two distinct representative clusters from RGBA8888 [pixels]. Returns null when
 * the image has no usable opaque pixels. Uses 4-bit-per-channel bucketing plus OKLab
 * perceptual filtering to discard near-black, near-white and achromatic samples.
 */
internal fun analyzeArtworkPixels(
    pixels: ByteArray,
    width: Int,
    height: Int,
    mood: AmbientMood = AmbientMood.Neutral,
): Pair<AmbientPalette, ImageBitmap?>? {
    if (width <= 0 || height <= 0) return null
    if (width.toLong() * height.toLong() * 4L > pixels.size.toLong()) return null

    val bucketCount = IntArray(4096)
    val sumR = LongArray(4096)
    val sumG = LongArray(4096)
    val sumB = LongArray(4096)
    val samples = 160_000
    val totalPixels = width * height
    val step = max(1, totalPixels / samples)

    var idx = 0
    while (idx < totalPixels) {
        val p = idx * 4
        val a = pixels[p + 3].toInt() and 0xFF
        if (a >= 192) {
            val r = pixels[p].toInt() and 0xFF
            val g = pixels[p + 1].toInt() and 0xFF
            val b = pixels[p + 2].toInt() and 0xFF
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            bucketCount[key]++
            sumR[key] += r.toLong()
            sumG[key] += g.toLong()
            sumB[key] += b.toLong()
        }
        idx += step
    }

    data class Bucket(val r: Int, val g: Int, val b: Int, val weight: Float, val L: Float, val a: Float, val bb: Float)

    val buckets = ArrayList<Bucket>(64)
    for (key in 0 until 4096) {
        val count = bucketCount[key]
        if (count == 0) continue
        val r = (sumR[key] / count).toInt()
        val g = (sumG[key] / count).toInt()
        val b = (sumB[key] / count).toInt()
        val lab = oklab(r / 255f, g / 255f, b / 255f)
        val L = lab[0]
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        // Drop near-black, blown-out and grey samples: they produce muddy light.
        val lightnessGate = ((L - 0.22f) / 0.18f).coerceIn(0f, 1f) * ((0.92f - L) / 0.14f).coerceIn(0f, 1f)
        val chromaGate = ((chroma - 0.024f) / 0.06f).coerceIn(0f, 1f)
        val weight = count.toFloat() * chromaGate * lightnessGate
        if (weight > 0f) buckets.add(Bucket(r, g, b, weight, L, lab[1], lab[2]))
    }
    if (buckets.isEmpty()) return null
    buckets.sortByDescending { it.weight }
    val top = buckets.first()

    fun perceptualDistance(other: Bucket): Float {
        val dL = (other.L - top.L) * 1.4f
        val da = other.a - top.a
        val db = other.bb - top.bb
        return sqrt(dL * dL + da * da + db * db)
    }

    // Prefer a distinctly different hue family with meaningful support, not a near-duplicate.
    val second = buckets.drop(1)
        .filter { perceptualDistance(it) >= 0.085f }
        .maxByOrNull { it.weight * (0.6f + perceptualDistance(it) * 4f) }

    val primary = ambientLightColor(top.r, top.g, top.b, mood)
    val secondary = if (second != null) {
        ambientLightColor(second.r, second.g, second.b, mood)
    } else {
        // Rotate ~55° in OKLab a/b space to create an analogous supporting light.
        val angle = 0.96f
        val ca = kotlin.math.cos(angle)
        val sa = kotlin.math.sin(angle)
        val lab = oklab(primary.red, primary.green, primary.blue)
        val rgb = oklabToRgb(0.50f, lab[1] * ca - lab[2] * sa, lab[1] * sa + lab[2] * ca)
        Color(rgb[0], rgb[1], rgb[2])
    }
    val palette = AmbientPalette(primary = primary, secondary = secondary, fallback = false, mood = mood)
    return palette to null
}

/** Reads an [ImageBitmap]'s RGBA pixels and derives its ambient palette. */
internal fun analyzeArtwork(
    image: ImageBitmap,
    mood: AmbientMood = AmbientMood.Neutral,
): AmbientArtwork? {
    return runCatching {
        val skiaBitmap = image.asSkiaBitmap()
        val w = skiaBitmap.width
        val h = skiaBitmap.height
        if (w <= 0 || h <= 0) return null
        val info = ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        val pixels = skiaBitmap.readPixels(info, w * 4, 0, 0) ?: return null
        val (palette, _) = analyzeArtworkPixels(pixels, w, h, mood) ?: return null
        AmbientArtwork(palette = palette)
    }.getOrNull()
}

/** Small LRU of already-analysed artwork URLs so revisiting a track is instant. */
private object AmbientCache {
    private val entries = object : LinkedHashMap<String, AmbientArtwork>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AmbientArtwork>?): Boolean =
            size > 12
    }

    fun get(key: String): AmbientArtwork? = synchronized(entries) { entries[key] }

    fun put(key: String, value: AmbientArtwork) = synchronized(entries) { entries[key] = value }
}

/**
 * Loads the track's real artwork through the existing [ArtworkLoader] and derives ambient
 * colours. While a new track's artwork is loading, the previous ambience is kept so the
 * background can cross-fade instead of flashing to a fallback.
 */
@Composable
fun rememberAmbientArtwork(track: DesktopTrack?): AmbientArtwork {
    val url = track?.artworkUrl
    val key = url ?: track?.id
    var ambience by remember { mutableStateOf(AmbientArtwork.Fallback) }
    LaunchedEffect(track?.id, key) {
        if (track == null || key == null) {
            ambience = AmbientArtwork.Fallback
            return@LaunchedEffect
        }
        AmbientCache.get(key)?.let {
            ambience = it
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.Default) {
            val image = ArtworkLoader.app.load(url, track.id) ?: return@withContext null
            val mood = ambientMoodFor(track.title, track.album?.title, track.artistDisplay)
            analyzeArtwork(image, mood)
        }
        ambience = loaded?.also { AmbientCache.put(key, it) } ?: AmbientArtwork.Fallback
    }
    return ambience
}

/**
 * Independent ambient lighting composition inspired by the album artwork — the artwork is
 * never stretched or blurred across the screen. Layers: dark foundation, primary and
 * secondary radial light pools, optional accent light, and readability scrims.
 * Colours cross-fade on track changes; motion is a single slow (30s) reversed loop.
 */
@Composable
fun DynamicBackdrop(
    artwork: AmbientArtwork,
    modifier: Modifier = Modifier,
    mode: AmbientMode = AmbientMode.NowPlaying,
    intensity: Float = 1f,
) {
    val palette = artwork.palette
    val primaryColor = animateColorAsState(palette.primary, tween(1200), label = "ambientPrimary")
    val secondaryColor = animateColorAsState(palette.secondary, tween(1200), label = "ambientSecondary")
    val drift = rememberInfiniteTransition(label = "ambientDrift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(30_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "ambientDriftValue",
    )
    val reading = mode == AmbientMode.Lyrics
    Canvas(modifier = modifier.fillMaxSize()) {
        val primary = primaryColor.value
        val secondary = secondaryColor.value
        val d = drift.value
        val w = size.width
        val h = size.height
        val minDim = min(w, h)
        val maxDim = max(w, h)
        val k = intensity.coerceIn(0f, 1.5f)

        // 1. Stable dark foundation.
        drawRect(VelunePalette.Background)

        if (!reading) {
            // Now Playing: cinematic, artwork-centred lighting.
            val primaryRadius = minDim * (0.88f + 0.04f * d)
            drawRect(
                Brush.radialGradient(
                    0f to primary.copy(alpha = (0.30f * k).coerceIn(0f, 0.44f)),
                    0.52f to primary.copy(alpha = (0.11f * k).coerceIn(0f, 0.18f)),
                    1f to Color.Transparent,
                    center = Offset(w * (0.36f - 0.03f * d), h * (0.46f + 0.02f * d)),
                    radius = primaryRadius,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    0f to secondary.copy(alpha = (0.24f * k).coerceIn(0f, 0.36f)),
                    0.55f to secondary.copy(alpha = (0.08f * k).coerceIn(0f, 0.14f)),
                    1f to Color.Transparent,
                    center = Offset(w * (0.80f + 0.03f * d), h * (0.24f - 0.03f * d)),
                    radius = maxDim * 0.60f,
                ),
            )
            // Subtle third light behind the metadata / transport column.
            drawRect(
                Brush.radialGradient(
                    0f to primary.copy(alpha = (0.10f * k).coerceIn(0f, 0.16f)),
                    1f to Color.Transparent,
                    center = Offset(w * (0.68f - 0.02f * d), h * (0.72f + 0.02f * d)),
                    radius = maxDim * 0.46f,
                ),
            )
        } else {
            // Lyrics: darker reading foundation with controlled outer-edge lighting.
            drawRect(
                Brush.radialGradient(
                    0f to primary.copy(alpha = (0.07f * k).coerceIn(0f, 0.10f)),
                    0.68f to primary.copy(alpha = (0.045f * k).coerceIn(0f, 0.07f)),
                    1f to Color.Transparent,
                    center = Offset(w * (0.08f + 0.03f * d), h * 0.32f),
                    radius = maxDim * 0.62f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    0f to secondary.copy(alpha = (0.08f * k).coerceIn(0f, 0.12f)),
                    0.62f to secondary.copy(alpha = (0.04f * k).coerceIn(0f, 0.06f)),
                    1f to Color.Transparent,
                    center = Offset(w * (0.94f - 0.03f * d), h * (0.78f - 0.02f * d)),
                    radius = maxDim * 0.58f,
                ),
            )
            // Quiet pool behind the central reading column for depth without glare.
            drawRect(
                Brush.radialGradient(
                    0f to primary.copy(alpha = (0.045f * k).coerceIn(0f, 0.07f)),
                    1f to Color.Transparent,
                    center = Offset(w / 2f, h / 2f),
                    radius = minDim * 0.70f,
                ),
            )
        }

        // 2. Readability scrim: protect text near the top and bottom edges.
        drawRect(
            Brush.verticalGradient(
                0f to VelunePalette.Background.copy(alpha = if (reading) 0.55f else 0.22f),
                0.35f to Color.Transparent,
                0.72f to Color.Transparent,
                1f to VelunePalette.Background.copy(alpha = if (reading) 0.68f else 0.60f),
            ),
        )
        drawRect(
            Brush.radialGradient(
                0.42f to Color.Transparent,
                1f to Color.Black.copy(alpha = if (reading) 0.42f else 0.26f),
                center = Offset(w / 2f, h / 2f),
                radius = maxDim * 0.78f,
            ),
        )
        // Tiny grain-free highlight pin on the far corner to avoid a flat wash.
        drawRect(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = if (reading) 0.015f else 0.035f),
                1f to Color.Transparent,
                center = Offset(w * 0.86f, h * 0.06f),
                radius = minDim * 0.55f,
            ),
        )
    }
}
