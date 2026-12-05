package com.novaera.focusia.data.tasks

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/** Retrofit client for the Focus AI task endpoints (`/tasks/...`). */
interface TaskApi {

    /** 201 with the created task. */
    @POST("tasks")
    suspend fun create(@Body body: TaskCreateRequest): TaskDto

    /** Sorted by `order_id`. `null` filters are left out of the query. Max [MAX_LIMIT] per page. */
    @GET("tasks")
    suspend fun list(
        @Query("important") important: Boolean? = null,
        @Query("done") done: Boolean? = null,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = MAX_LIMIT,
    ): List<TaskDto>

    @GET("tasks/{id}")
    suspend fun get(@Path("id") id: Long): TaskDto

    /** Partial update. Setting `order_id` moves the task; the server shifts the others. */
    @PATCH("tasks/{id}")
    suspend fun update(@Path("id") id: Long, @Body body: TaskUpdateRequest): TaskDto

    /** 204, no body. */
    @DELETE("tasks/{id}")
    suspend fun delete(@Path("id") id: Long): Response<Unit>

    companion object {
        const val MAX_LIMIT = 100
        const val TITLE_MAX = 255
        const val DESCRIPTION_MAX = 2000

        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

        fun create(baseUrl: String): TaskApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(baseUrl.trimEnd('/') + "/")
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(TaskApi::class.java)
        }
    }
}
