package com.example.data.network

import com.example.data.model.OtpSendResult
import com.example.data.model.OtpVerifyResult
import com.example.data.security.CryptoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class OtpApiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendOtp(
        scriptUrl: String,
        email: String,
        purpose: String,
        instituteName: String
    ): OtpSendResult = withContext(Dispatchers.IO) {
        val safeUrl = CryptoUtils.safeHttpUrl(scriptUrl)
            ?: return@withContext OtpSendResult(
                ok = false,
                error = "Email OTP service URL is not configured."
            )

        val payload = JSONObject().apply {
            put("action", "send")
            put("email", CryptoUtils.normalizeEmail(email))
            put("purpose", purpose)
            put("brand", "You Nex")
            put("instituteName", instituteName.ifBlank { "You Nex" })
        }

        executeJsonPost(safeUrl, payload).fold(
            onSuccess = { json ->
                val ok = json.optBoolean("ok", false)
                OtpSendResult(
                    ok = ok,
                    challengeId = json.optString("challengeId", ""),
                    maskedEmail = json.optString("maskedEmail", email),
                    expiresInSec = json.optInt("expiresInSec", 300),
                    cooldownSec = json.optInt("cooldownSec", 45).coerceAtLeast(15),
                    error = if (ok) "" else json.optString("error", json.optString("message", "OTP bhejne mein samasya aayi."))
                )
            },
            onFailure = { err ->
                OtpSendResult(ok = false, error = err.message ?: "Network error while sending OTP.")
            }
        )
    }

    suspend fun verifyOtp(
        scriptUrl: String,
        email: String,
        purpose: String,
        challengeId: String,
        otp: String
    ): OtpVerifyResult = withContext(Dispatchers.IO) {
        val safeUrl = CryptoUtils.safeHttpUrl(scriptUrl)
            ?: return@withContext OtpVerifyResult(
                ok = false,
                error = "Email OTP service URL is not configured."
            )

        val payload = JSONObject().apply {
            put("action", "verify")
            put("email", CryptoUtils.normalizeEmail(email))
            put("purpose", purpose)
            put("challengeId", challengeId)
            put("otp", otp.trim())
        }

        executeJsonPost(safeUrl, payload).fold(
            onSuccess = { json ->
                val ok = json.optBoolean("ok", false)
                val verified = json.optBoolean("verified", ok)
                OtpVerifyResult(
                    ok = ok,
                    verified = ok && verified,
                    verificationToken = json.optString("verificationToken", ""),
                    error = if (ok && verified) "" else json.optString("error", json.optString("message", "Invalid or expired OTP."))
                )
            },
            onFailure = { err ->
                OtpVerifyResult(ok = false, error = err.message ?: "Network error while verifying OTP.")
            }
        )
    }

    private fun executeJsonPost(url: String, payload: JSONObject): Result<JSONObject> = runCatching {
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful && rawBody.isEmpty()) {
                error("Server returned HTTP ${response.code}")
            }
            if (!rawBody.startsWith("{")) {
                error("Invalid OTP service response (HTTP ${response.code}).")
            }
            JSONObject(rawBody)
        }
    }
}
