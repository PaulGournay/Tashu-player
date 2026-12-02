package com.tashu.player.ui.nowplaying

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tashu.player.ui.theme.glassColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val MINI_PLAYER_CORNER = 20.dp
internal val MINI_ART_INSET = 8.dp
internal val MINI_ART_SIZE = 44.dp
internal val MINI_ART_CORNER = 10.dp
private val ART_CORNER = 20.dp
private val ART_SHADOW = 28.dp
private const val COLLAPSE_DISTANCE_FRACTION = 0.2f
private const val SCRIM_ALPHA = 0.45f

/** Clé de cache de la pochette du mini-lecteur : la pochette qui grandit l'affiche en attendant la sienne. */
internal fun miniArtKey(path: String?) = "mini:$path"

val LocalPlayerSheet = staticCompositionLocalOf<PlayerSheetState> { error("PlayerSheetState non fourni") }

/**
 * Lecteur en calque au-dessus de la navigation : [progress] va de 0 (mini-lecteur) à 1 (plein écran),
 * suit le doigt dans les deux sens, puis rejoint 0 ou 1 avec un ressort.
 */
@Stable
class PlayerSheetState internal constructor(private val scope: CoroutineScope, open: Boolean) {
    var progress by mutableFloatStateOf(if (open) 1f else 0f)
        private set
    internal var active by mutableStateOf(false)
        private set
    internal var warm by mutableStateOf(false)
    internal var miniBounds by mutableStateOf(Rect.Zero)
    internal var miniCoords: LayoutCoordinates? = null
    internal var fallbackMini by mutableStateOf(Rect.Zero)
    internal var bigArtBounds by mutableStateOf(Rect.Zero)
    internal var artShown by mutableStateOf(true)
    internal var onCollapsed: () -> Unit = {}
    private var job: Job? = null
    private var dragStart = 0f

    private val shownState = derivedStateOf { progress > 0f || active || warm }
    private val openState = derivedStateOf { progress > 0f }

    /** Le calque est composé (ouvert, en mouvement, ou doigt posé sur le mini-lecteur). */
    val isShown: Boolean get() = shownState.value
    val isOpen: Boolean get() = openState.value
    internal val fraction: Float get() = progress.coerceIn(0f, 1f)
    internal val morphing: Boolean get() = active || (progress > 0f && progress < 1f)
    internal val covered: Boolean get() = progress >= 1f && !active
    internal val mini: Rect get() = if (miniBounds.isEmpty) fallbackMini else miniBounds
    private val travel: Float get() = mini.top.coerceAtLeast(1f)
    internal val sheetTop: Float get() = mini.top * (1f - fraction)

    fun open() = animateTo(1f)
    fun close() = animateTo(0f)

    fun snapClosed() {
        job?.cancel()
        active = false
        progress = 0f
    }

    /** Relu au début de chaque geste : le rappel de positionnement ne suit pas les animations de couche (entrée d'écran). */
    private fun refreshMini() {
        miniCoords?.takeIf { it.isAttached }?.let { miniBounds = Rect(it.positionInRoot(), it.size.toSize()) }
    }

    internal fun startDrag() {
        job?.cancel()
        refreshMini()
        active = true
        dragStart = progress
    }

    internal fun dragBy(dy: Float) {
        progress = (progress - dy / travel).coerceIn(0f, 1f)
    }

    internal fun settle(velocity: Float, flingPx: Float, minPx: Float) {
        val moved = (progress - dragStart) * travel
        val target = when {
            velocity < -flingPx && moved > minPx -> 1f
            velocity > flingPx && moved < -minPx -> 0f
            dragStart >= 0.5f -> if (-moved > travel * COLLAPSE_DISTANCE_FRACTION) 0f else 1f
            else -> if (moved > travel * COLLAPSE_DISTANCE_FRACTION) 1f else 0f
        }
        animateTo(target, -velocity / travel)
    }

    internal fun followBack(backProgress: Float) {
        job?.cancel()
        active = true
        progress = 1f - backProgress * 0.15f
    }

    private fun animateTo(target: Float, velocity: Float = 0f) {
        job?.cancel()
        refreshMini()
        active = true
        job = scope.launch {
            animate(progress, target, velocity, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)) { v, _ -> progress = v }
            progress = target
            active = false
            if (target == 0f) onCollapsed()
        }
    }
}

@Composable
fun rememberPlayerSheetState(): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return rememberSaveable(saver = Saver<PlayerSheetState, Boolean>(save = { it.progress >= 0.5f }, restore = { PlayerSheetState(scope, it) })) {
        PlayerSheetState(scope, false)
    }
}

/** Le calque : voile sur l'écran du dessous, puis la carte du lecteur qui s'étend depuis le mini-lecteur. */
@Composable
fun PlayerSheet(sheet: PlayerSheetState, onClose: () -> Unit, content: @Composable () -> Unit) {
    if (!sheet.isShown) return
    val density = LocalDensity.current
    val navBottom = WindowInsets.navigationBars.getBottom(density)
    PredictiveBackHandler(enabled = sheet.isOpen) { events ->
        try {
            events.collect { sheet.followBack(it.progress) }
            onClose()
        } catch (e: CancellationException) {
            sheet.open()
            throw e
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = SCRIM_ALPHA * sheet.fraction) }
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } },
    )
    val path = remember { Path() }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged {
                with(density) {
                    val bottom = it.height - navBottom - 10.dp.toPx()
                    sheet.fallbackMini = Rect(12.dp.toPx(), bottom - (MINI_ART_SIZE + MINI_ART_INSET * 2).toPx(), it.width - 12.dp.toPx(), bottom)
                }
            }
            .drawWithContent {
                val p = sheet.fraction
                val m = sheet.mini
                val r = MINI_PLAYER_CORNER.toPx() * (1f - p)
                path.reset()
                path.addRoundRect(
                    RoundRect(lerp(m.left, 0f, p), sheet.sheetTop, lerp(m.right, size.width, p), size.height, CornerRadius(r)),
                )
                clipPath(path) { this@drawWithContent.drawContent() }
            },
    ) { content() }
}

/** Mini-lecteur : glisser vers le haut ouvre le lecteur en suivant le doigt ; il se masque à mesure que la carte monte. */
@Composable
internal fun Modifier.miniPlayerSheet(sheet: PlayerSheetState): Modifier {
    val density = LocalDensity.current
    val flingPx = with(density) { SWIPE_FLING_DP_PER_S.toPx() }
    val minPx = with(density) { SWIPE_MIN_DISTANCE.toPx() }
    return this
        .onGloballyPositioned {
            sheet.miniCoords = it
            sheet.miniBounds = Rect(it.positionInRoot(), it.size.toSize())
        }
        .draggable(
            state = rememberDraggableState { sheet.dragBy(it) },
            orientation = Orientation.Vertical,
            onDragStarted = { sheet.startDrag() },
            onDragStopped = { sheet.settle(it, flingPx, minPx) },
        )
}

/** Doigt posé sur le mini-lecteur : le lecteur se compose déjà, invisible, pour que le glissé démarre sans à-coup. */
internal fun Modifier.miniPlayerWarmUp(sheet: PlayerSheetState): Modifier = pointerInput(sheet) {
    awaitEachGesture {
        awaitFirstDown()
        sheet.warm = true
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
            } while (event.changes.any { it.pressed })
        } finally {
            sheet.warm = false
        }
    }
}

/** Translation et fondu du mini-lecteur, à appliquer dans son graphicsLayer. */
internal fun miniPlayerOffset(sheet: PlayerSheetState): Float = sheet.sheetTop - sheet.mini.top
internal fun miniPlayerAlpha(sheet: PlayerSheetState): Float = 1f - (sheet.fraction / 0.2f).coerceIn(0f, 1f)

/** Pochette du mini-lecteur : cachée pendant la transformation, la pochette du calque prend sa place. */
internal fun Modifier.miniArtwork(sheet: PlayerSheetState): Modifier =
    graphicsLayer { alpha = if (sheet.morphing && !sheet.bigArtBounds.isEmpty) 0f else 1f }

/**
 * Commandes et fond du lecteur : montent avec la carte et apparaissent en fondu. Décalage par placement, pas par couche :
 * le verre ne recalcule ce qu'il montre que sur un repositionnement.
 */
internal fun Modifier.sheetContent(sheet: PlayerSheetState?): Modifier = if (sheet == null) this else this
    .offset { IntOffset(0, sheet.sheetTop.roundToInt()) }
    .graphicsLayer { alpha = ((sheet.fraction - 0.25f) / 0.6f).coerceIn(0f, 1f) }

internal fun Modifier.sheetBackground(sheet: PlayerSheetState?): Modifier = if (sheet == null) this else this
    .offset { IntOffset(0, sheet.sheetTop.roundToInt()) }
    .graphicsLayer { alpha = (sheet.fraction / 0.35f).coerceIn(0f, 1f) }

/** Grande pochette du lecteur : sa place sert de cible, et elle est cachée tant que la pochette du calque la remplace. */
internal fun Modifier.sheetArtworkTarget(sheet: PlayerSheetState?): Modifier = if (sheet == null) this else this
    .onGloballyPositioned { sheet.bigArtBounds = Rect(it.positionInRoot(), it.size.toSize()) }
    .graphicsLayer { alpha = if (sheet.morphing) 0f else 1f }

/**
 * Pochette qui passe de la place du mini-lecteur à celle du lecteur (taille, position, coins, ombre).
 * Mise en page une fois à la taille finale ; chaque image ne change que sa couche.
 */
@Composable
internal fun MorphingArtwork(sheet: PlayerSheetState, path: String?) {
    val g = glassColors()
    val context = LocalContext.current
    val request = remember(path) { ImageRequest.Builder(context).data(path).placeholderMemoryCacheKey(miniArtKey(path)).build() }
    val shape = RoundedCornerShape(ART_CORNER)
    Box(
        Modifier
            .layout { measurable, constraints ->
                val b = sheet.bigArtBounds
                val placeable = measurable.measure(Constraints.fixed(b.width.roundToInt().coerceAtLeast(1), b.height.roundToInt().coerceAtLeast(1)))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.placeWithLayer(b.left.roundToInt(), b.top.roundToInt()) {
                        val p = sheet.fraction
                        val m = sheet.mini
                        val inset = MINI_ART_INSET.toPx()
                        val small = MINI_ART_SIZE.toPx()
                        val s = lerp(small, b.width, p) / b.width.coerceAtLeast(1f)
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = s
                        scaleY = s
                        translationX = lerp(m.left + inset, b.left, p) - b.left
                        translationY = lerp(m.top + inset, b.top, p) - b.top
                        this.shape = RoundedCornerShape(lerp(MINI_ART_CORNER.toPx(), ART_CORNER.toPx(), p) / s.coerceAtLeast(0.01f))
                        clip = true
                        shadowElevation = ART_SHADOW.toPx() * p
                        ambientShadowColor = Color.Black
                        spotShadowColor = Color.Black
                        alpha = when {
                            !sheet.morphing || b.isEmpty -> 0f
                            sheet.artShown -> 1f
                            else -> 1f - p
                        }
                    }
                }
            }
            .background(g.fill(0.06f))
            .border(1.dp, g.line(0.10f), shape),
    ) {
        if (path != null) AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}
