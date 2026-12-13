package com.lumen.launcher

import com.lumen.launcher.domain.model.AppCategory
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.AppShortcutItem
import com.lumen.launcher.domain.usecase.SearchMatcher
import com.lumen.launcher.util.ColorTonalGenerator
import com.lumen.launcher.util.ContrastValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndPaletteTest {

    private val sampleApps = listOf(
        AppEntry("c1", "com.google.android.apps.maps", ".Maps", 0L, "Google Maps", category = AppCategory.UTILITIES),
        AppEntry("c2", "com.tencent.mm", ".LauncherUI", 0L, "微信", category = AppCategory.COMMUNICATION),
        AppEntry("c3", "com.android.camera2", ".Cam", 0L, "Camera", category = AppCategory.MEDIA),
        AppEntry("c4", "com.secret.vault", ".Main", 0L, "Secret Vault", isHidden = true)
    )

    @Test
    fun `search supports pinyin initials and full pinyin for CJK apps`() {
        val byInitials = SearchMatcher.search("wx", sampleApps, emptyMap())
        assertEquals(listOf("微信"), byInitials.apps.map { it.label })

        val byFullPinyin = SearchMatcher.search("weixin", sampleApps, emptyMap())
        assertEquals(listOf("微信"), byFullPinyin.apps.map { it.label })
    }

    @Test
    fun `search matches camelCase initials, shortcuts, settings, and excludes hidden apps`() {
        val initials = SearchMatcher.search("gm", sampleApps, emptyMap())
        assertTrue(initials.apps.any { it.label == "Google Maps" })

        val hidden = SearchMatcher.search("Secret", sampleApps, emptyMap())
        assertTrue(hidden.apps.isEmpty())

        val shortcuts = mapOf(
            "com.android.camera2" to listOf(
                AppShortcutItem("sc1", "com.android.camera2", 0L, "Take Selfie", "Take Selfie", 0)
            )
        )
        val shortcutHit = SearchMatcher.search("selfie", sampleApps, shortcuts)
        assertEquals(1, shortcutHit.shortcuts.size)

        val settingsHit = SearchMatcher.search("AMOLED", sampleApps, emptyMap())
        assertTrue(settingsHit.settings.any { it.id == "theme" })
    }

    @Test
    fun `contrast validator guarantees readable scrim range across bright and dark wallpapers`() {
        val brightAlpha = ContrastValidator.requiredScrimAlphaForText(0.92f, textIsLight = true)
        val darkAlpha = ContrastValidator.requiredScrimAlphaForText(0.05f, textIsLight = true)
        assertTrue(brightAlpha > darkAlpha)
        assertTrue(brightAlpha in 0.14f..0.54f)

        val scale = ColorTonalGenerator.generateTonalScale(0xFF4B6D9B.toInt())
        assertTrue(scale.tone95.red >= scale.tone10.red)
    }

    @Test
    fun `metadata fallback classifies undefined category apps and work profile apps accurately`() {
        assertEquals(
            AppCategory.COMMUNICATION,
            com.lumen.launcher.system.LauncherAppsMonitor.classifyAppByMetadata("com.whatsapp", "WhatsApp", false)
        )
        assertEquals(
            AppCategory.MEDIA,
            com.lumen.launcher.system.LauncherAppsMonitor.classifyAppByMetadata("com.spotify.music", "Spotify", false)
        )
        assertEquals(
            AppCategory.UTILITIES,
            com.lumen.launcher.system.LauncherAppsMonitor.classifyAppByMetadata("com.android.deskclock", "Clock", false)
        )
        assertEquals(
            AppCategory.PRODUCTIVITY,
            com.lumen.launcher.system.LauncherAppsMonitor.classifyAppByMetadata("com.example.any", "Any App", true)
        )
    }

    @Test
    fun `backup v2 payload serializes and deserializes smart feed cards cleanly`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val payload = com.lumen.launcher.data.repo.LauncherBackupPayload(
            version = 2,
            exportedAtEpochMs = 1700000000000L,
            preferences = com.lumen.launcher.domain.model.LauncherPreferences(
                drawerSortMode = com.lumen.launcher.domain.model.DrawerSortMode.MOST_USED
            ),
            homeItems = emptyList(),
            folderChildren = emptyList(),
            customizations = emptyList(),
            smartFeedCards = listOf(
                com.lumen.launcher.data.repo.BackupSmartFeedCardDto("MEDIA", 0, isCollapsed = true, isEnabled = true)
            )
        )
        val encoded = json.encodeToString(com.lumen.launcher.data.repo.LauncherBackupPayload.serializer(), payload)
        val decoded = json.decodeFromString(com.lumen.launcher.data.repo.LauncherBackupPayload.serializer(), encoded)
        assertEquals(2, decoded.version)
        assertEquals(com.lumen.launcher.domain.model.DrawerSortMode.MOST_USED, decoded.preferences.drawerSortMode)
        assertEquals(1, decoded.smartFeedCards.size)
        assertEquals("MEDIA", decoded.smartFeedCards.first().cardType)
        assertTrue(decoded.smartFeedCards.first().isCollapsed)
    }
}
