package io.initialcode.logdropandroiddemoapp.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class APIClient private constructor(context: Context) {
    private val cacheManager = CacheManager.getInstance(context)
    private val baseURL = BASE_URL

    suspend fun request(
        path: String,
        method: String = "GET",
        body: JSONObject? = null
    ): JSONObject = JSONObject(send(path, method, body))

    /** Authenticated request whose response body is a JSON array. */
    suspend fun requestArray(path: String): JSONArray = JSONArray(send(path, "GET", null))

    /** Authenticated GET that returns the raw response body, for callers that decode it themselves. */
    suspend fun requestText(path: String): String = send(path, "GET", null)

    private suspend fun send(
        path: String,
        method: String,
        body: JSONObject?
    ): String = withContext(Dispatchers.IO) {
        // A body goes out only on POST and PUT; other methods that need one (OkHttp requires it for
        // POST/PUT/PATCH) get an empty body. No media type on the body, so the Content-Type header
        // below is sent as is.
        val requestBody = when {
            body != null && (method == "POST" || method == "PUT") -> body.toString().toRequestBody(null)
            method == "POST" || method == "PUT" || method == "PATCH" -> ByteArray(0).toRequestBody(null)
            else -> null
        }

        val builder = Request.Builder()
            .url("$baseURL$path")
            .method(method, requestBody)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")

        val token = cacheManager.getString("access_token")
        if (token != null) {
            builder.header("Authorization", "Bearer $token")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            val statusCode = response.code
            if (statusCode == 401) {
                LogDropLogger.logError("APIClient", "Unauthorized request to ${path.substringBefore('?')}")
                throw BackendException("Unauthorized")
            }

            val responseText = response.body?.string().orEmpty()
            if (statusCode in 200..299) {
                responseText
            } else {
                val errorText = responseText.ifEmpty { "Unknown error" }

                val message = try {
                    JSONObject(errorText).optString("message", "An unknown error occurred")
                } catch (_: Exception) {
                    errorText
                }
                LogDropLogger.logError(
                    "APIClient",
                    "Request to ${path.substringBefore('?')} failed with status $statusCode: $message"
                )
                throw BackendException(message)
            }
        }
    }

    companion object {
        const val BASE_URL = "https://cashapp-demo.logdrop.io"

        /**
         * One client for the whole app. The LogDrop Gradle plugin rewrites OkHttpClient.Builder.build()
         * to add the SDK's interceptors, so these calls are recorded with trace propagation.
         */
        private val httpClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        @Volatile
        private var INSTANCE: APIClient? = null

        fun getInstance(context: Context): APIClient {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: APIClient(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

class BackendException(message: String) : Exception(message)
