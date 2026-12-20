package com.example.data.remote

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.concurrent.TimeUnit

data class ServiceAccountInfo(
    val projectId: String,
    val clientEmail: String,
    val privateKeyPem: String,
    val tokenUri: String,
)

object DirectGoogleAuthClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    const val SCOPE_GA4 = "https://www.googleapis.com/auth/analytics.readonly"
    const val SCOPE_FIREBASE_AUTH = "https://www.googleapis.com/auth/identitytoolkit"

    private val tokenCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

    fun parseServiceAccount(rawJson: String): Result<ServiceAccountInfo> = runCatching {
        val obj = JSONObject(rawJson)
        val type = obj.optString("type")
        require(type == "service_account") { "Selected file is not a Google service_account JSON." }
        val projectId = obj.getString("project_id")
        val clientEmail = obj.getString("client_email")
        val privateKey = obj.getString("private_key")
        val tokenUri = obj.optString("token_uri", "https://oauth2.googleapis.com/token")
        require(projectId.isNotBlank() && clientEmail.isNotBlank() && privateKey.contains("PRIVATE KEY")) {
            "Service account JSON is missing required fields."
        }
        ServiceAccountInfo(projectId, clientEmail, privateKey, tokenUri)
    }

    fun fromSecrets(
        projectId: String,
        clientEmail: String,
        privateKeyRaw: String,
    ): ServiceAccountInfo? {
        fun isReal(v: String) = v.isNotBlank() && !v.startsWith("MY_") && !v.startsWith("PASTE_")
        val cleanProject = projectId.trim().trim('"')
        val cleanEmail = clientEmail.trim().trim('"')
        val cleanKey = privateKeyRaw.trim().trim('"')
        if (!isReal(cleanProject) || !isReal(cleanEmail) || !isReal(cleanKey)) return null
        // Also accept base64-encoded full service_account JSON if provided
        if (!cleanKey.contains("PRIVATE KEY") && cleanKey.length > 400) {
            val decoded = runCatching {
                String(Base64.decode(cleanKey.replace("\\s".toRegex(), ""), Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull()
            if (decoded != null && decoded.trimStart().startsWith("{")) {
                parseServiceAccount(decoded).getOrNull()?.let { return it }
            }
        }
        return ServiceAccountInfo(
            projectId = cleanProject,
            clientEmail = cleanEmail,
            privateKeyPem = cleanKey,
            tokenUri = "https://oauth2.googleapis.com/token",
        )
    }

    fun clearCache() {
        tokenCache.clear()
    }

    suspend fun getAccessToken(
        account: ServiceAccountInfo,
        scopes: String = SCOPE_GA4,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val nowSec = System.currentTimeMillis() / 1000L
            val cacheKey = "${account.clientEmail}|$scopes"
            tokenCache[cacheKey]?.let { (tok, exp) ->
                if (nowSec < exp - 120L) return@runCatching tok
            }

            val headerJson = """{"alg":"RS256","typ":"JWT"}"""
            val payloadJson = JSONObject().apply {
                put("iss", account.clientEmail)
                put("scope", scopes)
                put("aud", account.tokenUri)
                put("iat", nowSec)
                put("exp", nowSec + 3600L)
            }.toString()

            val headerB64 = base64Url(headerJson.toByteArray(Charsets.UTF_8))
            val payloadB64 = base64Url(payloadJson.toByteArray(Charsets.UTF_8))
            val signingInput = "$headerB64.$payloadB64"

            val cleanedPem = account.privateKeyPem
                .trim()
                .trim('"')
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replace("\\n", "")
                .replace("\n", "")
                .replace("\r", "")
                .replace(" ", "")
                .replace("\t", "")
            val keyBytes = Base64.decode(cleanedPem, Base64.DEFAULT)
            val privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyBytes))

            val signer = Signature.getInstance("SHA256withRSA")
            signer.initSign(privateKey)
            signer.update(signingInput.toByteArray(Charsets.US_ASCII))
            val signatureB64 = base64Url(signer.sign())
            val assertion = "$signingInput.$signatureB64"

            val body = FormBody.Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                .add("assertion", assertion)
                .build()

            val req = Request.Builder()
                .url(account.tokenUri)
                .post(body)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errDetail = runCatching { JSONObject(raw).optString("error_description", raw.take(180)) }
                        .getOrDefault(raw.take(180))
                    error("OAuth2 token error (${resp.code}): $errDetail")
                }
                val json = JSONObject(raw)
                val token = json.getString("access_token")
                val expiresIn = json.optLong("expires_in", 3600L)
                tokenCache[cacheKey] = token to (nowSec + expiresIn)
                token
            }
        }
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}
