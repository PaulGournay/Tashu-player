package com.tashu.player.ui.coverflow

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.lifecycle.Lifecycle
import io.github.sceneview.SceneView
import kotlin.math.pow

/** Cadence demandée par une scène 3D à la fin d'une image. */
internal enum class Pace(val delayMs: Long) {
    /** Animation : chaque image de l'écran. */
    FULL(0),
    /** Pièce qui tourne en continu : environ 30 images par seconde. */
    SPIN(25),
    /** Balancement très lent de la caméra (quelques pixels par seconde) : environ 20 images par seconde. */
    SWAY(42),
    /** Rien ne bouge : encore quelques images, puis plus aucune jusqu'au prochain changement. */
    REST(42),
}

/** Images rendues avant l'arrêt : Filament saute des images quand le GPU est en retard, la dernière doit être à l'écran. */
private const val SETTLE_FRAMES = 20

/**
 * Dessine une [SceneView] seulement quand c'est utile. SceneView 2.2.1 rend une image à chaque rafraîchissement de l'écran,
 * même immobile. Ici, [frame] retient les états Compose lus pour préparer l'image : dès que l'un d'eux change, la scène
 * repart à pleine cadence. Ce qui n'est pas un état Compose (texture remplacée, bouton enfoncé) doit appeler [wake].
 */
internal class ScenePacer {
    private val main = Handler(Looper.getMainLooper())
    private val observer = SnapshotStateObserver { run -> if (Looper.myLooper() == main.looper) run() else main.post(run) }
    private val onStateChanged: (ScenePacer) -> Unit = { it.wake() }
    private var view: SceneView? = null
    private var callback: Choreographer.FrameCallback? = null
    private var dirty = true
    private var settled = 0
    private var lastNanos = 0L

    /** Durée depuis l'image précédente, en soixantièmes de seconde : les vitesses ne dépendent pas de la cadence. */
    var steps = 1f
        private set

    /** Part du chemin à parcourir pendant cette image pour un lissage de [perStep] par soixantième de seconde. */
    fun ease(perStep: Float) = 1f - (1f - perStep).pow(steps)

    fun attach(sceneView: SceneView) {
        view = sceneView
        callback = sceneFrameCallback.get(sceneView) as Choreographer.FrameCallback
        observer.start()
        sceneView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = wake()
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = wake()
            override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
        })
    }

    /** À appeler avant [releaseSceneView] : plus aucune image n'est demandée ensuite. */
    fun release() {
        view = null
        observer.stop()
        observer.clear()
    }

    /** Quelque chose a changé : prochaine image dès que possible. */
    fun wake() {
        dirty = true
        settled = 0
        // En arrière-plan, SceneView a retiré son rappel ; il le repose lui-même au retour.
        if (view?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) schedule(0)
    }

    /** À appeler dans `onFrame` : [prepare] place la scène et donne la cadence voulue pour la suite. */
    fun frame(frameTimeNanos: Long, prepare: () -> Pace) {
        if (view == null) return
        val elapsed = (frameTimeNanos - lastNanos) / 1e9f
        steps = if (elapsed in 0f..0.1f) elapsed * 60f else 1f
        lastNanos = frameTimeNanos
        dirty = false
        var pace = Pace.FULL
        observer.observeReads(this, onStateChanged) { pace = prepare() }
        if (dirty) pace = Pace.FULL
        if (pace != Pace.REST) settled = 0
        if (pace == Pace.REST && ++settled > SETTLE_FRAMES) {
            settled = 0
            callback?.let(Choreographer.getInstance()::removeFrameCallback)
        } else schedule(pace.delayMs)
    }

    // SceneView a déjà redemandé une image : on la remplace, il n'y a jamais qu'un rappel en attente.
    private fun schedule(delayMs: Long) {
        val cb = callback ?: return
        val choreographer = Choreographer.getInstance()
        choreographer.removeFrameCallback(cb)
        if (delayMs == 0L) choreographer.postFrameCallback(cb) else choreographer.postFrameCallbackDelayed(cb, delayMs)
    }
}
