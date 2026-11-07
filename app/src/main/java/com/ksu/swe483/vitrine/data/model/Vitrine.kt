package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

data class Vitrine(
    @SerializedName("id") val id: String = "",
    @SerializedName("group_id") val groupId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("logo_url") val logoUrl: String? = null,
    @SerializedName("contact_phone") val contactPhone: String? = null,
    @SerializedName("contact_email") val contactEmail: String? = null,
    @SerializedName("address") val address: String? = null,
    @SerializedName("is_active") val isActive: Boolean = false
)
