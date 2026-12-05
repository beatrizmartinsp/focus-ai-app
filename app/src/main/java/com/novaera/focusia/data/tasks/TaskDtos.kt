package com.novaera.focusia.data.tasks

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** DTOs mirroring the backend JSON exactly (see `/openapi.json` on the API, tag `tasks`). */

@Serializable
data class TaskDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    val done: Boolean = false,
    val important: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    @SerialName("order_id") val orderId: Int,
)

@Serializable
data class TaskCreateRequest(
    val title: String,
    val description: String? = null,
    val done: Boolean = false,
    val important: Boolean = false,
)

/** PATCH body: only non-null fields are sent (the API client uses `explicitNulls = false`). */
@Serializable
data class TaskUpdateRequest(
    val title: String? = null,
    val description: String? = null,
    val done: Boolean? = null,
    val important: Boolean? = null,
    @SerialName("order_id") val orderId: Int? = null,
)

@Serializable
data class TaskErrorDto(
    val detail: String? = null,
)
