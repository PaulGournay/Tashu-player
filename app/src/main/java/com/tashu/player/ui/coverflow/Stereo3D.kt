package com.tashu.player.ui.coverflow

import android.content.Context
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import io.github.sceneview.node.Node
import io.github.sceneview.gesture.GestureDetector
import io.github.sceneview.collision.Vector3 as CollisionVector
import io.github.sceneview.collision.Box as CollisionBox
import dev.romainguy.kotlin.math.Float2
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.activity.compose.BackHandler
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.media.AudioManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.android.TextureHelper
import io.github.sceneview.Scene
import kotlin.math.sin
import io.github.sceneview.rememberView
import io.github.sceneview.SceneView
import com.google.android.filament.View
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Chemin du modèle dans `assets/` (gardé hors du dépôt public : voir .gitignore). */
internal const val STEREO_MODEL = "models/pm02.glb"

internal fun stereoModelAvailable(context: Context): Boolean =
    runCatching { context.assets.list("models")?.contains("pm02.glb") == true }.getOrDefault(false)

/** Ce qu'affiche l'écran de la chaîne. */
internal data class LcdInfo(val track: Int?, val trackCount: Int, val seconds: Long, val status: String)

/** Course du tiroir quand il est complètement sorti (mètres, vers l'avant). */
private const val TRAY_TRAVEL = 0.09f
/**
 * Fermé, le tiroir revient exactement à sa place d'origine : le boîtier est opaque (pas de problème de tri),
 * et tout décalage ouvrirait une fente visible entre la façade et le haut du tiroir.
 */
private const val TRAY_CLOSED_OFFSET = 0f
/** Avance du disque sur la façade pendant sa descente (mètres). */
private const val DISC_FRONT = 0.075f
/** Rayon du disque du modèle (mètres). */
internal const val DISC_RADIUS = 0.06f
/** Hauteur dont monte la caméra pour suivre le CD : la chaîne sort alors entièrement du champ (mètres). */
internal const val CAMERA_LIFT = 0.45f
/** Distance caméra → disque 3D quand il prend le relais du CD 2D, dans l'axe de la caméra (mètres). */
internal const val DISC_SWAP_DISTANCE = 0.28f
/** Hauteur de l'axe de la caméra dans la vue (fraction) : laisse la place des titres sous la chaîne. */
internal const val STAGE_CENTER = 0.40f
/** Focale (mm, capteur de 24 mm de haut) de la caméra. */
private const val FOCAL = 22.4f

/** Taille à l'écran (px) d'un mètre placé à [distance] de la caméra, pour une vue de hauteur [viewH]. */
internal fun stagePxPerMeter(viewH: Float, distance: Float) = viewH / 2f * (2f * FOCAL / 24f) / distance
/** Hauteur à laquelle le disque recule au-dessus du plateau avant de s'y poser. */
private const val DISC_HOVER = 0.012f
/** Images rendues avant d'annoncer la scène prête. */
private const val WARM_UP_FRAMES = 4

/**
 * Chaîne hi-fi 3D (Panasonic SA-PM02) rendue par Filament via SceneView, fond transparent.
 * Le modèle a été préparé dans Blender : objets séparés « Tray » (façade du tiroir, plateau et « Disc »)
 * et « Lcd » (vitre de l'afficheur, UV plein cadre).
 *
 * @param appear 0..1 : entrée de la chaîne par la droite.
 * @param trayOpen 0..1 : sortie du tiroir.
 * @param discDrop < 0 : disque caché ; 0..1 : il descend sur le plateau ; 1 : posé.
 * @param lift 0..1 : montée de la caméra qui suit le CD.
 * @param spinning le disque tourne (lecture en cours), visible à travers le capot vitré.
 */
/** Commandes de façade du modèle (noms des objets séparés dans Blender). */
internal enum class DeckControl(val nodeName: String) {
    POWER("BtnRectL"), BLANK("BtnRectR"),
    PLAY_PAUSE("BtnRound1"), SHUFFLE("BtnRound2"), REPEAT("BtnRound3"), CD_PLAY_PAUSE("BtnRound4"),
    BASS_TREBLE("BtnBottom1"), PREVIOUS("BtnBottom2"), NEXT("BtnBottom3"),
    EJECT("BtnEject"),
}

private const val PLAYER_BODY = "panasonic_sa-pm02_player_panasonic_sa-pm02-player_0"
private const val KNOB = "Knob"
/** Course des boutons enfoncés (mètres) et durée de l'appui. */
private const val PRESS_DEPTH = 0.0016f
private const val PRESS_MS = 220L
/** Débattement du bouton de volume. */
private const val KNOB_MIN = -135f
private const val KNOB_MAX = 135f

/**
 * Chaîne hi-fi 3D interactive. Toucher le lecteur : gros plan sur la façade. En gros plan, les boutons
 * s'enfoncent et commandent la lecture ; le bouton de volume se tourne en glissant le doigt dessus
 * (volume média du téléphone, « VOL nn » sur l'afficheur). Retour ou toucher hors du lecteur : vue d'ensemble.
 */
@Composable
internal fun Stereo3D(
    appear: Float,
    trayOpen: Float,
    discDrop: Float,
    lift: Float,
    spinning: Boolean,
    artworkPath: String?,
    lcd: LcdInfo,
    controlsEnabled: Boolean,
    onControl: (DeckControl) -> Unit,
    modifier: Modifier = Modifier,
    /** Autorise la fin du préchauffage (qui fige l'image) : à n'activer que quand rien ne bouge à l'écran. */
    finishWarmUp: Boolean = true,
    onReady: () -> Unit = {},
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    // Qualité de rendu : MSAA ×4 + FXAA, occlusion ambiante (creux, jointures), léger bloom (écran rétroéclairé).
    val view = rememberView(engine) {
        SceneView.createView(engine).apply {
            antiAliasing = View.AntiAliasing.FXAA
            multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply { enabled = true; sampleCount = 4 }
            ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                enabled = true
                radius = 0.02f
                intensity = 1.2f
                quality = View.QualityLevel.HIGH
            }
            bloomOptions = View.BloomOptions().apply { enabled = true; strength = 0.06f; threshold = true }
            dithering = View.Dithering.TEMPORAL
        }
    }
    val cameraNode = rememberCameraNode(engine) {
        position = Position(0f, 0.12f, 0.46f)
        lookAt(Position(0f, 0.075f, 0f))
        focalLength = FOCAL.toDouble()
        // La vue occupe toute la hauteur, mais l'axe de la caméra reste à STAGE_CENTER.
        setShift(0.0, 0.5 - STAGE_CENTER)
    }
    val model = remember(modelLoader) {
        ModelNode(modelInstance = modelLoader.createModelInstance(STEREO_MODEL), autoAnimate = false).apply {
            // Seuls le corps du lecteur et ses commandes reçoivent les touchers (zones = boîtes englobantes).
            isTouchable = false
            collisionShape = null
            val touchable = DeckControl.entries.map { it.nodeName }.toSet() + KNOB + PLAYER_BODY
            renderableNodes.filter { it.name in touchable }.forEach { node ->
                val box = node.axisAlignedBoundingBox
                node.collisionShape = CollisionBox(
                    CollisionVector(box.halfExtent[0] * 2f, box.halfExtent[1] * 2f, box.halfExtent[2] * 2f),
                    CollisionVector(box.center[0], box.center[1], box.center[2]),
                )
                node.isTouchable = true
            }
        }
    }
    val tray = remember(model) { model.nodes.firstOrNull { it.name == "Tray" } }
    val disc = remember(model) { model.renderableNodes.firstOrNull { it.name == "Disc" } }
    val screen = remember(model) { model.renderableNodes.firstOrNull { it.name == "Lcd" } }
    val knob = remember(model) { model.renderableNodes.firstOrNull { it.name == KNOB } }
    val buttons = remember(model) {
        DeckControl.entries.mapNotNull { c -> model.renderableNodes.firstOrNull { it.name == c.nodeName }?.let { c to it } }.toMap()
    }
    val buttonBase = remember(buttons) { buttons.mapValues { it.value.position } }
    val trayBase = remember(tray) { tray?.position }
    val discBase = remember(disc) { disc?.position }

    // ---- Interaction ----
    var focused by remember { mutableStateOf(false) }
    val focus = remember { Animatable(0f) }
    // En gros plan, la boîte du boîtier passerait devant les boutons : seules les commandes restent touchables.
    val body = remember(model) { model.renderableNodes.firstOrNull { it.name == PLAYER_BODY } }
    LaunchedEffect(focused) {
        body?.isTouchable = !focused
        focus.animateTo(if (focused) 1f else 0f, tween(650, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(controlsEnabled) { if (!controlsEnabled) focused = false } // éjection : retour à la vue d'ensemble
    BackHandler(enabled = focused) { focused = false }
    val pressedAt = remember { mutableMapOf<DeckControl, Long>() }
    var knobAngle by remember {
        mutableStateOf(KNOB_MIN + (KNOB_MAX - KNOB_MIN) * audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume)
    }
    var draggingKnob by remember { mutableStateOf(false) }
    var volumeShownUntil by remember { mutableStateOf(0L) }
    var volumeLevel by remember { mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val enabled by rememberUpdatedState(controlsEnabled)
    val control by rememberUpdatedState(onControl)
    val pacer = remember { ScenePacer() }

    fun press(c: DeckControl) {
        pressedAt[c] = SystemClock.uptimeMillis()
        pacer.wake()
        hostView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        control(c)
    }

    fun turnKnob(deltaDegrees: Float) {
        knobAngle = (knobAngle + deltaDegrees).coerceIn(KNOB_MIN, KNOB_MAX)
        val level = ((knobAngle - KNOB_MIN) / (KNOB_MAX - KNOB_MIN) * maxVolume).roundToInt()
        if (level != volumeLevel) {
            volumeLevel = level
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
            hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        volumeShownUntil = SystemClock.uptimeMillis() + 1500
    }

    val gestures = remember {
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent, node: Node?) {
                draggingKnob = focused && node?.name == KNOB
            }

            override fun onSingleTapConfirmed(e: MotionEvent, node: Node?) {
                val name = node?.name
                when {
                    name == null -> focused = false // toucher hors du lecteur : vue d'ensemble
                    !enabled -> Unit // CD en vol : la caméra le suit, pas de gros plan
                    !focused -> focused = true // premier toucher : gros plan sur la façade
                    else -> DeckControl.entries.firstOrNull { it.nodeName == name }?.let(::press)
                }
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, node: Node?, distance: Float2) {
                // Glisser vers le haut ou la droite = monter le volume.
                if (draggingKnob) turnKnob((distance.y - distance.x) * 0.6f)
            }
        }
    }

    // Étiquette du disque = pochette de l'album.
    val discTexture = remember { TextureSlot(engine) }
    LaunchedEffect(artworkPath, disc) {
        val label = withContext(Dispatchers.Default) { discLabel(artworkPath) }
        disc?.materialInstance?.let { discTexture.set(it, label, "baseColorMap") }
        pacer.wake()
    }
    // Afficheur : redessiné quand son contenu change ; « VOL nn » pendant qu'on tourne le bouton.
    val lcdTexture = remember { TextureSlot(engine) }
    val showVolume = volumeShownUntil != 0L
    val shown = if (showVolume) lcd.copy(status = "VOL %02d".format(volumeLevel)) else lcd
    LaunchedEffect(shown, screen) {
        val bmp = withContext(Dispatchers.Default) { lcdBitmap(shown) }
        screen?.materialInstance?.let { lcdTexture.set(it, bmp, "baseColorMap", "emissiveMap") }
        pacer.wake()
    }
    LaunchedEffect(volumeShownUntil) {
        val wait = volumeShownUntil - SystemClock.uptimeMillis()
        if (volumeShownUntil != 0L) { delay(wait.coerceAtLeast(0L) + 50); volumeShownUntil = 0L }
    }
    DisposableEffect(engine) { onDispose { discTexture.release(); lcdTexture.release() } }

    val a by rememberUpdatedState(appear)
    val open by rememberUpdatedState(trayOpen)
    val drop by rememberUpdatedState(discDrop)
    val spin by rememberUpdatedState(spinning)
    val up by rememberUpdatedState(lift)
    // Position du disque posé, tiroir fermé, dans la scène ; et balancement de la caméra, réservé à la chaîne chargée.
    val discWorld = remember(model) { disc?.worldPosition }
    val swayGain = remember { floatArrayOf(0f) }
    val rotor = remember { Rotor() }
    var sceneView by remember { mutableStateOf<SceneView?>(null) }

    val ready by rememberUpdatedState(onReady)
    val modelScale = remember(model) { model.scale }
    val mayFinishWarmUp by rememberUpdatedState(finishWarmUp)
    val warmFrames = remember(model) { intArrayOf(0) }
    val disposed = remember { booleanArrayOf(false) }

    Scene(
        onViewCreated = { sceneView = this; pacer.attach(this) },
        modifier = modifier,
        engine = engine,
        modelLoader = modelLoader,
        view = view,
        cameraNode = cameraNode,
        childNodes = listOf(model),
        isOpaque = false,
        cameraManipulator = null,
        onGestureListener = gestures,
        onFrame = { frameTimeNanos -> if (!disposed[0]) pacer.frame(frameTimeNanos) prepare@{
            // Pendant l'animation, on attend l'image 3D précédente : sinon Filament prend plusieurs images de retard sur
            // Compose, et le CD 2D et le disque 3D se verraient en double ou pas du tout au moment du relais.
            if (a > 0f && !enabled) engine.flushAndWait()
            // Caméra : vue d'ensemble qui se balance doucement, ou gros plan sur la façade.
            val t = frameTimeNanos / 1_000_000_000.0
            val f = focus.value
            swayGain[0] = if (drop < 1f) 0f else swayGain[0] + (1f - swayGain[0]) * pacer.ease(0.02f)
            val sway = (1f - f * 0.85f) * swayGain[0]
            val rise = CAMERA_LIFT * up
            val far = Position((sin(t * 0.23) * 0.018 * sway).toFloat(), (0.12 + sin(t * 0.17) * 0.004 * sway).toFloat(), 0.46f)
            val near = Position(0.012f, 0.088f, 0.235f)
            cameraNode.position = Position(lerp(far.x, near.x, f), lerp(far.y, near.y, f) + rise, lerp(far.z, near.z, f))
            cameraNode.lookAt(Position(lerp(0f, 0.008f, f), lerp(0.075f, 0.078f, f) + rise, lerp(0f, 0.09f, f)))

            // Préchauffage : quelques images avec le modèle minuscule mais dans le champ, disque compris, pour que ses
            // shaders soient compilés avant l'animation ; flushAndWait() attend la fin de ce travail.
            // La chaîne entre déjà (attente dépassée) : trop tard pour préchauffer.
            if (a > 0f && warmFrames[0] <= WARM_UP_FRAMES) {
                warmFrames[0] = WARM_UP_FRAMES + 1
                model.scale = modelScale
            }
            if (warmFrames[0] <= WARM_UP_FRAMES) {
                // La compilation se fait sur le thread de Filament ; seule l'attente finale bloque l'interface.
                if (warmFrames[0] < WARM_UP_FRAMES || !mayFinishWarmUp) {
                    val compiling = warmFrames[0] < WARM_UP_FRAMES
                    if (compiling) warmFrames[0]++
                    model.scale = modelScale * 0.002f
                    model.position = Position(y = 0.075f)
                    disc?.isVisible = true
                    return@prepare if (compiling) Pace.FULL else Pace.REST
                }
                warmFrames[0]++
                engine.flushAndWait()
                model.scale = modelScale
                ready()
            }

            val hidden = 1f - a
            model.isVisible = a > 0f
            model.position = Position(x = hidden * 0.72f)
            model.rotation = Rotation(y = hidden * -40f)
            if (tray != null && trayBase != null) {
                tray.position = Position(trayBase.x, trayBase.y, trayBase.z + TRAY_CLOSED_OFFSET + TRAY_TRAVEL * open)
            }
            if (disc != null && discBase != null) {
                disc.isVisible = drop >= 0f
                val dt = drop.coerceIn(0f, 1f)
                if (dt < 1f && discWorld != null) {
                    // Départ dans l'axe de la caméra levée (là où était le CD 2D), puis descente avec elle : devant la
                    // façade tant que le disque est haut, il se couche, recule au-dessus du plateau et s'y pose.
                    val down = FastOutSlowInEasing.transform(((dt - 0.05f) / 0.62f).coerceIn(0f, 1f))
                    val back = FastOutSlowInEasing.transform(((dt - 0.62f) / 0.28f).coerceIn(0f, 1f))
                    val land = FastOutSlowInEasing.transform(((dt - 0.86f) / 0.14f).coerceIn(0f, 1f))
                    val restZ = discWorld.z + TRAY_TRAVEL * open
                    disc.worldPosition = Position(
                        lerp(0f, discWorld.x, down),
                        rise + lerp(0.12f - 0.0974f * DISC_SWAP_DISTANCE, discWorld.y + DISC_HOVER, down) - DISC_HOVER * land,
                        lerp(0.46f - 0.9952f * DISC_SWAP_DISTANCE, restZ + DISC_FRONT, down) - DISC_FRONT * back,
                    )
                } else disc.position = discBase
                // Démarrage et arrêt progressifs du disque (inertie), comme une vraie platine.
                if (dt < 1f) rotor.speed = 0f // le disque a quitté le plateau
                rotor.turn(if (spin) 7f else 0f, 0.04f, pacer)
                val angle = rotor.angle
                // En vol : étiquette vers la caméra, puis à plat. Posé : il tourne sur son axe.
                val tilt = 84.4f * (1f - FastOutSlowInEasing.transform(((dt - 0.3f) / 0.36f).coerceIn(0f, 1f)))
                disc.quaternion = Quaternion.fromAxisAngle(Float3(x = 1f), tilt) *
                    Quaternion.fromAxisAngle(Float3(y = 1f), if (dt < 1f) (if (angle > 180f) angle - 360f else angle) * ((dt - 0.86f) / 0.14f).coerceIn(0f, 1f) else angle)
            }
            // Boutons : enfoncés puis relâchés (aller-retour en PRESS_MS).
            val now = SystemClock.uptimeMillis()
            var pressing = false
            buttons.forEach { (c, node) ->
                val base = buttonBase[c] ?: return@forEach
                val elapsed = now - (pressedAt[c] ?: 0L)
                val depth = if (elapsed in 0 until PRESS_MS) {
                    pressing = true
                    val u = elapsed / PRESS_MS.toFloat()
                    PRESS_DEPTH * (if (u < 0.35f) u / 0.35f else (1f - u) / 0.65f)
                } else 0f
                node.position = Position(base.x, base.y, base.z - depth)
            }
            knob?.rotation = Rotation(z = -knobAngle)
            when {
                a == 0f -> Pace.REST // chaîne pas encore entrée : rien à l'écran
                !enabled || pressing -> Pace.FULL
                else -> Pace.SWAY // le disque tourne tiroir fermé, on ne le voit pas
            }
        } },
    )
    DisposableEffect(Unit) { onDispose { disposed[0] = true; pacer.release(); sceneView?.let(::releaseSceneView) } }
}

private fun lerp(x: Float, y: Float, t: Float) = x + (y - x) * t

/** Pièce qui tourne avec de l'inertie ; [speed] en degrés par soixantième de seconde. */
internal class Rotor {
    var angle = 0f
        private set
    var speed = 0f

    fun turn(goal: Float, inertia: Float, pacer: ScenePacer) {
        speed += (goal - speed) * pacer.ease(inertia)
        if (goal == 0f && kotlin.math.abs(speed) < 0.02f) speed = 0f
        angle = (angle + speed * pacer.steps) % 360f
    }
}

internal val sceneFrameCallback = SceneView::class.java.getDeclaredField("frameCallback").apply { isAccessible = true }

/**
 * À appeler quand la scène quitte la composition, avant la destruction de ses objets Filament. SceneView 2.2.1 reposte son
 * rappel d'image sans vérifier destroy() : retiré par Compose pendant une image où ce rappel attend encore son tour, il
 * tourne une dernière fois (sur le modèle détruit) puis se reposte sans fin ; il ne peut être retiré qu'après l'image.
 */
internal fun releaseSceneView(view: SceneView) {
    view.childNodes = emptyList()
    val callback = sceneFrameCallback.get(view) as Choreographer.FrameCallback
    Handler(Looper.getMainLooper()).post { Choreographer.getInstance().removeFrameCallback(callback) }
}

/** Une texture Filament remplaçable, branchée sur un ou plusieurs paramètres d'un matériau glTF. */
internal class TextureSlot(private val engine: Engine) {
    private var texture: Texture? = null
    private val sampler = TextureSampler(
        TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.CLAMP_TO_EDGE,
    )

    fun set(material: MaterialInstance, bitmap: Bitmap, vararg parameters: String) {
        val tex = Texture.Builder()
            .width(bitmap.width).height(bitmap.height)
            .levels(0xff)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.SRGB8_A8)
            .build(engine)
        TextureHelper.setBitmap(engine, tex, 0, bitmap)
        tex.generateMipmaps(engine)
        parameters.forEach { material.setParameter(it, tex, sampler) }
        texture?.let { engine.destroyTexture(it) }
        texture = tex
    }

    fun release() {
        texture?.let { runCatching { engine.destroyTexture(it) } }
        texture = null
    }
}

/**
 * Face imprimée du CD : pochette en étiquette, reflets irisés, moyeu argenté et trou central.
 * Les UV du disque prennent le quart bas gauche de la texture pour le dessus, le quart bas droit (argenté) pour le dessous.
 */
private fun discLabel(artworkPath: String?): Bitmap {
    val size = 768
    val out = Bitmap.createBitmap(size * 2, size * 2, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val r = size / 2f
    c.drawColor(android.graphics.Color.rgb(205, 205, 212))
    c.translate(0f, size.toFloat())
    val art = artworkPath?.let { path ->
        runCatching {
            val opts = BitmapFactory.Options()
            BitmapFactory.decodeFile(File(path).absolutePath, opts)
        }.getOrNull()
    }
    if (art != null) {
        val side = minOf(art.width, art.height)
        val src = Rect((art.width - side) / 2, (art.height - side) / 2, (art.width + side) / 2, (art.height + side) / 2)
        c.drawBitmap(art, src, RectF(0f, 0f, size.toFloat(), size.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        art.recycle()
    }
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.shader = SweepGradient(
        r, r,
        intArrayOf(0x00FFFFFF, 0x40FF6EC7, 0x00FFFFFF, 0x4046E6FF, 0x00FFFFFF, 0x40FFF176, 0x00FFFFFF), null,
    )
    c.drawCircle(r, r, r, p)
    p.shader = RadialGradient(r, r, r * 0.33f, intArrayOf(0xFFF2F2F2.toInt(), 0xFF9A9A9A.toInt(), 0xFFE0E0E0.toInt()), null, Shader.TileMode.CLAMP)
    c.drawCircle(r, r, r * 0.33f, p)
    p.shader = null
    // Liserés du bord et du moyeu, comme sur le CD de la pochette.
    p.style = Paint.Style.STROKE
    p.color = 0xFFE6E6E6.toInt()
    p.strokeWidth = r * 0.03f
    c.drawCircle(r, r, r * 0.95f, p)
    p.style = Paint.Style.FILL
    p.color = 0xFF050505.toInt()
    c.drawCircle(r, r, r * 0.075f, p)
    return out
}

/** Contenu de l'afficheur : fond lilas rétroéclairé, piste et temps en gros, état et nombre de pistes. */
private fun lcdBitmap(info: LcdInfo): Bitmap {
    val w = 640
    val h = 128
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawColor(android.graphics.Color.rgb(104, 104, 158))
    val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(236, 236, 255)
        textSize = 74f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(222, 222, 250)
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    // Seule la partie droite (~58 %) de la vitre est visible : la gauche est sous le cadre de la façade.
    val x0 = w * 0.42f + 14f
    val track = info.track?.let { "%02d".format(it) } ?: "--"
    val time = "%d:%02d".format(info.seconds / 60, info.seconds % 60)
    c.drawText(info.status, x0, 38f, small)
    if (info.trackCount > 0) c.drawText("${info.trackCount} TR", w - 24f - small.measureText("${info.trackCount} TR"), 38f, small)
    val mid = Paint(big).apply { textSize = 58f }
    c.drawText(track, x0, 106f, mid)
    c.drawText(time, w - 28f - mid.measureText(time), 106f, mid)
    return out
}
