package com.tashu.player.domain.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerLayoutTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun `réglages d'avant la 0,3,7 gardés, lecteur allégé`() {
        val old = json.decodeFromString(ThemeSettings.serializer(), """{"mode":"DARK","miniDisc":true}""")
        assertEquals(ThemeSettings(mode = ThemeMode.DARK, miniDisc = true, player = PlayerLayout()), old)
    }

    @Test fun `panneau coupé en 0,3,7 reste sans verre`() {
        val old = json.decodeFromString(ThemeSettings.serializer(), """{"player":{"showPanel":false}}""")
        assertEquals(PlayerGlass.NONE, old.player.glass)
    }

    @Test fun `chaque choix de verre est relu tel quel, et le panneau redonne le réglage d'origine`() {
        for (glass in PlayerGlass.entries) assertEquals(glass, PlayerLayout().withGlass(glass).glass)
        assertEquals(PlayerLayout(), PlayerLayout().withGlass(PlayerGlass.BUTTONS).withGlass(PlayerGlass.PANEL))
    }

    @Test fun `hauteur des boutons gardée, automatique par défaut`() {
        assertEquals(null, json.decodeFromString(ThemeSettings.serializer(), """{"player":{"showPanel":true}}""").player.controlsHeight)
        val set = ThemeSettings(player = PlayerLayout(controlsHeight = 0.4f))
        assertEquals(set, json.decodeFromString(ThemeSettings.serializer(), json.encodeToString(ThemeSettings.serializer(), set)))
    }

    @Test fun `aucun bouton est un choix gardé`() {
        val none = ThemeSettings(player = PlayerLayout(buttons = emptySet()))
        assertEquals(none, json.decodeFromString(ThemeSettings.serializer(), json.encodeToString(ThemeSettings.serializer(), none)))
    }
}
