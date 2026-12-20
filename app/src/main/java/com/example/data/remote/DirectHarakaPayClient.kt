package com.example.data.remote

import com.example.data.model.HarakaPayBalanceResult
import com.example.data.model.HarakaPayCollectResult
import com.example.data.model.HarakaPayTx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object DirectHarakaPayClient {

    private const val BASE_URL = "https://harakapay.net"
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun maskPhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return if (digits.length >= 7) {
            "${digits.take(4)}***${digits.takeLast(3)}"
        } else {
            digits
        }
    }

    fun normalizeTzPhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 && digits.startsWith("0") -> digits
            digits.length == 12 && digits.startsWith("255") -> "0${digits.substring(3)}"
            digits.length == 9 && (digits.startsWith("6") || digits.startsWith("7")) -> "0$digits"
            else -> null
        }
    }

    fun parseIsoToEpochMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val clean = raw.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
        )
        for (pattern in formats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return clean.toLongOrNull()?.let { if (it < 10_000_000_000L) it * 1000L else it } ?: 0L
    }

    private fun JSONObject.optFlexibleDouble(vararg keys: String): Double {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            val v = opt(k)
            val parsed = when (v) {
                is Number -> v.toDouble()
                is String -> v.trim().replace(",", "").toDoubleOrNull()
                else -> null
            }
            if (parsed != null) return parsed
        }
        return 0.0
    }

    suspend fun getBalance(apiKey: String): Result<HarakaPayBalanceResult> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            require(key.isNotBlank()) { "Add HARAKAPAY_API_KEY in AI Studio Secrets panel." }
            val req = Request.Builder()
                .url("$BASE_URL/api/v1/balance")
                .header("X-API-Key", key)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching {
                        JSONObject(raw).optString("error").ifBlank { JSONObject(raw).optString("message") }
                    }.getOrNull().orEmpty().ifBlank { raw.take(160) }
                    error("HarakaPay HTTP ${resp.code}: $msg")
                }
                val json = JSONObject(raw)
                if (json.has("success") && !json.optBoolean("success", true)) {
                    error(json.optString("error", json.optString("message", "Unable to read balance")))
                }
                val data = json.optJSONObject("data") ?: json
                HarakaPayBalanceResult(
                    walletBalanceTzs = data.optFlexibleDouble("wallet_balance", "walletBalance", "balance"),
                    floatBalanceTzs = data.optFlexibleDouble("float_balance", "floatBalance"),
                )
            }
        }
    }

    suspend fun checkStatus(apiKey: String, orderId: String): Result<HarakaPayTx> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            val cleanOrder = orderId.trim()
            require(key.isNotBlank()) { "Add HARAKAPAY_API_KEY in AI Studio Secrets panel." }
            require(cleanOrder.isNotBlank()) { "Enter a valid HarakaPay order ID." }

            val encoded = URLEncoder.encode(cleanOrder, "UTF-8")
            val req = Request.Builder()
                .url("$BASE_URL/api/v1/status/$encoded")
                .header("X-API-Key", key)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching {
                        JSONObject(raw).optString("error").ifBlank { JSONObject(raw).optString("message") }
                    }.getOrNull().orEmpty().ifBlank { raw.take(160) }
                    error("HarakaPay HTTP ${resp.code}: $msg")
                }
                val json = JSONObject(raw)
                if (json.has("success") && !json.optBoolean("success", true)) {
                    error(json.optString("error", json.optString("message", "Order not found")))
                }
                val payment = json.optJSONObject("payment")
                    ?: json.optJSONObject("data")
                    ?: json
                parsePaymentObject(payment, fallbackOrderId = cleanOrder)
            }
        }
    }

    suspend fun collectPayment(
        apiKey: String,
        phone: String,
        amountTzs: Long,
        description: String,
    ): Result<HarakaPayCollectResult> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            require(key.isNotBlank()) { "Add HARAKAPAY_API_KEY in AI Studio Secrets panel." }
            val normalizedPhone = normalizeTzPhone(phone)
                ?: error("Enter a valid Tanzania mobile number (e.g. 0712345678).")
            require(amountTzs >= 100L) { "Minimum collection amount is TZS 100." }

            val payload = JSONObject()
                .put("phone", normalizedPhone)
                .put("amount", amountTzs)
            if (description.isNotBlank()) {
                payload.put("description", description.trim())
            }

            val req = Request.Builder()
                .url("$BASE_URL/api/v1/collect")
                .header("X-API-Key", key)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching {
                        JSONObject(raw).optString("error").ifBlank { JSONObject(raw).optString("message") }
                    }.getOrNull().orEmpty().ifBlank { raw.take(160) }
                    error("HarakaPay HTTP ${resp.code}: $msg")
                }
                val json = JSONObject(raw)
                if (json.has("success") && !json.optBoolean("success", true)) {
                    error(json.optString("error", json.optString("message", "USSD push failed")))
                }
                val orderId = json.optString("order_id").ifBlank { json.optString("orderId") }
                require(orderId.isNotBlank()) { "HarakaPay did not return an order_id." }
                HarakaPayCollectResult(
                    orderId = orderId,
                    message = json.optString("message", "USSD push sent to phone"),
                    amountTzs = json.optFlexibleDouble("amount").ifZero(amountTzs.toDouble()),
                    netAmountTzs = json.optFlexibleDouble("net_amount", "netAmount"),
                    feeAmountTzs = json.optFlexibleDouble("fee", "fee_amount", "feeAmount"),
                )
            }
        }
    }

    /**
     * Best-effort read-only probe for a list/history endpoint on HarakaPay.
     * Official v1 docs expose /collect, /status/{order_id}, and /balance only.
     * If a history endpoint exists and returns 200 JSON array, we import completed records automatically.
     * Otherwise returns available=false silently without raising an error.
     */
    suspend fun tryFetchRemoteHistory(apiKey: String): Pair<Boolean, List<HarakaPayTx>> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isBlank()) return@withContext false to emptyList()
        val candidates = listOf(
            "$BASE_URL/api/v1/transactions",
            "$BASE_URL/api/v1/payments",
            "$BASE_URL/api/v1/orders",
        )
        for (url in candidates) {
            val res = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("X-API-Key", key)
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val raw = resp.body?.string().orEmpty().trim()
                    if (!raw.startsWith("{") && !raw.startsWith("[")) return@use null
                    val arr = when {
                        raw.startsWith("[") -> JSONArray(raw)
                        else -> {
                            val obj = JSONObject(raw)
                            obj.optJSONArray("transactions")
                                ?: obj.optJSONArray("payments")
                                ?: obj.optJSONArray("orders")
                                ?: obj.optJSONArray("data")
                                ?: obj.optJSONArray("items")
                                ?: return@use null
                        }
                    }
                    val items = mutableListOf<HarakaPayTx>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i)
                        if (item != null) {
                            val tx = parsePaymentObject(item)
                            if (tx.orderId.isNotBlank()) items.add(tx)
                        }
                    }
                    items
                }
            }.getOrNull()
            if (res != null) {
                return@withContext true to res
            }
        }
        false to emptyList()
    }

    private fun parsePaymentObject(obj: JSONObject, fallbackOrderId: String = ""): HarakaPayTx {
        val orderId = obj.optString("order_id")
            .ifBlank { obj.optString("orderId") }
            .ifBlank { obj.optString("id") }
            .ifBlank { fallbackOrderId }
        val status = obj.optString("status", "pending").lowercase(Locale.US).trim()
        val gross = obj.optFlexibleDouble("amount", "gross_amount", "grossAmount")
        val fee = obj.optFlexibleDouble("fee_amount", "fee", "feeAmount")
        val net = obj.optFlexibleDouble("net_amount", "netAmount").let {
            if (it > 0.0) it else (gross - fee).coerceAtLeast(0.0)
        }
        val created = obj.optString("created_at").ifBlank { obj.optString("createdAt") }
        val completed = obj.optString("completed_at").ifBlank { obj.optString("completedAt") }
        val epoch = parseIsoToEpochMs(completed.ifBlank { created })
        val phone = obj.optString("phone").ifBlank { obj.optString("msisdn") }
        val desc = obj.optString("description").ifBlank { obj.optString("reference") }

        return HarakaPayTx(
            orderId = orderId,
            status = status,
            amountTzs = gross,
            netAmountTzs = net,
            feeAmountTzs = fee,
            phoneMasked = if (phone.isNotBlank()) maskPhone(phone) else "",
            description = desc,
            countryCode = "TZ",
            createdAtIso = created,
            completedAtIso = completed,
            completedEpochMs = epoch,
        )
    }

    private fun Double.ifZero(fallback: Double): Double = if (this > 0.0) this else fallback
}
