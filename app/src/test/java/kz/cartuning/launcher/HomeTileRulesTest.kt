package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTileRulesTest {
    private fun fallback() = listOf(HomeTile("nav", "Навигация"), HomeTile("apps", "Приложения"))

    @Test
    fun normalizeRepairsBlankAndDuplicateIdsAndKeepsUniqueIdentity() {
        val input = listOf(
            HomeTile("same", "  Музыка  ", packageName = " com.player ", className = " PlayerActivity ", appLabel = " Player "),
            HomeTile("same", "Телефон"),
            HomeTile(" ", "Карты")
        )
        val result = HomeTileRules.normalize(input, fallback())
        assertEquals(3, result.size)
        assertEquals("same", result[0].id)
        assertEquals("Музыка", result[0].title)
        assertEquals("com.player", result[0].packageName)
        assertEquals("PlayerActivity", result[0].className)
        assertTrue(result.map { it.id }.toSet().size == result.size)
    }

    @Test
    fun normalizeClearsStaleLaunchMetadataWhenPackageIsMissing() {
        val result = HomeTileRules.normalize(
            listOf(HomeTile("x", "Tile", packageName = " ", className = "OldActivity", appLabel = "Old app")),
            fallback()
        )
        assertEquals("", result.single().packageName)
        assertEquals("", result.single().className)
        assertEquals("", result.single().appLabel)
    }

    @Test
    fun normalizeCapsTilesAtTwentyFourAndUsesFallbackForEmptyTitles() {
        val input = (0 until 30).map { HomeTile("id_$it", if (it == 0) " " else "Tile $it") }
        val result = HomeTileRules.normalize(input, fallback())
        assertEquals(HomeTileRules.MAX_TILES, result.size)
        assertEquals("Навигация", result.first().title)
    }

    @Test
    fun normalizeRestoresDefaultsWhenStoredListIsEmpty() {
        assertEquals(fallback(), HomeTileRules.normalize(emptyList(), fallback()))
    }

    @Test
    fun nextCustomIdAvoidsCollisions() {
        assertEquals("custom_123", HomeTileRules.nextCustomId(emptySet(), 123L))
        assertEquals("custom_123_2", HomeTileRules.nextCustomId(setOf("custom_123", "custom_123_1"), 123L))
    }

    @Test
    fun moveChangesOrderAndIgnoresInvalidMoves() {
        val items = listOf(HomeTile("a", "A"), HomeTile("b", "B"), HomeTile("c", "C"))
        assertEquals(listOf("b", "a", "c"), HomeTileRules.move(items, "b", -1).map { it.id })
        assertEquals(listOf("a", "b", "c"), HomeTileRules.move(items, "missing", 1).map { it.id })
        assertEquals(listOf("a", "b", "c"), HomeTileRules.move(items, "a", -1).map { it.id })
    }
}