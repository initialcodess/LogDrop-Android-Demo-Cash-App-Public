package io.initialcode.logdropandroiddemoapp.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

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
        val url = URL("$baseURL$path")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")

            val token = cacheManager.getString("access_token")
            if (token != null) {
                conn.setRequestProperty("Authorization", "Bearer $token")
            }

            if (body != null && (method == "POST" || method == "PUT")) {
                conn.doOutput = true
                OutputStreamWriter(conn.outputStream).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
            }

            val statusCode = conn.responseCode
            if (statusCode == 401) {
                LogDropLogger.logError("APIClient", "Unauthorized request to ${path.substringBefore('?')}")
                throw BackendException("Unauthorized")
            }

            if (statusCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                val errorText = conn.errorStream?.bufferedReader()?.use { it.readText() }
                    ?: "Unknown error"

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
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val BASE_URL = "https://cashapp-demo.logdrop.io"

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
