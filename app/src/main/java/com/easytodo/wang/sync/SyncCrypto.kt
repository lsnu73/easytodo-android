package com.easytodo.wang.sync

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object SyncCrypto {
    private val random = SecureRandom()

    fun randomBase64(bytes: Int = 32): String =
        ByteArray(bytes).also(random::nextBytes).let { Base64.encodeToString(it, Base64.NO_WRAP) }

    /**
     * message = "easytodo-pair-v2\n" + challengeId + "\n" + serverNonce + "\n" + deviceId + "\n" + clientNonce
     * proof = Base64(HMAC-SHA256(PIN, message))
     */
    fun pairProof(
        pin: String,
        challengeId: String,
        serverNonce: String,
        deviceId: String,
        clientNonce: String,
    ): String {
        val message = "easytodo-pair-v2\n$challengeId\n$serverNonce\n$deviceId\n$clientNonce"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(pin.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return Base64.encodeToString(mac.doFinal(message.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }
}