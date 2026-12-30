package com.tashu.player.ui.nowplaying

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

/*
 * Matière du disque des stems : un galet de caoutchouc mat, calculé en relief pixel par pixel. La forme est une carte de
 * hauteur (bord arrondi, quatre rainures, bouton du milieu, creux sous le doigt) ; sa pente donne l'éclairage. Les
 * lumières sont sous la matière : un point net et un halo diffus qui teinte le caoutchouc.
 */
private const val RUBBER_SHADER = """
uniform float2 iResolution;
uniform float3 iPress;      // x, y (-1..1), enfoncement (0 = repos, négatif = rebond)
uniform float4 iVocals;     // couleur, volume de chaque piste
uniform float4 iDrums;
uniform float4 iBass;
uniform float4 iOther;
uniform float4 iSound;      // niveau entendu de chaque piste

float capsule(float2 p) {
    // Une seule branche : le disque est symétrique.
    float2 a = abs(p);
    float2 q = a.x > a.y ? a : a.yx;
    q.x -= clamp(q.x, 0.34, 0.74);
    return length(q);
}

float height(float2 p) {
    float r = length(p);
    float e = clamp((r - 0.74) / 0.26, 0.0, 1.0);
    float h = 0.20 * sqrt(max(1.0 - e * e, 0.0)) - 0.035 * r * r;
    h -= 0.030 * (1.0 - smoothstep(0.035, 0.095, capsule(p)));
    h -= 0.026 * (1.0 - smoothstep(0.0, 0.030, abs(r - 0.225)));
    h += 0.022 * (1.0 - smoothstep(0.10, 0.225, r));
    // Le caoutchouc s'enfonce sous le doigt et gonfle un peu autour.
    float d = length(p - iPress.xy) / 0.21;
    h -= iPress.z * 0.105 * (exp(-d * d) - 0.22 * exp(-(d - 1.75) * (d - 1.75) * 2.2));
    return h;
}

float grain(float2 p) { return fract(sin(dot(floor(p), float2(12.9898, 78.233))) * 43758.5453); }

// Les cinq lumières d'une branche : seule la plus proche du pixel est calculée.
float3 lights(float3 col, float2 q, float2 dir, float4 led, float sound, float diffuse) {
    float along = (dot(q, dir) - 0.34) / 0.10;
    float i = clamp(floor(along + 0.5), 0.0, 4.0);
    float dist = length(q - dir * (0.34 + 0.10 * i));
    float lit = clamp(led.a * 5.0 - i, 0.0, 1.0);
    float spot = 1.0 - smoothstep(0.022, 0.034, dist);
    col *= 1.0 - 0.16 * spot * (1.0 - lit);
    float tube = length(q - dir * (0.34 + 0.10 * clamp(along, 0.0, 4.0)));
    float litHere = clamp(led.a * 5.0 - clamp(along, 0.0, 4.0), 0.0, 1.0);
    float halo = exp(-tube * tube / (0.0030 + 0.0045 * sound)) * litHere * (0.30 + 0.60 * sound);
    col = mix(col, led.rgb * (0.75 + 0.45 * diffuse), min(halo, 0.85));
    float3 core = mix(led.rgb, float3(1.0), 0.25 + 0.45 * sound);
    return mix(col, core, spot * lit * (0.65 + 0.35 * sound));
}

half4 main(float2 fragCoord) {
    float2 p = fragCoord / iResolution * 2.0 - 1.0;
    float r = length(p);
    float px = 2.0 / iResolution.x;
    float alpha = clamp((1.0 - r) / px, 0.0, 1.0);
    if (alpha <= 0.0) return half4(0.0);

    float k = 0.006;
    float h = height(p);
    float hx1 = height(p + float2(k, 0.0)); float hx0 = height(p - float2(k, 0.0));
    float hy1 = height(p + float2(0.0, k)); float hy0 = height(p - float2(0.0, k));
    float3 n = normalize(float3((hx0 - hx1) / (2.0 * k), (hy0 - hy1) / (2.0 * k), 1.0));

    // Matière mate : lumière large venant d'en haut à gauche, aucun reflet net.
    float3 l = normalize(float3(-0.50, -0.72, 0.80));
    float diffuse = max((dot(n, l) + 0.25) / 1.25, 0.0);
    float sky = 0.5 - 0.5 * n.y;
    float sheen = pow(max(dot(n, normalize(l + float3(0.0, 0.0, 1.0))), 0.0), 9.0);
    float3 base = float3(0.74, 0.625, 0.51);
    float3 col = base * (0.34 + 0.58 * diffuse + 0.16 * sky) + float3(0.055, 0.05, 0.045) * sheen;
    // Creux plus sombres.
    float d = length(p - iPress.xy) / 0.21;
    col *= 1.0 - 0.13 * (1.0 - smoothstep(0.02, 0.10, capsule(p)));
    col *= 1.0 - 0.24 * max(iPress.z, 0.0) * exp(-d * d);
    col *= 1.0 + 0.028 * (grain(fragCoord) - 0.5);

    // La surface s'étire vers le doigt et entraîne les lumières.
    float2 q = p + (p - iPress.xy) * iPress.z * 0.16 * exp(-d * d);
    col = lights(col, q, float2(0.0, -1.0), iVocals, iSound.x, diffuse);
    col = lights(col, q, float2(-1.0, 0.0), iDrums, iSound.y, diffuse);
    col = lights(col, q, float2(1.0, 0.0), iBass, iSound.z, diffuse);
    col = lights(col, q, float2(0.0, 1.0), iOther, iSound.w, diffuse);
    return half4(half3(clamp(col, 0.0, 1.0)) * alpha, alpha);
}
"""

/** Couleur du texte gravé sur le caoutchouc, clair comme sombre. */
internal val RubberInk = Color(0xFF3A2C20)
internal val RubberLight = Color(0xFFCDB095)
internal val RubberShade = Color(0xFF8F7760)

@RequiresApi(33)
internal class RubberDisc {
    private val shader = RuntimeShader(RUBBER_SHADER)
    private val brush = ShaderBrush(shader)

    /** [finger] : -1..1 depuis le centre ; [press] : enfoncement ; [gains] et [sound] dans l'ordre des pistes. */
    fun DrawScope.draw(finger: Offset, press: Float, colors: List<Color>, gains: (Int) -> Float, sound: FloatArray) {
        colors.forEachIndexed { i, c -> shader.setFloatUniform(LEDS[i], c.red, c.green, c.blue, gains(i)) }
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iPress", finger.x, finger.y, press)
        shader.setFloatUniform("iSound", sound)
        drawRect(brush)
    }

    private companion object { val LEDS = listOf("iVocals", "iDrums", "iBass", "iOther") }
}
