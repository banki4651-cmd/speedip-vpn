package com.speedip.vpn.network

import android.content.Context
import com.speedip.vpn.model.IpInfo
import com.speedip.vpn.model.WarpAccount
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object WarpApi {
    private const val PREFS_NAME = "speedip_warp_prefs"
    private const val KEY_PRIVATE = "wg_private_key"
    private const val KEY_PUBLIC = "wg_public_key"
    private const val KEY_PEER_PUBLIC = "wg_peer_public_key"
    private const val KEY_V4 = "wg_v4"
    private const val KEY_V6 = "wg_v6"

    private const val DEFAULT_WARP_PEER_PUB = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="

    suspend fun getOrRegisterWarpAccount(context: Context): WarpAccount = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedPriv = prefs.getString(KEY_PRIVATE, null)
        val savedPub = prefs.getString(KEY_PUBLIC, null)
        val savedPeer = prefs.getString(KEY_PEER_PUBLIC, null)
        val savedV4 = prefs.getString(KEY_V4, null)
        val savedV6 = prefs.getString(KEY_V6, null)

        if (!savedPriv.isNullOrBlank() && !savedPub.isNullOrBlank() && !savedPeer.isNullOrBlank() && !savedV4.isNullOrBlank()) {
            return@withContext WarpAccount(
                privateKey = savedPriv,
                publicKey = savedPub,
                peerPublicKey = savedPeer,
                v4Address = savedV4,
                v6Address = savedV6 ?: "2606:4700:110:8a36:df92:102a:9602:fa18/128"
            )
        }

        val keyPair = KeyPair()
        val privBase64 = keyPair.privateKey.toBase64()
        val pubBase64 = keyPair.publicKey.toBase64()

        val account = registerWithCloudflare(privBase64, pubBase64)
        prefs.edit()
            .putString(KEY_PRIVATE, account.privateKey)
            .putString(KEY_PUBLIC, account.publicKey)
            .putString(KEY_PEER_PUBLIC, account.peerPublicKey)
            .putString(KEY_V4, account.v4Address)
            .putString(KEY_V6, account.v6Address)
            .apply()
        account
    }

    private fun registerWithCloudflare(privBase64: String, pubBase64: String): WarpAccount {
        val url = URL("https://api.cloudflareclient.com/v0a2158/reg")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", "okhttp/3.12.1")
            setRequestProperty("CF-Client-Version", "a-6.11-2223")
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val body = JSONObject().apply {
            put("key", pubBase64)
            put("install_id", "")
            put("fcm_token", "")
            put("tos", sdf.format(Date()))
            put("model", "Android")
            put("serial_number", "")
            put("locale", "en_US")
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }

        val code = conn.responseCode
        if (code !in 200..299) {
            throw IllegalStateException("خطا در ثبت‌نام WARP (کد $code)")
        }

        val responseText = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        val json = JSONObject(responseText)
        val config = json.getJSONObject("config")
        val iface = config.getJSONObject("interface")
        val addresses = iface.getJSONObject("addresses")
        val v4 = addresses.getString("v4").let { if (it.contains("/")) it else "$it/32" }
        val v6 = addresses.optString("v6", "2606:4700:110:8a36:df92:102a:9602:fa18")
            .let { if (it.contains("/")) it else "$it/128" }

        val peers = config.getJSONArray("peers")
        val peerPub = if (peers.length() > 0) {
            peers.getJSONObject(0).optString("public_key", DEFAULT_WARP_PEER_PUB)
        } else {
            DEFAULT_WARP_PEER_PUB
        }

        return WarpAccount(
            privateKey = privBase64,
            publicKey = pubBase64,
            peerPublicKey = peerPub,
            v4Address = v4,
            v6Address = v6
        )
    }

    suspend fun fetchPublicIpInfo(): IpInfo = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://ipwho.is/")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "SpeedIPVPN/1.0")
            }
            if (conn.responseCode in 200..299) {
                val text = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(text)
                if (json.optBoolean("success", true)) {
                    val connObj = json.optJSONObject("connection")
                    return@withContext IpInfo(
                        ip = json.optString("ip", "---"),
                        country = json.optString("country", "---"),
                        city = json.optString("city", ""),
                        isp = connObj?.optString("isp", "") ?: ""
                    )
                }
            }
        } catch (_: Exception) {
        }

        try {
            val url = URL("https://api.ipify.org?format=json")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (conn.responseCode in 200..299) {
                val text = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(text)
                return@withContext IpInfo(ip = json.optString("ip", "---"))
            }
        } catch (_: Exception) {
        }

        IpInfo()
    }
}
