package com.tashu.player.ui.nowplaying

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tashu.player.playback.dsp.SpectrumAnalyzer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// ---------------------------------------------------------------------------------------------
// 1. Disque
// ---------------------------------------------------------------------------------------------

/**
 * Vinyle qui tourne, comme dans la platine : étiquette = la pochette, sillons qui s'allument par bande de
 * fréquence (graves près de l'étiquette, aigus au bord). La vitesse monte avec les graves, le bord flashe
 * sur les coups de basse, le reflet reste fixe pendant que le disque tourne. À l'arrêt, le disque s'arrête.
 */
@Composable
internal fun DiscVisualizer(spectrum: SpectrumState, artworkPath: String?, colors: List<Color>) {
    val cover = rememberCoverBitmap(artworkPath)
    val spin = remember { FloatArray(1) } // angle (degrés)
    val last = remember { LongArray(1) } // temps de la dernière image
    Canvas(Modifier.fillMaxSize()) {
        if (size.minDimension < 1f) return@Canvas
        val t = spectrum.timeMs
        val dt = if (last[0] == 0L) 0f else ((t - last[0]) / 1000f).coerceIn(0f, 0.1f)
        last[0] = t
        if (spectrum.fresh) spin[0] = (spin[0] + dt * (150f + 160f * spectrum.bass + 120f * spectrum.beat)) % 360f

        val c = center
        val r = min(size.width, size.height) / 2f * 0.95f
        val labelR = r * 0.36f
        val grooveFrom = r * 0.40f
        val grooveTo = r * 0.985f

        // Halo derrière le disque sur les coups de basse.
        drawCircle(
            Brush.radialGradient(listOf(glowing(colors.first(), 0.1f).copy(alpha = 0.55f * spectrum.beat * spectrum.beatStrength), Color.Transparent), c, r * 1.15f),
            r * 1.15f, c,
        )
        // Vinyle.
        drawCircle(Brush.radialGradient(listOf(Color(0xFF1C1C1E), Color(0xFF0B0B0C)), c, r), r, c)
        // Sillons : fines alternances sombres / claires.
        val grooves = 70
        for (i in 0 until grooves) {
            val rr = grooveFrom + (grooveTo - grooveFrom) * i / grooves
            drawCircle(if (i % 2 == 0) Color.White.copy(alpha = 0.035f) else Color.Black.copy(alpha = 0.5f), rr, c, style = Stroke(1f))
        }
        // Bandes de fréquence allumées.
        val n = spectrum.level.size
        val ring = (grooveTo - grooveFrom) / n
        for (b in 0 until n) {
            val v = spectrum.level[b].pow(2.4f)
            if (v < 0.03f) continue
            val color = paletteAt(colors, b / (n - 1f))
            drawCircle(color.copy(alpha = 0.9f * v), grooveFrom + (b + 0.5f) * ring, c, style = Stroke(ring * 0.75f))
        }
        // Reflet fixe (la lumière ne tourne pas avec le disque).
        drawCircle(
            Brush.sweepGradient(
                0f to Color.Transparent, 0.10f to Color.White.copy(alpha = 0.10f), 0.20f to Color.Transparent,
                0.55f to Color.Transparent, 0.62f to Color.White.copy(alpha = 0.07f), 0.70f to Color.Transparent, 1f to Color.Transparent,
                center = c,
            ),
            r, c, blendMode = BlendMode.Plus,
        )
        // Bord qui flashe sur les coups de basse.
        drawCircle(glowing(colors.first(), 0.4f).copy(alpha = 0.15f + 0.6f * spectrum.beat), r, c, style = Stroke(2.dp.toPx()))

        // Étiquette = pochette, qui tourne.
        rotate(spin[0], c) {
            val label = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, labelR)) }
            clipPath(label) {
                if (cover != null) {
                    val d = (labelR * 2f).roundToInt()
                    drawImage(cover, dstOffset = IntOffset((c.x - labelR).roundToInt(), (c.y - labelR).roundToInt()), dstSize = IntSize(d, d))
                } else {
                    drawCircle(Brush.linearGradient(colors.take(2).let { if (it.size < 2) it + it else it }), labelR, c)
                }
            }
            // Repère sur l'étiquette pour bien voir la rotation.
            drawLine(Color.White.copy(alpha = 0.5f), Offset(c.x, c.y - labelR * 0.92f), Offset(c.x, c.y - labelR * 0.78f), 2.dp.toPx(), cap = StrokeCap.Round)
        }
        drawCircle(Color.Black.copy(alpha = 0.35f), labelR, c, style = Stroke(1.5.dp.toPx()))
        // Trou central et axe.
        drawCircle(Color(0xFF0B0B0C), r * 0.035f, c)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFE0E0E0), Color(0xFF8A8A8A)), c, r * 0.022f), r * 0.022f, c)
    }
}

// ---------------------------------------------------------------------------------------------
// 2. Pochette liquide
// ---------------------------------------------------------------------------------------------

private const val RIPPLE_SHADER = """
uniform shader content;
uniform float2 size;
uniform float4 r0;
uniform float4 r1;
uniform float4 r2;
uniform float4 r3;
uniform float treble;

float2 rip(float2 p, float4 r, inout float crest) {
    if (r.y <= 0.0) return float2(0.0);
    float2 c = r.zw * size;
    float2 d = p - c;
    float dist = length(d) + 0.001;
    float radius = r.x * size.x * 0.75;
    float w = size.x * 0.06;
    float x = (dist - radius) / w;
    float env = exp(-x * x) * exp(-r.x * 1.6) * r.y;
    float s = sin(x * 3.0);
    crest += env * max(0.0, s);
    return (d / dist) * s * env * size.x * 0.035;
}

half4 main(float2 p) {
    float crest = 0.0;
    float2 off = rip(p, r0, crest) + rip(p, r1, crest) + rip(p, r2, crest) + rip(p, r3, crest);
    float2 lim = size - 1.0;
    half4 base = content.eval(clamp(p + off, float2(0.0), lim));
    half red = content.eval(clamp(p + off * 1.3, float2(0.0), lim)).r;
    half blue = content.eval(clamp(p + off * 0.7, float2(0.0), lim)).b;
    half3 col = half3(red, base.g, blue) + half3(crest * (0.10 + 0.30 * treble));
    return half4(col, base.a);
}
"""

/**
 * La pochette reste entière et nette ; chaque coup de basse lâche une onde, comme une goutte dans l'eau,
 * avec la réfraction et les franges colorées du verre de l'appli. Les aigus font briller la crête des ondes.
 * Android 13+ (shader AGSL) ; avant, de simples cercles lumineux remplacent la déformation.
 */
@Composable
internal fun LiquidVisualizer(spectrum: SpectrumState, artworkPath: String?) {
    // Ondes en cours, 4 au plus. Pas d'état Compose : tout est lu et écrit pendant le dessin.
    val ripples = remember { ArrayDeque<Ripple>() }
    val lastBeat = remember { IntArray(1) { -1 } }
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(RIPPLE_SHADER) }.getOrNull() else null }

    fun refresh(t: Long) {
        if (spectrum.beatCount != lastBeat[0]) {
            if (lastBeat[0] >= 0) {
                val n = spectrum.beatCount
                val jitter = 0.16f
                ripples.addLast(Ripple(t, spectrum.beatStrength, 0.5f + jitter * sin(n * 2.4f), 0.5f + jitter * cos(n * 1.7f)))
                while (ripples.size > 4) ripples.removeFirst()
            }
            lastBeat[0] = spectrum.beatCount
        }
        while (ripples.isNotEmpty() && t - ripples.first().start > 2600L) ripples.removeFirst()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = spectrum.timeMs
                refresh(t)
                val s = 1f + 0.03f * spectrum.beat * spectrum.beatStrength + 0.015f * spectrum.bass
                scaleX = s; scaleY = s
                // Pas d'onde en cours : pas de shader du tout.
                renderEffect = null
                if (shader != null && Build.VERSION.SDK_INT >= 33 && ripples.isNotEmpty() && size.minDimension >= 1f) {
                    shader.setFloatUniform("size", size.width, size.height)
                    for (i in 0 until 4) {
                        val r = ripples.getOrNull(i)
                        if (r == null) shader.setFloatUniform("r$i", 0f, 0f, 0f, 0f)
                        else shader.setFloatUniform("r$i", (t - r.start) / 1000f, r.strength, r.x, r.y)
                    }
                    shader.setFloatUniform("treble", spectrum.treble)
                    renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
                }
            },
    ) {
        if (artworkPath != null) {
            AsyncImage(model = artworkPath, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (shader == null) {
            Canvas(Modifier.fillMaxSize()) {
                val t = spectrum.timeMs
                for (r in ripples) {
                    val age = (t - r.start) / 1000f
                    val alpha = (1f - age / 2.6f).coerceIn(0f, 1f) * r.strength * 0.6f
                    drawCircle(Color.White.copy(alpha = alpha), age * size.width * 0.75f, Offset(r.x * size.width, r.y * size.height), style = Stroke(3.dp.toPx()))
                }
            }
        }
    }
}

/** Onde lâchée par un coup de basse : début (ms), force, centre en fraction de la pochette. */
private class Ripple(val start: Long, val strength: Float, val x: Float, val y: Float)

// ---------------------------------------------------------------------------------------------
// 3. Oscilloscope stéréo
// ---------------------------------------------------------------------------------------------

/**
 * Le vrai signal gauche / droite en goniomètre : son mono = trait vertical, stéréo large = forme ronde qui danse.
 * Trace lumineuse aux couleurs de la pochette, rémanence des 4 dernières images comme un écran phosphore,
 * gain automatique pour que les morceaux calmes remplissent aussi l'écran.
 */
@Composable
internal fun ScopeVisualizer(spectrum: SpectrumState, analyzer: SpectrumAnalyzer, colors: List<Color>) {
    val trail = remember { ArrayDeque<Path>() }
    val peak = remember { FloatArray(1) { 0.2f } }
    Canvas(Modifier.fillMaxSize()) {
        if (spectrum.timeMs < 0L || size.minDimension < 1f) return@Canvas
        val c = center
        val r = min(size.width, size.height) / 2f * 0.92f
        val color = glowing(colors.first(), 0.15f)
        drawCircle(Brush.radialGradient(listOf(colors.first().copy(alpha = 0.16f), Color.Transparent), c, r * 1.2f), r * 1.2f, c)
        // Graticule.
        val grid = Color.White.copy(alpha = 0.07f)
        drawCircle(grid, r, c, style = Stroke(1f))
        drawCircle(grid, r * 0.5f, c, style = Stroke(1f))
        drawLine(grid, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1f)
        drawLine(grid, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1f)
        drawLine(grid, Offset(c.x - r * 0.707f, c.y - r * 0.707f), Offset(c.x + r * 0.707f, c.y + r * 0.707f), 1f)
        drawLine(grid, Offset(c.x - r * 0.707f, c.y + r * 0.707f), Offset(c.x + r * 0.707f, c.y - r * 0.707f), 1f)

        if (spectrum.fresh) {
            val n = 1024
            val mask = SpectrumAnalyzer.SCOPE_N - 1
            val pos = analyzer.scopePos
            var maxAbs = 0f
            for (i in 0 until n) {
                val idx = (pos - n + i) and mask
                maxAbs = max(maxAbs, max(abs(analyzer.scopeL[idx]), abs(analyzer.scopeR[idx])))
            }
            peak[0] = max(maxAbs, peak[0] * 0.97f).coerceAtLeast(0.05f)
            val gain = 0.75f / peak[0] * r
            val path = Path()
            for (i in 0 until n) {
                val idx = (pos - n + i) and mask
                val l = analyzer.scopeL[idx]
                val rr = analyzer.scopeR[idx]
                val x = c.x + (l - rr) * 0.7071f * gain
                val y = c.y - (l + rr) * 0.7071f * gain
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            trail.addLast(path)
            while (trail.size > 4) trail.removeFirst()
        } else if (trail.isNotEmpty()) {
            trail.removeFirst()
        }
        trail.forEachIndexed { i, p ->
            val age = trail.size - 1 - i // 0 = image en cours
            val fade = 1f / (1f + age * 1.6f)
            drawPath(p, color.copy(alpha = 0.10f * fade), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
            drawPath(p, color.copy(alpha = 0.75f * fade), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round), blendMode = BlendMode.Plus)
        }
        // Point central quand il n'y a rien.
        if (trail.isEmpty()) drawCircle(color.copy(alpha = 0.6f), 2.5.dp.toPx(), c)
    }
}

// ---------------------------------------------------------------------------------------------
// 4. Paroles qui frappent
// ---------------------------------------------------------------------------------------------

/**
 * La ligne de paroles en cours en très grand, qui grossit et tremble sur chaque coup de basse, aux couleurs
 * de la pochette. Sans paroles synchronisées : titre et artiste à la place.
 */
@Composable
internal fun LyricsVisualizer(
    spectrum: SpectrumState,
    artworkPath: String?,
    colors: List<Color>,
    lyricLine: String?,
    title: String,
    artist: String,
) {
    val line = lyricLine?.trim()?.takeIf { it.isNotEmpty() }
    // Couleur la plus vive de la pochette (la palette arrive triée par [vivid]).
    val accent = colors.firstOrNull() ?: Color.White
    val ink = glowing(accent, if (luminance(accent) < 0.45f) 0.4f else 0.15f)

    Box(Modifier.fillMaxSize()) {
        if (artworkPath != null) {
            AsyncImage(
                model = artworkPath, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(40.dp) else Modifier)
                    .graphicsLayer { alpha = 0.45f },
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.7f)))))
        // Lueur qui respire avec les graves.
        Canvas(Modifier.fillMaxSize()) {
            if (spectrum.timeMs < 0L || size.minDimension < 1f) return@Canvas // lecture de timeMs : redessin à chaque image
            val glow = 0.10f + 0.35f * spectrum.beat * spectrum.beatStrength + 0.1f * spectrum.bass
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = glow), Color.Transparent), center, size.minDimension * 0.6f), size.minDimension * 0.6f, center)
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
            val text = line ?: title.ifBlank { "Tashu" }
            val boxWidth = maxWidth.value
            AnimatedContent(
                targetState = text,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith fadeOut() },
                label = "lyricLine",
            ) { shown ->
                val fontSize = (boxWidth * 1.55f / sqrt(shown.length.coerceAtLeast(4).toFloat())).coerceIn(22f, 64f)
                val showArtist = shown != line && artist.isNotBlank()
                Column(
                    Modifier.graphicsLayer {
                        val hit = spectrum.beat * spectrum.beatStrength
                        val s = 1f + 0.08f * hit
                        scaleX = s; scaleY = s
                        translationX = sin(spectrum.seconds * 110f) * hit * 5.dp.toPx()
                        translationY = cos(spectrum.seconds * 130f) * hit * 3.dp.toPx()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        shown,
                        style = TextStyle(
                            fontSize = fontSize.sp, lineHeight = (fontSize * 1.05f).sp, fontWeight = FontWeight.Black,
                            letterSpacing = (-0.02f * fontSize).sp, color = ink, textAlign = TextAlign.Center,
                            shadow = Shadow(accent.copy(alpha = 0.7f), Offset.Zero, 24f),
                        ),
                        maxLines = 5, overflow = TextOverflow.Ellipsis,
                    )
                    if (showArtist) {
                        Text(
                            artist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun luminance(c: Color): Float = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

// ---------------------------------------------------------------------------------------------
// 5. Nuage
// ---------------------------------------------------------------------------------------------

/**
 * Le nuage vivant de l'appli ramassé dans la pochette : six fumées colorées qui dérivent, gonflent avec leur
 * bande de fréquence, sont soufflées vers l'extérieur par les coups de basse et s'étirent avec les aigus.
 */
@Composable
internal fun CloudVisualizer(spectrum: SpectrumState, colors: List<Color>) {
    val hues = remember(colors) { distinctHues(colors, 4) }
    Canvas(
        Modifier
            .fillMaxSize()
            .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(18.dp) else Modifier),
    ) {
        if (spectrum.timeMs < 0L || size.minDimension < 1f) return@Canvas
        val t = spectrum.seconds
        val w = size.width
        val h = size.height
        val hit = spectrum.beat * spectrum.beatStrength
        // Bandes suivies par chaque fumée : graves, bas-médiums, médiums, haut-médiums, aigus, graves.
        val groups = intArrayOf(0, 8, 16, 26, 36, 3)
        for (i in 0 until 6) {
            val from = groups[i]
            var g = 0f
            for (b in from until min(from + 8, spectrum.level.size)) g += spectrum.level[b]
            g /= 8f
            val ax = 0.21f + 0.07f * i
            val ay = 0.17f + 0.05f * ((i * 7) % 5)
            val dirX = sin(t * ax + i * 1.3f)
            val dirY = cos(t * ay + i * 2.1f)
            val push = 1f + 0.35f * hit
            val p = Offset(w / 2f + dirX * w * 0.22f * push, h / 2f + dirY * h * 0.22f * push)
            val radius = w * (0.26f + 0.24f * g + 0.08f * hit)
            val color = hues[i % hues.size]
            withTransform({ scale(1f + spectrum.treble * 0.7f, 1f - spectrum.treble * 0.25f, p) }) {
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.55f + 0.4f * g), color.copy(alpha = 0.3f), Color.Transparent), p, radius),
                    radius, p,
                )
            }
        }
    }
}
