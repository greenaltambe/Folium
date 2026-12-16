package com.greenaltambe.folium.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/** A reason syncing did not go through, worded for the person using the app. */
class SyncFailure(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The few things sync needs of a WebDAV server such as Koofr: a folder, and files in it. Only
 * secure addresses are used, as the password goes with every request.
 */
class WebDav(
    address: String,
    private val user: String,
    private val password: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
    private val secureOnly: Boolean = true, // switched off only to test against a local server
) : SyncStore {
    private val base = address.trim().trimEnd('/')

    private fun url(path: String = ""): String {
        val url = if (path.isEmpty()) base else "$base/${path.trim('/')}"
        if (secureOnly && !url.startsWith("https://")) {
            throw SyncFailure("The address must start with https://")
        }
        return try { url.toHttpUrl().toString() } catch (e: IllegalArgumentException) {
            throw SyncFailure("That is not a web address", e)
        }
    }

    private fun request(path: String, method: String, body: ByteArray? = null, depth: Int? = null) =
        Request.Builder()
            .url(url(path))
            .header("Authorization", Credentials.basic(user, password, Charsets.UTF_8))
            .apply { if (depth != null) header("Depth", depth.toString()) }
            .method(method, body?.toRequestBody("application/octet-stream".toMediaType())
                ?: if (method == "PUT" || method == "POST") ByteArray(0).toRequestBody() else null)
            .build()

    /** Runs the call, turning what goes wrong into a [SyncFailure]; [ok] says which codes are fine. */
    private suspend fun <T> call(
        path: String,
        method: String,
        body: ByteArray? = null,
        depth: Int? = null,
        ok: (Int) -> Boolean = { it in 200..299 },
        then: (Int, ByteArray) -> T,
    ): T = withContext(Dispatchers.IO) {
        try {
            client.newCall(request(path, method, body, depth)).execute().use { response ->
                val code = response.code
                when {
                    code == 401 || code == 403 ->
                        throw SyncFailure("Wrong email or app password")
                    !ok(code) -> throw SyncFailure("The server said $code")
                }
                then(code, response.body.bytes())
            }
        } catch (e: SyncFailure) {
            throw e
        } catch (e: IOException) {
            throw SyncFailure("Cannot reach the server. Check the address and your connection", e)
        }
    }

    /** Whether the address and login work. */
    suspend fun check() {
        call("", "PROPFIND", depth = 0, ok = { it == 207 || it in 200..299 }) { _, _ -> }
    }

    /** Makes [folder], which may already be there. */
    override suspend fun folder(folder: String) {
        // 405 is what a server says of a folder that is there already
        call(folder, "MKCOL", ok = { it in 200..299 || it == 405 || it == 301 }) { _, _ -> }
    }

    override suspend fun put(path: String, bytes: ByteArray) {
        call(path, "PUT", bytes) { _, _ -> }
    }

    /** The file's bytes, or null where there is no such file. */
    override suspend fun get(path: String): ByteArray? =
        call(path, "GET", ok = { it in 200..299 || it == 404 }) { code, bytes ->
            if (code == 404) null else bytes
        }

    /** The names of the files in [folder]. */
    override suspend fun list(folder: String): List<String> =
        call(folder, "PROPFIND", depth = 1, ok = { it == 207 || it in 200..299 }) { _, bytes ->
            names(bytes.decodeToString(), folder)
        }
}

private val HREF = Regex("<(?:[A-Za-z0-9]+:)?href>\\s*([^<]*?)\\s*</(?:[A-Za-z0-9]+:)?href>", RegexOption.IGNORE_CASE)

/** The files named in a PROPFIND answer, leaving out the folder itself and any folders in it. */
internal fun names(answer: String, folder: String): List<String> {
    val here = folder.trim('/').substringAfterLast('/')
    return HREF.findAll(answer).map { it.groupValues[1] }
        .filterNot { it.endsWith("/") }
        .map { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8").substringAfterLast('/') }
        .filter { it.isNotEmpty() && it != here }
        .toList()
}
