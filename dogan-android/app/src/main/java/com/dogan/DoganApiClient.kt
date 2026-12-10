package com.dogan

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * HTTP client for the Dogan API (auth, telemetry, sounds, diagnostics).
 *
 * Camera frames leave the phone via [submitTelemetry] → `POST {base}/api/v1/telemetry`.
 * Do not call LLM providers from Android; the Dogan API forwards stored frames server-side.
 */
class DoganApiClient(
    private val httpClient: OkHttpClient = createHttpClient(),
    private val deviceId: String,
    private val deviceName: String = "",
) {
    @Volatile private var lastSslWarning: String? = null

    fun testConnection(baseUrl: String): Boolean {
        if (!isValidBaseUrl(baseUrl)) return false
        return authenticate(baseUrl)
    }

    /** Authenticate and register this device with the API. */
    fun connectWithApi(baseUrl: String): ConnectProbeResult {
        if (!isValidBaseUrl(baseUrl)) {
            return ConnectProbeResult(false, "Invalid server URL")
        }
        val auth = authenticateDetailed(baseUrl)
        if (!auth.success) {
            return ConnectProbeResult(false, auth.error ?: "Authentication failed")
        }
        registerDevice(baseUrl)
        return ConnectProbeResult(true)
    }

    fun pingHealthWithLatency(baseUrl: String): HealthResult? {
        if (!isValidBaseUrl(baseUrl)) return null
        val start = System.currentTimeMillis()
        val request = Request.Builder()
            .url("$baseUrl/api/v1/health")
            .get()
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                HealthResult(
                    success = response.isSuccessful,
                    latencyMs = latency,
                    httpCode = response.code,
                )
            }
        } catch (e: Exception) {
            logSslWarningIfNeeded(e)
            HealthResult(success = false, latencyMs = System.currentTimeMillis() - start, error = e.message)
        }
    }

    fun authenticateWithResult(baseUrl: String): AuthResult {
        if (!isValidBaseUrl(baseUrl)) return AuthResult(false, error = "Invalid base URL")
        val start = System.currentTimeMillis()
        val detailed = authenticateDetailed(baseUrl)
        return AuthResult(
            success = detailed.success,
            latencyMs = System.currentTimeMillis() - start,
            token = if (detailed.success) SessionCredentials.bearerToken else null,
            error = detailed.error,
        )
    }

    fun submitTelemetry(baseUrl: String, payload: JSONObject): Boolean {
        if (!ensureAuthenticated(baseUrl)) {
            AppLogger.warn("Telemetry", "Upload skipped: not authenticated")
            return false
        }
        val response = postAuthenticatedWithBody(baseUrl, "/api/v1/telemetry", payload.toString())
        if (response.result == PostResult.Success) return true
        val detail = response.body?.take(200)?.ifBlank { null } ?: "HTTP failure"
        val rearB = payload.optString("rear_camera_frame_base64").length
        val frontB = payload.optString("front_camera_frame_base64").length
        val bodyB = payload.toString().length
        AppLogger.warn(
            "Telemetry",
            "Upload failed for device $deviceId: ${response.result} — $detail (body≈${bodyB}b frames rear=${rearB} front=${frontB})",
        )
        return false
    }

    /** Ensures a row exists in the fleet `devices` table (`POST /api/v1/devices/register`). */
    fun registerDevice(baseUrl: String): Boolean {
        if (!ensureAuthenticated(baseUrl)) return false
        val payload = JSONObject().put("device_id", deviceId)
        if (deviceName.isNotBlank()) payload.put("device_name", deviceName)
        return postAuthenticated(baseUrl, "/api/v1/devices/register", payload.toString()) == PostResult.Success
    }

    fun fetchSoundsManifest(baseUrl: String): JSONArray? {
        if (!ensureAuthenticated(baseUrl)) return null
        return getAuthenticatedJson(baseUrl, "/api/v1/sounds")
    }

    fun fetchSettings(baseUrl: String): JSONObject? {
        if (!ensureAuthenticated(baseUrl)) return null
        return getAuthenticatedObject(baseUrl, "/api/v1/settings?device_id=$deviceId")
    }

    /** Upsert a single android setting on the server (`PUT /api/v1/settings`). */
    fun putSetting(baseUrl: String, key: String, value: Any?): Boolean {
        if (!ensureAuthenticated(baseUrl)) return false
        val payload = JSONObject()
            .put("platform", "android")
            .put("key", key)
            .put("value", value?.toString() ?: "")
            .toString()
        val first = executePut(baseUrl, "/api/v1/settings", payload, SessionCredentials.bearerToken)
        if (first == PostResult.Success) return true
        if (first != PostResult.Unauthorized) return false
        clearToken()
        if (!authenticate(baseUrl)) return false
        return executePut(baseUrl, "/api/v1/settings", payload, SessionCredentials.bearerToken) == PostResult.Success
    }

    fun downloadFile(baseUrl: String, url: String): ByteArray? {
        if (!ensureAuthenticated(baseUrl)) return null
        val token = SessionCredentials.bearerToken ?: return null
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.bytes()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches pending server asks. With [waitSec] > 0 the server holds the
     * request open (long-poll) until an ask arrives or the wait elapses —
     * the phone sends data/images only in response to these asks.
     */
    fun fetchPendingActions(baseUrl: String, waitSec: Int = 0): JSONArray? {
        if (!ensureAuthenticated(baseUrl)) return null
        // Server expects device-id and returns {"actions":[...]}.
        val wait = if (waitSec > 0) "&wait_sec=$waitSec" else ""
        return getAuthenticatedJson(baseUrl, "/api/v1/actions/pending?device-id=$deviceId$wait")
    }

    /** Mark a pending phone action as finished (`PUT /api/v1/actions/:id/ack`). */
    fun acknowledgeAction(baseUrl: String, actionId: Long, status: String = "done"): Boolean {
        if (actionId <= 0L) return false
        if (!ensureAuthenticated(baseUrl)) return false
        val payload = JSONObject().put("status", status).toString()
        val path = "/api/v1/actions/$actionId/ack"
        val first = executePut(baseUrl, path, payload, SessionCredentials.bearerToken)
        if (first == PostResult.Success) return true
        if (first != PostResult.Unauthorized) return false
        clearToken()
        if (!authenticate(baseUrl)) return false
        return executePut(baseUrl, path, payload, SessionCredentials.bearerToken) == PostResult.Success
    }

    fun submitDiagnosticAudio(
        baseUrl: String,
        wavFile: File,
        metadata: JSONObject,
    ): Boolean {
        if (!ensureAuthenticated(baseUrl)) return false
        val token = SessionCredentials.bearerToken ?: return false
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("metadata", metadata.toString())
            .addFormDataPart(
                "audio",
                wavFile.name,
                wavFile.asRequestBody("audio/wav".toMediaType()),
            )
            .build()
        val request = Request.Builder()
            .url("$baseUrl/api/v1/diagnostic-audio")
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()
        return try {
            httpClient.newCall(request).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    fun getBearerToken(): String? = SessionCredentials.bearerToken

    fun consumeSslWarning(): String? {
        val warning = lastSslWarning
        lastSslWarning = null
        return warning
    }

    private fun postAuthenticated(baseUrl: String, path: String, body: String): PostResult {
        val firstAttempt = executePost(baseUrl, path, body, SessionCredentials.bearerToken)
        if (firstAttempt.result != PostResult.Unauthorized) return firstAttempt.result
        clearToken()
        if (!authenticate(baseUrl)) return PostResult.Failed
        return executePost(baseUrl, path, body, SessionCredentials.bearerToken).result
    }

    private fun postAuthenticatedWithBody(baseUrl: String, path: String, body: String): PostResponse {
        val first = executePost(baseUrl, path, body, SessionCredentials.bearerToken)
        if (first.result != PostResult.Unauthorized) return first
        clearToken()
        if (!authenticate(baseUrl)) return PostResponse(PostResult.Failed, null)
        return executePost(baseUrl, path, body, SessionCredentials.bearerToken)
    }

    private fun getAuthenticatedArray(baseUrl: String, path: String): JSONArray? {
        val token = SessionCredentials.bearerToken ?: return null
        val request = Request.Builder()
            .url("$baseUrl$path")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                JSONArray(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getAuthenticatedJson(baseUrl: String, path: String): JSONArray? {
        val json = getAuthenticatedObject(baseUrl, path) ?: return null
        return when {
            json.has("models") -> json.optJSONArray("models")
            json.has("sounds") -> json.optJSONArray("sounds")
            json.optJSONArray("actions") != null -> json.optJSONArray("actions")
            else -> JSONArray(json.toString())
        }
    }

    private fun getAuthenticatedObject(baseUrl: String, path: String): JSONObject? {
        val token = SessionCredentials.bearerToken ?: return null
        val request = Request.Builder()
            .url("$baseUrl$path")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                JSONObject(body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun pingHealth(baseUrl: String): HealthResult? = pingHealthWithLatency(baseUrl)

    private fun isValidBaseUrl(baseUrl: String): Boolean {
        val trimmed = baseUrl.trim()
        return trimmed.startsWith("http://") || trimmed.startsWith("https://")
    }

    private fun ensureAuthenticated(baseUrl: String): Boolean {
        if (SessionCredentials.hasFreshToken(TOKEN_REFRESH_LEAD_MS)) return true
        return authenticate(baseUrl)
    }

    private fun authenticate(baseUrl: String): Boolean = authenticateDetailed(baseUrl).success

    private fun authenticateDetailed(baseUrl: String): AuthResult {
        val username = SessionCredentials.username
        val password = SessionCredentials.password
        if (username.isBlank() || password.isBlank()) {
            return AuthResult(false, error = "Username and password are required")
        }
        val payload = JSONObject()
            .put("username", username)
            .put("password", password)
            .put("device_id", deviceId)
        if (deviceName.isNotBlank()) payload.put("device_name", deviceName)
        val body = payload.toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v1/auth")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverError = parseErrorMessage(responseBody)
                    return AuthResult(
                        false,
                        error = serverError ?: "Authentication failed (HTTP ${response.code})",
                    )
                }
                if (responseBody.isBlank()) {
                    return AuthResult(false, error = "Empty authentication response")
                }
                val json = JSONObject(responseBody)
                val token = json.getString("token")
                val expiresAt = parseExpiresAt(json.optString("expires_at"))
                SessionCredentials.applyAuthToken(token, expiresAt)
                AuthResult(true, token = token)
            }
        } catch (e: Exception) {
            logSslWarningIfNeeded(e)
            AuthResult(false, error = e.message ?: "Authentication request failed")
        }
    }

    private fun parseErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        return try {
            JSONObject(body).optString("error").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun executePost(baseUrl: String, path: String, body: String, token: String?): PostResponse {
        if (token.isNullOrBlank()) return PostResponse(PostResult.Unauthorized, null)
        val request = Request.Builder()
            .url("$baseUrl$path")
            .header("Authorization", "Bearer $token")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        // Retry once on transport failure (e.g. connection reset mid-upload) on a fresh
        // connection: pooled connections sometimes hang until read timeout on this path.
        var lastFailure: Exception? = null
        for (attempt in 0..1) {
            try {
                return httpClient.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string()
                    val result = when {
                        response.isSuccessful -> PostResult.Success
                        response.code == 401 -> PostResult.Unauthorized
                        else -> PostResult.Failed
                    }
                    PostResponse(result, responseBody)
                }
            } catch (e: Exception) {
                lastFailure = e
                logSslWarningIfNeeded(e)
                if (attempt == 0) {
                    AppLogger.warn("Telemetry", "POST $path transport failed (${e.message}); retrying on fresh connection")
                    httpClient.connectionPool.evictAll()
                    try {
                        Thread.sleep(POST_RETRY_DELAY_MS)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
            }
        }
        lastFailure?.let {
            AppLogger.warn("Telemetry", "POST $path failed after retry: ${it.message}")
        }
        return PostResponse(PostResult.Failed, null)
    }

    private fun executePut(baseUrl: String, path: String, body: String, token: String?): PostResult {
        if (token.isNullOrBlank()) return PostResult.Unauthorized
        val request = Request.Builder()
            .url("$baseUrl$path")
            .header("Authorization", "Bearer $token")
            .put(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> PostResult.Success
                    response.code == 401 -> PostResult.Unauthorized
                    else -> PostResult.Failed
                }
            }
        } catch (e: Exception) {
            logSslWarningIfNeeded(e)
            PostResult.Failed
        }
    }

    private fun logSslWarningIfNeeded(error: Exception) {
        val message = error.message.orEmpty()
        if (message.contains("SSL", ignoreCase = true) ||
            message.contains("certificate", ignoreCase = true) ||
            message.contains("Trust anchor", ignoreCase = true)
        ) {
            lastSslWarning = message
            AppLogger.warn("SSL", "Certificate warning: $message")
        }
    }

    private fun parseExpiresAt(expiresAt: String): Long {
        if (expiresAt.isBlank()) return System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)
        return try {
            Instant.parse(expiresAt).toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)
        }
    }

    private fun clearToken() {
        SessionCredentials.clearToken()
    }

    private enum class PostResult { Success, Unauthorized, Failed }

    data class HealthResult(
        val success: Boolean,
        val latencyMs: Long,
        val httpCode: Int = 0,
        val error: String? = null,
    )

    data class AuthResult(
        val success: Boolean,
        val latencyMs: Long = 0,
        val token: String? = null,
        val error: String? = null,
    )

    data class ConnectProbeResult(
        val apiOk: Boolean,
        val error: String? = null,
    ) {
        val success: Boolean get() = apiOk
    }

    private data class PostResponse(val result: PostResult, val body: String?)

    companion object {
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
        private const val TOKEN_REFRESH_LEAD_MS = 5 * 60 * 1000L
        private const val POST_RETRY_DELAY_MS = 1_000L

        private fun createHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                // HTTP/1.1 only: h2 stream resets were dropping large telemetry POSTs on the production path.
                .protocols(listOf(Protocol.HTTP_1_1))
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .sslSocketFactory(
                    SslWarningTrustManager.createSocketFactory(),
                    object : javax.net.ssl.X509TrustManager {
                        override fun checkClientTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) = Unit
                        override fun checkServerTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) = Unit
                        override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
                    },
                )
                .hostnameVerifier(SslWarningTrustManager.hostnameVerifier)
                .build()
        }
    }
}
