package com.mojoxanadu.todolist.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Reads/writes a single file in a GitHub repo via the Contents API.
 * Stores the ciphertext blob; the server never sees the password.
 */
class GithubVaultRepository(
    private val token: String,
    private val owner: String,
    private val repo: String,
    private val path: String = "todo.enc.json",
    private val branch: String = "main",
) {
    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GetResp(val sha: String, val content: String, val encoding: String)

    @Serializable
    private data class PutBody(val message: String, val content: String, val sha: String? = null, val branch: String)

    data class Fetched(val envelopeJson: String?, val sha: String?)

    private fun api(suffix: String = "") =
        "https://api.github.com/repos/$owner/$repo/contents/$path$suffix"

    /** Returns (envelopeJson, sha). envelopeJson is null when the file does not exist yet. */
    suspend fun fetch(): Fetched = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("${api()}?ref=$branch")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            when (resp.code) {
                404 -> Fetched(null, null)
                200 -> {
                    val body = resp.body?.string() ?: throw IOException("empty body")
                    val parsed = json.decodeFromString(GetResp.serializer(), body)
                    // GitHub returns base64 with newlines.
                    val raw = Base64.decode(parsed.content, Base64.DEFAULT)
                    Fetched(String(raw, Charsets.UTF_8), parsed.sha)
                }
                else -> throw IOException("GET failed: ${resp.code} ${resp.message}")
            }
        }
    }

    /** Returns the new sha after writing. */
    suspend fun put(envelopeJson: String, priorSha: String?, message: String = "update"): String =
        withContext(Dispatchers.IO) {
            val b64 = Base64.encodeToString(envelopeJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val body = PutBody(message = message, content = b64, sha = priorSha, branch = branch)
            val req = Request.Builder()
                .url(api())
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .put(
                    json.encodeToString(PutBody.serializer(), body)
                        .toRequestBody("application/json".toMediaType())
                )
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val msg = resp.body?.string().orEmpty()
                    throw IOException("PUT failed: ${resp.code} $msg")
                }
                val text = resp.body?.string() ?: throw IOException("empty body")
                // The response contains a `content.sha` we need for the next write.
                val regex = Regex("\"sha\"\\s*:\\s*\"([0-9a-f]{40})\"")
                regex.find(text)?.groupValues?.getOrNull(1)
                    ?: throw IOException("no sha in response")
            }
        }
}
