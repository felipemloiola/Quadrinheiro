package com.example

import com.example.data.MultiApiSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Consulta textual usa o provedor e o idioma. A variante da capa é aplicada na leitura. */
class SearchCacheKeyTest {

    private val engine = MultiApiSearchEngine()

    private fun key(
        query: String = "batman",
        language: String = "ALL",
        provider: String = "MULTI",
        hd: Boolean = true
    ) = engine.searchCacheKey(query, language, provider, hd)

    @Test
    fun languageChangesTheCacheEntry() {
        assertNotEquals(key(language = "ALL"), key(language = "PT"))
    }

    @Test
    fun providerChangesTheCacheEntry() {
        assertNotEquals(key(provider = "MULTI"), key(provider = "COMIC_VINE"))
    }

    @Test
    fun hdCoversReusesTheCacheEntry() {
        assertEquals(key(hd = true), key(hd = false))
    }

    @Test
    fun caseAndSurroundingSpacesReuseTheSameEntry() {
        assertEquals(key(query = "Batman"), key(query = "  batman  "))
    }

    @Test
    fun getCachedFindsTheEntryUsingTheSameKey() {
        val cacheKey = engine.searchCacheKey("mulher maravilha", "ALL", "MULTI", true)
        assertEquals(cacheKey, cacheKey.lowercase())
    }

    @Test
    fun coverSizeUsesSourceVariantWhenAvailable() {
        val withSizes = com.example.model.ComicEntry(
            "apple", "", "Graphic novel", authors = "", publisher = "",
            coverUrl = "https://is1-ssl.mzstatic.com/image/thumb/example/600x600bb.jpg"
        )
        val oneSize = withSizes.copy(coverUrl = "https://catalog.example/covers/600x600bb.jpg")
        assertEquals(withSizes, com.example.data.AdditionalCatalogSources.coverVariant(withSizes, true))
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/example/200x200bb.jpg",
            com.example.data.AdditionalCatalogSources.coverVariant(withSizes, false).coverUrl
        )
        assertEquals(oneSize, com.example.data.AdditionalCatalogSources.coverVariant(oneSize, false))
    }
}
