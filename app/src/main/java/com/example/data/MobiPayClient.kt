package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID

const val MOBIPAY_MIN_AMOUNT_UGX = 500L
const val MOBIPAY_MAX_AMOUNT_UGX = 10_000_000L

data class MobiPayConfig(
    val baseUrl: String,
    val apiKey: String,
    val merchantId: String,
    val callbackUrl: String = ""
) {
    val hasValidBaseUrl: Boolean
        get() = isValidMobiPayBaseUrl(baseUrl)

    val isConfigured: Boolean
        get() = hasValidBaseUrl && apiKey.isNotBlank() && merchantId.isNotBlank()

    companion object {
        fun fromBuildConfig(): MobiPayConfig = MobiPayConfig(
            baseUrl = BuildConfig.MOBIPAY_API_BASE_URL.trim().trimEnd('/'),
            apiKey = BuildConfig.MOBIPAY_API_KEY.trim(),
            merchantId = BuildConfig.MOBIPAY_MERCHANT_ID.trim(),
            callbackUrl = BuildConfig.MOBIPAY_CALLBACK_URL.trim()
        )
    }
}

sealed class MobiPayResult {
    data class NotConfigured(val missingFields: List<String>) : MobiPayResult()
    data class Initiated(
        val reference: String,
        val externalRef: String,
        val status: String,
        val message: String
    ) : MobiPayResult()

    data class StatusUpdate(
        val reference: String,
        val status: String,
        val message: String
    ) : MobiPayResult()

    data class Failed(val message: String) : MobiPayResult()
}

fun MobiPayConfig.missingFields(): List<String> = buildList {
    if (!hasValidBaseUrl) add("MOBIPAY_API_BASE_URL")
    if (apiKey.isBlank()) add("MOBIPAY_API_KEY")
    if (merchantId.isBlank()) add("MOBIPAY_MERCHANT_ID")
}

fun isValidMobiPayBaseUrl(rawUrl: String): Boolean {
    val clean = rawUrl.trim()
    if (clean.isEmpty()) return false
    return try {
        val uri = URI(clean)
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        if (host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" || host == "169.254.169.254") {
            return false
        }
        true
    } catch (_: Exception) {
        false
    }
}

fun normalizeUgandaMomoPhone(rawPhone: String): String? {
    val digits = rawPhone.filter { it.isDigit() }
    val normalized = when {
        digits.startsWith("256") && digits.length == 12 -> digits
        digits.startsWith("0") && digits.length == 10 -> "256" + digits.drop(1)
        digits.length == 9 && digits.startsWith("7") -> "256$digits"
        else -> return null
    }
    val prefix = normalized.substring(3, 5)
    return if (prefix in setOf("70", "74", "75", "76", "77", "78", "79", "39")) {
        normalized
    } else {
        null
    }
}

fun detectUgandanCarrier(normalizedPhone: String?): String {
    if (normalizedPhone.isNullOrBlank() || normalizedPhone.length < 5) return "Mobile Money"
    return when (normalizedPhone.substring(3, 5)) {
        "76", "77", "78", "39" -> "MTN MoMo"
        "70", "74", "75" -> "Airtel Money"
        else -> "Mobile Money"
    }
}

fun validateMobiPayAmount(amountUGX: Long): String? = when {
    amountUGX < MOBIPAY_MIN_AMOUNT_UGX -> "Minimum payment is ${formatUGX(MOBIPAY_MIN_AMOUNT_UGX)}."
    amountUGX > MOBIPAY_MAX_AMOUNT_UGX -> "Maximum single payment is ${formatUGX(MOBIPAY_MAX_AMOUNT_UGX)}."
    else -> null
}

class MobiPayClient(
    private val config: MobiPayConfig = MobiPayConfig.fromBuildConfig()
) {
    val isConfigured: Boolean get() = config.isConfigured
    val missingFields: List<String> get() = config.missingFields()

    suspend fun requestCollection(
        phoneRaw: String,
        amountUGX: Long,
        description: String,
        externalReference: String = "NEN-${UUID.randomUUID().toString().take(8).uppercase()}"
    ): MobiPayResult {
        if (!config.isConfigured) {
            return MobiPayResult.NotConfigured(config.missingFields())
        }
        val phone = normalizeUgandaMomoPhone(phoneRaw)
            ?: return MobiPayResult.Failed("Enter a valid Uganda MTN or Airtel number (e.g. 0771234567).")
        val amountErr = validateMobiPayAmount(amountUGX)
        if (amountErr != null) {
            return MobiPayResult.Failed(amountErr)
        }
        val carrier = detectUgandanCarrier(phone)

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val endpoint = URL("${config.baseUrl.trimEnd('/')}/v1/payments/collect")
                connection = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                    setRequestProperty("X-Merchant-Id", config.merchantId)
                }

                val payload = JSONObject().apply {
                    put("amount", amountUGX)
                    put("currency", "UGX")
                    put("phone_number", phone)
                    put("network", carrier)
                    put("external_reference", externalReference)
                    put("description", description.trim().take(120).ifBlank { "Nenowa payment" })
                    if (config.callbackUrl.isNotBlank() && isValidMobiPayBaseUrl(config.callbackUrl)) {
                        put("callback_url", config.callbackUrl)
                    }
                }

                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                }

                val code = connection.responseCode
                val rawBody = readBodySafely(connection, code)
                if (code in 200..299) {
                    val json = runCatching { JSONObject(rawBody) }.getOrNull()
                    val data = json?.optJSONObject("data") ?: json
                    val ref = data?.optString("transaction_ref")
                        ?.takeIf { it.isNotBlank() }
                        ?: data?.optString("reference")
                            ?.takeIf { it.isNotBlank() }
                        ?: externalReference
                    val status = data?.optString("status")
                        ?.takeIf { it.isNotBlank() }
                        ?: "pending"
                    val message = json?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                        ?: "Approve the $carrier prompt on +$phone to complete payment."
                    MobiPayResult.Initiated(
                        reference = ref,
                        externalRef = externalReference,
                        status = status,
                        message = message
                    )
                } else {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optString("message").takeIf { it.isNotBlank() }
                    }.getOrNull() ?: "MobiPay request failed (HTTP $code). Verify your merchant credentials and endpoint."
                    MobiPayResult.Failed(errMsg)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                MobiPayResult.Failed(
                    e.message?.takeIf { it.isNotBlank() }?.let { "Connection error: $it" }
                        ?: "Could not reach MobiPay right now."
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun checkPaymentStatus(reference: String): MobiPayResult {
        if (!config.isConfigured) {
            return MobiPayResult.NotConfigured(config.missingFields())
        }
        val cleanRef = reference.trim()
        if (!Regex("^[A-Za-z0-9_-]{3,80}$").matches(cleanRef)) {
            return MobiPayResult.Failed("Invalid payment reference.")
        }
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val endpoint = URL("${config.baseUrl.trimEnd('/')}/v1/payments/$cleanRef")
                connection = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                    setRequestProperty("X-Merchant-Id", config.merchantId)
                }
                val code = connection.responseCode
                val rawBody = readBodySafely(connection, code)
                if (code in 200..299) {
                    val json = runCatching { JSONObject(rawBody) }.getOrNull()
                    val data = json?.optJSONObject("data") ?: json
                    val status = data?.optString("status")?.takeIf { it.isNotBlank() } ?: "pending"
                    val msg = json?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Payment status: ${status.replace("_", " ")}"
                    MobiPayResult.StatusUpdate(
                        reference = cleanRef,
                        status = status,
                        message = msg
                    )
                } else {
                    MobiPayResult.Failed("Could not verify payment status (HTTP $code).")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                MobiPayResult.Failed("Could not reach MobiPay to check status.")
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun readBodySafely(connection: HttpURLConnection, code: Int): String {
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
    }
}

enum class TestCallbackStatus(val wireValue: String, val displayLabel: String) {
    AWAITING_CALLBACK("pending_callback", "Awaiting Callback"),
    SUCCESS("completed", "Callback: Success"),
    PENDING("pending", "Callback: Pending"),
    FAILED("failed", "Callback: Failed")
}

fun buildMobiPayTestReference(seed: String = UUID.randomUUID().toString()): String {
    val token = seed.filter { it.isLetterOrDigit() }.uppercase().take(8).padEnd(8, '0')
    return "TEST-NEN-$token"
}

fun maskApiKeyPresence(rawKey: String): String {
    val clean = rawKey.trim()
    return when {
        clean.isEmpty() -> "Not configured in Secrets"
        clean.length < 8 -> "Configured (masked)"
        else -> "Configured (••••${clean.takeLast(4)})"
    }
}

fun buildSimulatedCallbackPayload(
    reference: String,
    normalizedPhone: String,
    amountUGX: Long,
    status: TestCallbackStatus
): String {
    val carrier = detectUgandanCarrier(normalizedPhone)
    fun esc(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
    return """
        {
          "mode": "simulation",
          "event": "payment.${esc(status.wireValue)}",
          "external_reference": "${esc(reference)}",
          "amount": ${amountUGX.coerceAtLeast(0L)},
          "currency": "UGX",
          "phone_number": "${esc(normalizedPhone)}",
          "network": "${esc(carrier)}",
          "status": "${esc(status.wireValue)}",
          "signature_header": "X-MobiPay-Signature (HMAC-SHA256 verified server-side)"
        }
    """.trimIndent()
}

