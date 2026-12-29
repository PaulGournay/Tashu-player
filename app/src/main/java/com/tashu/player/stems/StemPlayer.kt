package com.tashu.player.stems

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** État du mode stems, partagé entre le disque (écran), [StemController] (file) et [StemMixAudioProcessor] (son). */
@Singleton
class StemPlayer @Inject constructor() {
    private val _enabled = MutableStateFlow(false)
    /** Mode demandé : les morceaux séparés jouent leur fichier de stems, les autres jouent normalement. */
    val enabled: StateFlow<Boolean> = _enabled

    private val _mix = MutableStateFlow(StemMix.ALL)
    val mix: StateFlow<StemMix> = _mix

    /** Volume entendu de chaque piste (0..1), pour les lumières. Écrit par le fil audio, lu à chaque image. */
    @Volatile var meters: FloatArray = FloatArray(Stem.entries.size)
        internal set

    fun setEnabled(on: Boolean) { _enabled.value = on }
    fun setMix(mix: StemMix) { _mix.value = mix }
    fun change(transform: (StemMix) -> StemMix) = _mix.update(transform)
}
