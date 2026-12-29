package com.angleshootmedia.pemisahfoto

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class LicenseResult(val ok: Boolean, val message: String)

object LicenseManager {
    // =========================================================================
    // PENGATURAN SERVER LISENSI (Ganti setelah deploy Cloudflare Worker gratis)
    // =========================================================================
    const val DEFAULT_SERVER_URL = "https://as-media-license.billymilanisti1899.workers.dev"
    const val SIGNING_SECRET = "ASM_PRO_KEY_766727"
    const val TRIAL_DAYS = 3
    // Ubah ke true jika ingin mengunci aplikasi secara otomatis setelah masa trial habis
    const val REQUIRE_LICENSE_AFTER_TRIAL = true

    private const val PREF_NAME = "as_media_license_v1"
    private const val K_KEY = "lic_key"
    private const val K_SIG = "lic_sig"
    private const val K_BUYER = "lic_buyer"
    private const val K_FIRST_RUN = "first_run_ms"
    private const val K_CUSTOM_URL = "custom_server_url"

    fun getServerUrl(context: Context): String {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return p.getString(K_CUSTOM_URL, DEFAULT_SERVER_URL)?.trim()?.trimEnd('/').orEmpty().ifBlank { DEFAULT_SERVER_URL }
    }

    fun setCustomServerUrl(context: Context, url: String) {
        val clean = url.trim().trimEnd('/')
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(K_CUSTOM_URL, clean.ifBlank { DEFAULT_SERVER_URL }).apply()
    }

    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        val aid = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        } catch (_: Exception) { "unknown" }
        val raw = "$aid:${Build.BRAND}:${Build.MODEL}"
        val md = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = md.joinToString("") { "%02X".format(it) }
        return "AND-${hex.substring(0, 12)}"
    }

    private fun hmacSha256Hex(secret: String, message: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02X".format(it) }
    }

    fun isActivatedOffline(context: Context): Boolean {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val key = p.getString(K_KEY, "")?.trim().orEmpty()
        val sig = p.getString(K_SIG, "")?.trim().orEmpty()
        if (key.isEmpty() || sig.isEmpty()) return false
        val expected = hmacSha256Hex(SIGNING_SECRET, "$key|${getDeviceId(context)}|android")
        return sig.equals(expected, ignoreCase = true)
    }

    fun getSavedKey(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(K_KEY, "") ?: ""
    }

    fun getTrialDaysLeft(context: Context): Int {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        var first = p.getLong(K_FIRST_RUN, 0L)
        if (first <= 0L) {
            first = System.currentTimeMillis()
            p.edit().putLong(K_FIRST_RUN, first).apply()
        }
        val elapsedDays = ((System.currentTimeMillis() - first) / 86_400_000L).toInt()
        return (TRIAL_DAYS - elapsedDays).coerceAtLeast(0)
    }

    fun shouldBlockApp(context: Context): Boolean {
        if (!REQUIRE_LICENSE_AFTER_TRIAL) return false
        if (isActivatedOffline(context)) return false
        return getTrialDaysLeft(context) <= 0
    }

    fun getStatusSummary(context: Context): String {
        if (isActivatedOffline(context)) {
            val k = getSavedKey(context)
            return "PRO AKTIF PERMANEN ($k)"
        }
        val left = getTrialDaysLeft(context)
        return if (left > 0) "MODE TRIAL PRO (Sisa $left hari)" else "TRIAL BERAKHIR — PERLU AKTIVASI"
    }

    fun activateOnline(context: Context, rawKey: String): LicenseResult {
        val key = rawKey.trim().uppercase()
        if (key.length < 8) return LicenseResult(false, "Masukkan kode lisensi yang valid (mis. ASM-XXXX-XXXX-XXXX).")
        val baseUrl = getServerUrl(context)
        if (baseUrl.contains("YOUR-SUBDOMAIN")) {
            return LicenseResult(false, "URL Server Lisensi belum diisi. Deploy Cloudflare Worker dulu lalu masukkan URL-nya.")
        }
        return try {
            val devId = getDeviceId(context)
            val devName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val payload = JSONObject().apply {
                put("key", key)
                put("device_id", devId)
                put("platform", "android")
                put("device_name", devName)
            }
            val conn = (URL("$baseUrl/api/activate").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 12000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyStr = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() } ?: "{}"
            val res = JSONObject(bodyStr)
            if (code in 200..299 && res.optBoolean("ok", false)) {
                val sig = res.optString("signature", "")
                val expected = hmacSha256Hex(SIGNING_SECRET, "$key|$devId|android")
                if (!sig.equals(expected, ignoreCase = true)) {
                    return LicenseResult(false, "Signature server tidak cocok. Pastikan SIGNING_SECRET di server & aplikasi sama.")
                }
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                    .putString(K_KEY, key)
                    .putString(K_SIG, sig)
                    .putString(K_BUYER, res.optString("buyer", ""))
                    .apply()
                LicenseResult(true, res.optString("message", "Aktivasi berhasil! AS_Media Pro aktif permanen."))
            } else {
                LicenseResult(false, res.optString("error", "Aktivasi gagal (HTTP $code)."))
            }
        } catch (e: Exception) {
            LicenseResult(false, "Gagal menghubungi server lisensi: ${e.message}")
        }
    }
}
