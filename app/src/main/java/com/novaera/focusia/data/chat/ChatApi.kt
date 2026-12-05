package com.novaera.focusia.data.chat

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Invocation
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

/** Retrofit client for the Focus AI chat endpoints (`/chat/sessions/...`). */
interface ChatApi {

    @POST("chat/sessions")
    suspend fun createSession(@Body body: CreateSessionRequest = CreateSessionRequest()): ChatSessionDto

    /** Newest first. */
    @GET("chat/sessions")
    suspend fun listSessions(): List<ChatSessionDto>

    /** Oldest first. */
    @GET("chat/sessions/{id}/messages")
    suspend fun listMessages(@Path("id") sessionId: Long): List<ChatMessageDto>

    /** Synchronous AI turn: can take 10–60+ s while the assistant calls its tools. */
    @SlowCall
    @POST("chat/sessions/{id}/messages")
    suspend fun sendMessage(@Path("id") sessionId: Long, @Body body: SendMessageRequest): ChatReplyDto

    /** 204, no body. */
    @DELETE("chat/sessions/{id}")
    suspend fun deleteSession(@Path("id") sessionId: Long): retrofit2.Response<Unit>

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

        fun create(baseUrl: String): ChatApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(SlowCallTimeoutInterceptor)
                .build()
            return Retrofit.Builder()
                .baseUrl(baseUrl.trimEnd('/') + "/")
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ChatApi::class.java)
        }
    }
}

/** Marks an endpoint whose response can take minutes; it gets [SLOW_READ_TIMEOUT_S] instead of the default. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class SlowCall

private const val SLOW_READ_TIMEOUT_S = 150

private object SlowCallTimeoutInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val slow = chain.request().tag(Invocation::class.java)
            ?.method()?.isAnnotationPresent(SlowCall::class.java) == true
        val next = if (slow) {
            chain.withReadTimeout(SLOW_READ_TIMEOUT_S, TimeUnit.SECONDS)
                .withWriteTimeout(30, TimeUnit.SECONDS)
        } else {
            chain
        }
        return next.proceed(chain.request())
    }
}
