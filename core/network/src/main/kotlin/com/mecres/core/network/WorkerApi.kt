package com.mecres.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

@Serializable data class NonceResponse(val nonce: String)

@Serializable data class VerdictRequest(val token: String)

/** The Worker returns only these three fields (section 7). */
@Serializable data class VerdictResponse(
    val playProtectVerdict: String? = null,
    val appRecognitionVerdict: String? = null,
    val deviceRecognitionVerdict: List<String> = emptyList(),
)

@Serializable data class FeedbackRequest(
    val app: String,
    val category: String,
    val text: String,
    val version: String,
    val mood: String? = null,
)

/** Routes on the shared Mecres Cloudflare Worker (source lives in the SMS Organizer repo). */
interface WorkerApi {
    @GET("v1/integrity/nonce")
    suspend fun nonce(): NonceResponse

    @POST("v1/integrity/verdict")
    suspend fun verdict(@Body body: VerdictRequest): VerdictResponse

    @POST("v1/feedback")
    suspend fun feedback(@Header("X-Integrity-Token") token: String, @Body body: FeedbackRequest)
}

object WorkerApiFactory {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun create(baseUrl: String, client: OkHttpClient): WorkerApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(WorkerApi::class.java)
}
