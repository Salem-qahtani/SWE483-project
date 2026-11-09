package com.ksu.swe483.vitrine

import com.ksu.swe483.vitrine.ui.catalog.ProductFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks that the Catalog's search/filters become the right PostgREST query values (FR4). */
class ProductFiltersTest {

    @Test
    fun noFilters_sendsNoParameters() {
        val f = ProductFilters()
        assertNull(f.nameParam)
        assertNull(f.categoryParam)
        assertNull(f.minPriceParam)
        assertNull(f.maxPriceParam)
        assertNull(f.availableParam)
        assertFalse(f.isFiltering)
    }

    @Test
    fun allFilters_areCombined() {
        val f = ProductFilters(
            keyword = "latte", categoryId = "c1", minPrice = 15.0, maxPrice = 30.5, availableOnly = true
        )
        assertEquals("ilike.*latte*", f.nameParam)
        assertEquals("eq.c1", f.categoryParam)
        assertEquals("gte.15", f.minPriceParam)
        assertEquals("lte.30.5", f.maxPriceParam)
        assertEquals("eq.true", f.availableParam)
        assertTrue(f.hasDialogFilters)
    }

    @Test
    fun keyword_isTrimmed_andBlankMeansNoSearch() {
        assertEquals("cold brew", ProductFilters.cleanKeyword("  cold brew  "))
        assertNull(ProductFilters.cleanKeyword("   "))
        assertNull(ProductFilters.cleanKeyword(null))
    }

    @Test
    fun bigPrices_neverUseScientificNotation() {
        assertEquals("10000000", ProductFilters.formatAmount(10_000_000.0))
        assertEquals("12.5", ProductFilters.formatAmount(12.50))
    }
}
