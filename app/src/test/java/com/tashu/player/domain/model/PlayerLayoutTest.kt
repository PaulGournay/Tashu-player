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

    @Test fun `aucun bouton est un choix gardé`() {
        val none = ThemeSettings(player = PlayerLayout(buttons = emptySet()))
        assertEquals(none, json.decodeFromString(ThemeSettings.serializer(), json.encodeToString(ThemeSettings.serializer(), none)))
    }
}
