package com.ksu.swe483.vitrine.ui.catalog

/**
 * Everything the user chose on the Catalog tab (FR4): keyword, category, price range,
 * available only. A null value means "no filter" for that field.
 *
 * The ...Param properties turn each choice into the PostgREST text that
 * RetrofitClient.api.getProducts(...) expects (see the comment at the top of ApiService.kt).
 * A null param is left out of the URL by Retrofit.
 *
 * It's a data class, so `old == new` tells the ViewModel whether anything really changed.
 */
data class ProductFilters(
    val keyword: String? = null,
    val categoryId: String? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val availableOnly: Boolean = false
) {
    /** "ilike.*latte*" = name contains "latte", ignoring upper/lower case. */
    val nameParam: String?
        get() = keyword?.let { "ilike.*$it*" }

    val categoryParam: String?
        get() = categoryId?.let { "eq.$it" }

    val minPriceParam: String?
        get() = minPrice?.let { "gte.${formatAmount(it)}" }

    val maxPriceParam: String?
        get() = maxPrice?.let { "lte.${formatAmount(it)}" }

    val availableParam: String?
        get() = if (availableOnly) "eq.true" else null

    /** True when the filter dialog's options (price / availability) are in use. */
    val hasDialogFilters: Boolean
        get() = minPrice != null || maxPrice != null || availableOnly

    /** True when anything narrows the list (used to pick the empty-state message). */
    val isFiltering: Boolean
        get() = keyword != null || categoryId != null || hasDialogFilters

    companion object {
        /**
         * 15.0 -> "15", 12.5 -> "12.5". Never scientific notation like "1.0E7",
         * which is what Double.toString() gives for big numbers.
         */
        fun formatAmount(value: Double): String =
            value.toBigDecimal().stripTrailingZeros().toPlainString()

        /** Search box text -> keyword: trimmed, and null when blank (= no search). */
        fun cleanKeyword(text: String?): String? =
            text?.trim()?.takeIf { it.isNotEmpty() }
    }
}
