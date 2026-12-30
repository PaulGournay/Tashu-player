package com.tashu.player.stems

/** Pistes d'un fichier de stems, dans l'ordre où `stems.py` les écrit (deux canaux chacune). */
enum class Stem(val label: String) { VOCALS("Voix"), DRUMS("Batterie"), BASS("Basse"), OTHER("Reste") }

/** Réglage du disque : volume (0..1) et coupure de chaque piste. Une piste coupée garde son volume. */
data class StemMix(val levels: List<Float> = List(Stem.entries.size) { 1f }, val muted: Set<Stem> = emptySet()) {

    fun level(stem: Stem): Float = levels[stem.ordinal]
    fun gain(stem: Stem): Float = if (stem in muted) 0f else level(stem)

    /** Même résultat à l'oreille, quel que soit le volume gardé par les pistes coupées. */
    fun soundsLike(other: StemMix): Boolean = Stem.entries.all { gain(it) == other.gain(it) }

    /** Glisser : la piste se rallume. */
    fun withLevel(stem: Stem, level: Float): StemMix =
        copy(levels = levels.toMutableList().also { it[stem.ordinal] = level.coerceIn(0f, 1f) }, muted = muted - stem)

    /** Toucher. Une piste baissée à zéro au doigt revient à fond, sinon la rallumer ne s'entendrait pas. */
    fun toggled(stem: Stem): StemMix = when {
        gain(stem) > 0f -> copy(muted = muted + stem)
        level(stem) > 0f -> copy(muted = muted - stem)
        else -> withLevel(stem, 1f)
    }

    /** Doigt maintenu : [stem] seule. */
    fun only(stem: Stem): StemMix =
        (if (level(stem) > 0f) this else withLevel(stem, 1f)).copy(muted = Stem.entries.toSet() - stem)

    /** Isoler avec TalkBack, qui ne peut pas maintenir : [stem] seule ; encore une fois : tout revient. */
    fun soloed(stem: Stem): StemMix = if (muted == Stem.entries.toSet() - stem) copy(muted = emptySet()) else only(stem)

    companion object {
        val ALL = StemMix()
        val INSTRUMENTAL = StemMix(muted = setOf(Stem.VOCALS))
        val VOCALS = StemMix(muted = setOf(Stem.DRUMS, Stem.BASS, Stem.OTHER))
    }
}
