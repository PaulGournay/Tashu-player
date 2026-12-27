package com.tashu.player.ui.nowplaying

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.tashu.player.domain.lyrics.LyricLine
import com.tashu.player.domain.lyrics.LyricWord
import com.tashu.player.domain.lyrics.ParsedLyrics
import com.tashu.player.domain.lyrics.estimateWords
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Paroles façon Spicy Lyrics (extension Spicetify) :
 *  - texte gras, aligné à gauche ; lignes passées et à venir à ~50 % d'opacité, ligne chantée à 100 % et 1,05× ;
 *  - mot par mot : chaque mot se remplit de gauche à droite par un dégradé doux pendant qu'il est
 *    chanté, et remonte légèrement ; un mot tenu longtemps grossit un peu ;
 *  - LRC par ligne : l'heure des mots est estimée ; de haut en bas si le texte ne se découpe pas en mots ;
 *  - chœurs / ad-libs entre parenthèses : sous la ligne, plus petits et plus pâles ;
 *  - interludes (intro, pont instrumental, ligne vide) : trois points qui se remplissent l'un après l'autre et respirent.
 */

/** Élément affiché : une ligne de paroles, ou un interlude (points) entre deux lignes. */
internal sealed interface LyricItem {
    val start: Long
    val end: Long
    data class Line(val index: Int, val line: LyricLine, override val start: Long, override val end: Long) : LyricItem
    data class Gap(val afterIndex: Int, override val start: Long, override val end: Long) : LyricItem
}

/** Silence minimal entre deux lignes pour afficher un interlude. */
private const val MIN_GAP_MS = 4_000L

/**
 * Lignes + interludes. La fin d'une ligne n'est pas dans le LRC : on l'estime (dernier mot + un peu, ou longueur du
 * texte), bornée par le début de la ligne suivante. Un trou d'au moins [MIN_GAP_MS] devient un interlude.
 */
internal fun buildLyricItems(lyrics: ParsedLyrics, durationMs: Long): List<LyricItem> {
    val lines = lyrics.lines
    val out = ArrayList<LyricItem>()
    val firstStart = lines.firstOrNull()?.timeMs
    if (firstStart != null && firstStart >= MIN_GAP_MS) out += LyricItem.Gap(-1, 0L, firstStart)
    lines.forEachIndexed { i, l ->
        val start = l.timeMs ?: return@forEachIndexed
        // Prochaine ligne horodatée (les lignes sans temps sont ignorées), sinon la fin du morceau.
        val nextTimed = (i + 1 until lines.size).firstNotNullOfOrNull { lines[it].timeMs }
        val next = (nextTimed ?: if (durationMs > start) durationMs else start + 8_000).coerceAtLeast(start + 1)
        if (l.text.isBlank()) {
            // Ligne vide du LRC = passage instrumental.
            if (next - start >= 1_500) out += LyricItem.Gap(i, start, next)
            return@forEachIndexed
        }
        val estimate = if (l.endMs != null && l.endMs > start) {
            l.endMs - start
        } else if (l.words.isNotEmpty()) {
            val lastWord = l.words.last().startMs
            val avg = if (l.words.size > 1) (lastWord - l.words.first().startMs) / (l.words.size - 1) else 400L
            lastWord - start + max(500L, min(avg * 2, 1_500L))
        } else {
            (l.text.length * 75L + 1_500L).coerceIn(2_500L, 7_000L)
        }
        val end = min(next, start + estimate)
        out += LyricItem.Line(i, if (l.words.isEmpty()) l.copy(words = estimateWords(l.text, start, end)) else l, start, end)
        if (next - end >= MIN_GAP_MS && nextTimed != null) out += LyricItem.Gap(i, end, next)
    }
    return out
}

/** Élément en cours à [positionMs] : l'interlude s'il y en a un, sinon la dernière ligne commencée. */
internal fun focusedItem(items: List<LyricItem>, positionMs: Long): Int {
    var focus = -1
    for (k in items.indices) {
        val it = items[k]
        if (it.start <= positionMs + 5) {
            if (it is LyricItem.Gap && positionMs >= it.end) continue
            focus = k
        } else break
    }
    return focus
}

private val LineEasing = CubicBezierEasing(0.61f, 1f, 0.88f, 1f)
internal val lyricTween = tween<Float>(220, easing = LineEasing)

/** Opacité d'une ligne non chantée, comme Spicy (0,51 à venir, 0,5 déjà chantée). */
internal const val INACTIVE_ALPHA = 0.5f

/** Sépare le texte chanté des chœurs entre parenthèses (« (yeah) », « (skrrt) »). */
private val PARENS = Regex("\\(([^)]*)\\)")
internal fun splitBackground(text: String): Pair<String, String?> {
    val bg = PARENS.findAll(text).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.joinToString(" · ")
    val main = PARENS.replace(text, " ").replace(Regex("\\s{2,}"), " ").trim()
    return if (main.isEmpty()) text.trim() to null else main to bg.ifEmpty { null }
}

/**
 * Une ligne. [active] : ligne en cours (remplissage animé). Le remplissage lit [position] pendant le dessin
 * seulement : aucune recomposition à chaque image.
 */
@Composable
internal fun SpicyLine(
    item: LyricItem.Line,
    active: Boolean,
    position: State<Long>,
    fontSize: TextUnit,
    color: Color,
    align: TextAlign,
    modifier: Modifier = Modifier,
) {
    val line = item.line
    val style = TextStyle(
        fontSize = fontSize, lineHeight = 1.18.em, fontWeight = FontWeight.Bold, color = color, textAlign = align,
        letterSpacing = (-0.01).em,
        shadow = if (active) Shadow(color.copy(alpha = 0.22f), Offset.Zero, 14f) else null,
    )
    val bgStyle = style.copy(fontSize = fontSize * 0.75f, fontWeight = FontWeight.SemiBold, shadow = null)
    Column(modifier) {
        if (active && line.words.isNotEmpty()) {
            // Mot par mot : mots principaux, puis les mots entre parenthèses en dessous.
            val main = ArrayList<Pair<LyricWord, Long>>()
            val bg = ArrayList<Pair<LyricWord, Long>>()
            var depth = 0
            line.words.forEachIndexed { k, w ->
                val end = line.words.getOrNull(k + 1)?.startMs ?: item.end
                val opens = w.text.count { it == '(' }
                val closes = w.text.count { it == ')' }
                val inBg = depth > 0 || opens > 0
                depth = max(0, depth + opens - closes)
                val clean = w.copy(text = w.text.replace("(", "").replace(")", ""))
                if (clean.text.isNotBlank()) (if (inBg) bg else main) += clean to end
            }
            // Ligne entièrement entre parenthèses : c'est la ligne elle-même, pas un chœur.
            if (main.isEmpty()) { main += bg; bg.clear() }
            SungText(main, position, style)
            if (bg.isNotEmpty()) {
                SungText(bg, position, bgStyle, Modifier.padding(top = 2.dp), dim = 0.7f)
            }
        } else {
            val (main, bg) = splitBackground(line.text)
            Text(
                main, style = style, modifier = Modifier.fillMaxWidth()
                    .then(if (active) Modifier.verticalFill(item.start, item.end, position) else Modifier),
            )
            if (bg != null) {
                Text(
                    bg, style = bgStyle.copy(color = color.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                        .then(if (active) Modifier.verticalFill(item.start, item.end, position) else Modifier),
                )
            }
        }
    }
}

/**
 * Mots chantés, chacun à la place exacte qu'il a dans la ligne écrite d'un bloc : la ligne ne change ni de coupures ni
 * de hauteur quand elle devient active.
 */
@Composable
private fun SungText(words: List<Pair<LyricWord, Long>>, position: State<Long>, style: TextStyle, modifier: Modifier = Modifier, dim: Float = 1f) {
    val measurer = rememberTextMeasurer()
    val texts = words.map { it.first.text }
    val (full, offsets) = remember(texts) {
        val sb = StringBuilder()
        val at = texts.map { t ->
            // Espaces en double (chœur retiré du milieu) ou en tête : absents du texte d'un bloc.
            val clean = if (sb.isEmpty() || sb.last().isWhitespace()) t.trimStart() else t
            sb.length.also { sb.append(clean) } + (clean.length - clean.trimStart().length)
        }
        AnnotatedString(sb.toString().trimEnd()) to at
    }
    Layout(
        content = { words.forEach { (w, end) -> SungWord(w.copy(text = w.text.trim()), end, position, style, dim) } },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val whole = measurer.measure(full, style, constraints = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth))
        val placeables = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        layout(constraints.maxWidth, whole.size.height) {
            placeables.forEachIndexed { k, p ->
                val at = offsets[k].coerceIn(0, full.length)
                val x = whole.getHorizontalPosition(at, usePrimaryDirection = true)
                val rtl = at < full.length && whole.getBidiRunDirection(at) == ResolvedTextDirection.Rtl
                val y = whole.getLineBaseline(whole.getLineForOffset(at)) - p[FirstBaseline]
                p.place((if (rtl) x - p.width else x).roundToInt(), y.roundToInt())
            }
        }
    }
}

/** Un mot chanté : dégradé gauche → droite, petite montée, léger grossissement s'il est tenu longtemps. */
@Composable
private fun SungWord(word: LyricWord, end: Long, position: State<Long>, style: TextStyle, dim: Float = 1f) {
    val duration = max(1L, end - word.startMs)
    val held = duration > 1_000
    Text(
        word.text,
        style = style.copy(color = style.color.copy(alpha = style.color.alpha * dim)),
        modifier = Modifier
            .graphicsLayer {
                val p = ((position.value - word.startMs).toFloat() / duration).coerceIn(0f, 1f)
                // Le mot à venir est un peu plus bas ; il remonte pendant qu'on le chante.
                translationY = (1f - easeOut(min(1f, p * 1.6f))) * 0.035f * size.height
                if (held) {
                    val s = 1f + 0.05f * sin(PI.toFloat() * p)
                    scaleX = s; scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 0.8f)
                }
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val p = ((position.value - word.startMs).toFloat() / duration).coerceIn(0f, 1f)
                fillMask(p, horizontal = true)
            },
    )
}

/** Remplissage de haut en bas sur la durée de la ligne (LRC sans minutage des mots). */
private fun Modifier.verticalFill(start: Long, end: Long, position: State<Long>): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val p = ((position.value - start).toFloat() / max(1L, end - start)).coerceIn(0f, 1f)
        fillMask(p, horizontal = false)
    }

/**
 * Masque du remplissage : partie chantée à pleine opacité, partie à venir à [INACTIVE_ALPHA] - 0,15, raccordées par
 * un fondu (≈ 0,9 em chez Spicy). [p] = avancement 0..1. Le fondu démarre hors du texte pour que 0 = rien de rempli.
 */
private fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.fillMask(p: Float, horizontal: Boolean) {
    val length = if (horizontal) size.width else size.height
    if (length <= 0f) return
    val fade = (if (horizontal) size.height * 0.9f else size.height * 0.35f).coerceAtMost(length)
    val center = -fade / 2f + p * (length + fade)
    val dimAlpha = 0.35f
    val brush = if (horizontal) {
        Brush.horizontalGradient(
            0f to Color.Black, 1f to Color.Black.copy(alpha = dimAlpha),
            startX = center - fade / 2f, endX = center + fade / 2f,
        )
    } else {
        Brush.verticalGradient(
            0f to Color.Black, 1f to Color.Black.copy(alpha = dimAlpha),
            startY = center - fade / 2f, endY = center + fade / 2f,
        )
    }
    drawRect(brush, blendMode = BlendMode.DstIn)
}

private fun easeOut(x: Float) = 1f - (1f - x).pow(3)

/**
 * Interlude : trois points qui se remplissent l'un après l'autre sur la durée du silence et respirent ;
 * replié (hauteur 0) quand il n'est pas en cours, comme chez Spicy.
 */
@Composable
internal fun InterludeDots(gap: LyricItem.Gap, active: Boolean, position: State<Long>, color: Color, dotSize: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = active,
        enter = expandVertically(tween(300)) + fadeIn(tween(300)),
        exit = shrinkVertically(tween(260)) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(dotSize * 0.55f), modifier = Modifier.padding(vertical = 10.dp)) {
            repeat(3) { i ->
                Canvas(
                    Modifier.size(dotSize).graphicsLayer {
                        val t = position.value
                        val p = ((t - gap.start).toFloat() / max(1L, gap.end - gap.start)).coerceIn(0f, 1f)
                        // Respiration (cycle de 2 s), puis rétrécissement dans les 400 dernières ms.
                        val breathe = 1f + 0.08f * sin((t % 2_000L) / 2_000f * 2f * PI.toFloat())
                        val outro = ((gap.end - t) / 400f).coerceIn(0f, 1f)
                        val s = breathe * (0.75f + 0.25f * outro) * outro.coerceAtLeast(0.001f)
                        scaleX = s; scaleY = s
                    },
                ) {
                    val p = ((position.value - gap.start).toFloat() / max(1L, gap.end - gap.start)).coerceIn(0f, 1f)
                    val fill = (p * 3f - i).coerceIn(0f, 1f)
                    drawCircle(color.copy(alpha = 0.35f + 0.65f * fill))
                }
            }
        }
    }
}
