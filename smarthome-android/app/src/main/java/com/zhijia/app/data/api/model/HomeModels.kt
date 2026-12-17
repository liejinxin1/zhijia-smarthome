package com.zhijia.app.data.api.model

import com.google.gson.annotations.SerializedName

data class HomeSummary(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("role") val role: String,
    @SerializedName("created_at") val createdAt: String,
)

data class HomeDetail(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("role") val role: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("member_count") val memberCount: Int,
)

data class HomeListResponse(
    @SerializedName("homes") val homes: List<HomeSummary>,
)

data class CreateHomeRequest(
    @SerializedName("name") val name: String,
)
