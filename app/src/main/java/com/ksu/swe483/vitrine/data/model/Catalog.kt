package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

data class Category(
    @SerializedName("id") val id: String = "",
    @SerializedName("group_id") val groupId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("is_active") val isActive: Boolean = false
)

data class Product(
    @SerializedName("id") val id: String = "",
    @SerializedName("category_id") val categoryId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("price") val price: Double = 0.0,
    @SerializedName("is_available") val isAvailable: Boolean = false,
    // Only filled when the request uses select=*,category:categories(name)
    @SerializedName("category") val category: CategoryRef? = null
)

/** The embedded category object returned by the `category:categories(name)` select. */
data class CategoryRef(
    @SerializedName("name") val name: String? = null
)
