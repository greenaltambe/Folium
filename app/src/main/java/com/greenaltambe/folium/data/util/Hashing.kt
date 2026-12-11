package com.greenaltambe.folium.data.util

import java.io.InputStream
import java.security.MessageDigest

/**
 * Streams [input] through SHA-256 without loading it into memory and returns lowercase hex.
 * The caller owns the stream; this does not close it.
 */
fun sha256(input: InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        digest.update(buffer, 0, read)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
