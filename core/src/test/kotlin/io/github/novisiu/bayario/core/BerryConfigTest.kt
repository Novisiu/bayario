package io.github.novisiu.bayario.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BerryConfigTest {

    @Test
    fun `there are five groups with the game growth times`() {
        assertEquals(listOf(16L, 20L, 42L, 44L, 67L), BerryConfig.groups.map { it.growthHours })
        assertEquals(listOf("h16", "h20", "h42", "h44", "h67"), BerryConfig.groups.map { it.id })
    }

    @Test
    fun `limits match the game table`() {
        val limits = BerryConfig.groups.map { it.firstLimit.toHours() to it.limit.toHours() }
        assertEquals(listOf(7L to 12L, 7L to 12L, 8L to 15L, 8L to 15L, 8L to 15L), limits)
    }

    @Test
    fun `berry lists are complete and do not overlap`() {
        assertEquals(listOf(12, 11, 22, 12, 7), BerryConfig.groups.map { it.berries.size })
        val all = BerryConfig.groups.flatMap { it.berries }
        assertEquals("a berry appears in two groups", all.size, all.toSet().size)
    }

    @Test
    fun `each group features four of its own berries`() {
        BerryConfig.groups.forEach { group ->
            assertEquals(4, group.featured.size)
            assertTrue(group.berries.containsAll(group.featured))
        }
    }

    @Test
    fun `every berry has its own English, Spanish and Chinese name`() {
        val all = BerryConfig.groups.flatMap { it.berries }
        assertEquals(all.size, all.map { it.en }.toSet().size)
        assertEquals(all.size, all.map { it.es }.toSet().size)
        assertEquals(all.size, all.map { it.zh }.toSet().size)
    }

    @Test
    fun `names follow the app language and fall back to English`() {
        val cheri = BerryConfig.group("h16").berries.first()
        assertEquals("Zreza", cheri.name("es"))
        assertEquals("Cheri", cheri.name("en"))
        assertEquals("樱子果", cheri.name("zh"))
        assertEquals("Cheri", cheri.name("fr"))
        assertEquals(listOf("Lichi", "Aslac", "Zonlan", "Arabol"), BerryConfig.group("h67").featured.map { it.es })
    }

    @Test
    fun `unknown group ids fail loudly`() {
        assertThrows(IllegalArgumentException::class.java) { BerryConfig.group("h99") }
    }
}
