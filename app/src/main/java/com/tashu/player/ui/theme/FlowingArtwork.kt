package com.tashu.player.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.exp
import kotlin.math.min

/*
 * Fond « Pochette animée », même méthode que celui de Spicy Lyrics (bibliothèque Kawarp) :
 *  1. la pochette est réduite à 128 px et très floutée (une fois par morceau) ;
 *  2. à chaque image, un champ de bruit simplex à deux octaves (grandes formes + détail), plus faible sur les
 *     bords, déforme cette image : les taches de couleur coulent et se mélangent ;
 *  3. sortie : vignette légère, saturation forte, luminosité réduite en mode sombre ;
 *  4. le temps avance plus ou moins vite selon l'énergie de la musique (calme ≈ 1, fort ≈ 4, pause ≈ 0,1), avec un
 *     léger zoom sur les passages forts.
 * Changement de pochette : l'ancienne reste affichée (et continue de couler) jusqu'à ce que la nouvelle soit floutée,
 * puis les deux se fondent dans le shader sur 1,2 s (courbe en cosinus) ; jamais de trou entre les deux.
 * Les 6 dernières pochettes floutées sont gardées : revenir à un album récent est instantané.
 * Le shader est calculé au tiers de la résolution (calque hors écran agrandi) : l'image est floue de toute façon.
 */

private const val BLUR_SIZE = 128
private const val RENDER_DIVISOR = 3f

// Bruit simplex 2D (Ashima Arts / Stefan Gustavson, licence MIT) et déformation de domaine.
private const val FLOW_SHADER = """
uniform shader image;
uniform shader previous;
uniform float iBlend;
uniform float2 iResolution;
uniform float iTime;
uniform float iScale;
uniform float iSaturation;
uniform float iBrightness;

float3 mod289(float3 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
float2 mod289(float2 x) { return x - floor(x * (1.0 / 289.0)) * 289.0; }
float3 permute(float3 x) { return mod289(((x * 34.0) + 1.0) * x); }

float snoise(float2 v) {
    const float4 C = float4(0.211324865405187, 0.366025403784439, -0.577350269189626, 0.024390243902439);
    float2 i = floor(v + dot(v, C.yy));
    float2 x0 = v - i + dot(i, C.xx);
    float2 i1 = (x0.x > x0.y) ? float2(1.0, 0.0) : float2(0.0, 1.0);
    float4 x12 = x0.xyxy + C.xxzz;
    x12.xy -= i1;
    i = mod289(i);
    float3 p = permute(permute(i.y + float3(0.0, i1.y, 1.0)) + i.x + float3(0.0, i1.x, 1.0));
    float3 m = max(0.5 - float3(dot(x0, x0), dot(x12.xy, x12.xy), dot(x12.zw, x12.zw)), 0.0);
    m = m * m; m = m * m;
    float3 x = 2.0 * fract(p * C.www) - 1.0;
    float3 h = abs(x) - 0.5;
    float3 ox = floor(x + 0.5);
    float3 a0 = x - ox;
    m *= 1.79284291400159 - 0.85373472095314 * (a0 * a0 + h * h);
    float3 g;
    g.x = a0.x * x0.x + h.x * x0.y;
    g.yz = a0.yz * x12.xz + h.yz * x12.yw;
    return 130.0 * dot(m, g);
}

half4 main(float2 fragCoord) {
    float2 uv0 = fragCoord / iResolution;
    float2 uv = (uv0 - 0.5) / iScale + 0.5;
    float t = iTime * 0.05;
    float2 c = uv - 0.5;
    float edge = 1.0 - smoothstep(0.0, 0.7, length(c));
    // Grandes formes lentes, puis détail.
    float n1 = snoise(uv * 0.35 + float2(t, t * 0.7));
    float n2 = snoise(uv * 0.35 + float2(-t * 0.8, t * 0.5) + float2(50.0, 50.0));
    float n3 = snoise(uv * 0.9 + float2(t * 1.2, -t) + float2(100.0, 0.0));
    float n4 = snoise(uv * 0.9 + float2(-t, t * 1.1) + float2(0.0, 100.0));
    float2 warp = float2(n1 * 0.65 + n3 * 0.35, n2 * 0.65 + n4 * 0.35) * edge;
    float2 w = clamp(uv + warp, 0.0, 1.0);
    half3 col = mix(previous.eval(w * iResolution).rgb, image.eval(w * iResolution).rgb, iBlend);
    float2 v = uv0 - 0.5;
    col *= 1.0 - dot(v, v) * 0.3;
    float gray = dot(col, half3(0.299, 0.587, 0.114));
    col = mix(half3(gray), col, iSaturation) * iBrightness;
    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

/** Pochettes affichée et précédente, et leurs BitmapShader (créés une fois par image). */
private class FadeState {
    var current: Bitmap? = null
    var previous: Bitmap? = null
    var startedAt = 0L
    private val shaders = HashMap<Bitmap, BitmapShader>()
    fun shaderFor(b: Bitmap): BitmapShader {
        // On ne garde que les shaders des deux pochettes en cours.
        if (shaders.size > 2) shaders.keys.retainAll(setOfNotNull(current, previous))
        return shaders.getOrPut(b) {
            BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
        }
    }
}

/** Dernières pochettes floutées (128 px : 64 Ko chacune). */
private object BlurCache {
    private val map = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 6
    }
    @Synchronized fun get(path: String): Bitmap? = map[path]
    @Synchronized fun put(path: String, b: Bitmap) { map[path] = b }
}

/** Pochette réduite à [BLUR_SIZE] px et floutée (4 passes de flou boîte séparable ≈ gaussien de 13 px). */
private suspend fun blurredCover(context: android.content.Context, path: String): Bitmap? = withContext(Dispatchers.Default) {
    val result = runCatching {
        context.imageLoader.execute(ImageRequest.Builder(context).data(path).size(BLUR_SIZE).allowHardware(false).build())
    }.getOrNull()
    val src = (result as? SuccessResult)?.drawable?.toBitmap() ?: return@withContext null
    val small = Bitmap.createScaledBitmap(src, BLUR_SIZE, BLUR_SIZE, true)
    val n = BLUR_SIZE
    val px = IntArray(n * n).also { small.getPixels(it, 0, n, 0, 0, n, n) }
    val tmp = IntArray(n * n)
    repeat(4) { boxBlur(px, tmp, n, 11, horizontal = true); boxBlur(tmp, px, n, 11, horizontal = false) }
    Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
}

private fun boxBlur(src: IntArray, dst: IntArray, n: Int, r: Int, horizontal: Boolean) {
    val win = 2 * r + 1
    for (line in 0 until n) {
        var rs = 0; var gs = 0; var bs = 0
        fun at(k: Int): Int {
            val c = k.coerceIn(0, n - 1)
            return if (horizontal) src[line * n + c] else src[c * n + line]
        }
        for (k in -r..r) { val p = at(k); rs += p shr 16 and 0xFF; gs += p shr 8 and 0xFF; bs += p and 0xFF }
        for (k in 0 until n) {
            val o = if (horizontal) line * n + k else k * n + line
            dst[o] = (0xFF shl 24) or ((rs / win) shl 16) or ((gs / win) shl 8) or (bs / win)
            val out = at(k - r); val inn = at(k + r + 1)
            rs += (inn shr 16 and 0xFF) - (out shr 16 and 0xFF)
            gs += (inn shr 8 and 0xFF) - (out shr 8 and 0xFF)
            bs += (inn and 0xFF) - (out and 0xFF)
        }
    }
}

@RequiresApi(33)
@Composable
internal fun FlowingArtwork(path: String?, dark: Boolean, modifier: Modifier, previewEnergy: Float? = null) {
    val context = LocalContext.current
    val pulse = LocalMusicPulse.current
    // Temps du champ de déformation et énergie de la musique, intégrés image par image.
    val clock = remember { FloatArray(3) } // temps, énergie lissée, vitesse lissée
    var frame by remember { mutableLongStateOf(0L) }
    val hidden = LocalBackdropHidden.current
    if (!hidden()) WhileStarted(pulse) { on -> if (on) pulse.acquire() else pulse.release() }
    LaunchedEffect(pulse, hidden) {
        var last = 0L
        while (true) {
            if (awaitVisible(hidden)) last = 0L
            withFrameMillis { t ->
            val dt = if (last == 0L) 0f else min(0.1f, (t - last) / 1000f)
            last = t
            val playing = previewEnergy != null || pulse.isPlaying
            val level = previewEnergy ?: if (playing) pulse.level(SystemClock.uptimeMillis()) else 0f
            // Énergie : montée en ~1,1 s, retombée en ~2,8 s.
            val tau = if (level > clock[1]) 1.1f else 2.8f
            clock[1] += (level - clock[1]) * (1f - exp(-dt / tau))
            val target = if (playing) (0.66f + (2.76f - 0.66f) * clock[1]) * 1.5f else 0.1f
            clock[2] += (target - clock[2]) * (1f - exp(-dt / 0.6f))
            clock[0] += dt * clock[2]
            frame = t
            }
        }
    }

    // Pochette affichée, précédente et début du fondu entre les deux.
    val fade = remember { FadeState() }
    LaunchedEffect(path) {
        val next = path?.let { p -> BlurCache.get(p) ?: blurredCover(context, p)?.also { BlurCache.put(p, it) } } ?: return@LaunchedEffect
        if (next === fade.current) return@LaunchedEffect
        fade.previous = fade.current ?: next
        fade.current = next
        fade.startedAt = SystemClock.uptimeMillis()
    }
    val shader = remember { RuntimeShader(FLOW_SHADER) }

    Box(modifier.fillMaxSize().background(if (dark) Color.Black else Color(0xFFEDE7EA))) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val w = constraints.maxWidth / RENDER_DIVISOR
            val h = constraints.maxHeight / RENDER_DIVISOR
            Canvas(
                Modifier
                    .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                    .graphicsLayer {
                        // Rendu au tiers de la résolution, puis agrandi.
                        compositingStrategy = CompositingStrategy.Offscreen
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = RENDER_DIVISOR; scaleY = RENDER_DIVISOR
                    },
            ) {
                if (frame < 0L) return@Canvas // lecture de [frame] : redessin à chaque image
                val cur = fade.current ?: return@Canvas
                if (size.minDimension < 1f) return@Canvas
                val m = Matrix().apply { setScale(size.width / BLUR_SIZE, size.height / BLUR_SIZE) }
                shader.setInputShader("image", fade.shaderFor(cur).apply { setLocalMatrix(m) })
                shader.setInputShader("previous", fade.shaderFor(fade.previous ?: cur).apply { setLocalMatrix(m) })
                val p = ((SystemClock.uptimeMillis() - fade.startedAt) / 1_200f).coerceIn(0f, 1f)
                shader.setFloatUniform("iBlend", 0.5f - 0.5f * kotlin.math.cos(p * Math.PI.toFloat()))
                shader.setFloatUniform("iResolution", size.width, size.height)
                shader.setFloatUniform("iTime", clock[0])
                shader.setFloatUniform("iScale", 1f + 0.025f * clock[1] * 1.5f)
                shader.setFloatUniform("iSaturation", if (dark) 3.0f else 2.2f)
                shader.setFloatUniform("iBrightness", if (dark) 0.62f else 1.0f)
                drawRect(ShaderBrush(shader))
            }
        }
        // Mode clair : léger voile blanc pour que le texte sombre reste lisible.
        if (!dark) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.10f), 1f to Color.White.copy(alpha = 0.35f))))
    }
}
