package com.ksu.swe483.vitrine.data.model

import com.google.gson.annotations.SerializedName

data class Profile(
    @SerializedName("id") val id: String = "",
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("role") val role: String? = null,
    @SerializedName("group_id") val groupId: String? = null
)

/** Only the fields a customer may edit. */
data class UpdateProfileRequest(
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone") val phone: String
)
