package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Client for the public Cloudflare Worker that proxies presigned DBByte S3 URLs.
 * Mirrors web/dbbyte-config.js and worker-dbbyte/worker.js — no private DBByte keys live here.
 */
object DbbyteStorageClient {
    const val DEFAULT_WORKER_URL = "https://mock4u-dbbyte.vanshsharmaji8126.workers.dev"
    const val MAX_FILE_BYTES = 10L * 1024L * 1024L

    private val allowedMimeTypes = setOf("application/pdf", "image/png", "image/jpeg")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private suspend fun getFirebaseIdToken(): String {
        val user = Firebase.auth.currentUser
            ?: throw IllegalStateException("Login required before accessing cloud files.")
        return user.getIdToken(false).await().token
            ?: throw IllegalStateException("Could not obtain login token.")
    }

    private suspend fun callWorker(path: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val token = getFirebaseIdToken()
            val url = DEFAULT_WORKER_URL.trimEnd('/') + path
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful) {
                    val err = json.optString("error").ifBlank { "Storage server error (${response.code})" }
                    throw IllegalStateException(err)
                }
                json
            }
        }

    suspend fun uploadFile(
        category: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray
    ): Result<String> = try {
        val normalizedType = contentType.lowercase()
        require(normalizedType in allowedMimeTypes) {
            "Only PDF, PNG, JPG and JPEG files are allowed."
        }
        require(bytes.isNotEmpty() && bytes.size.toLong() <= MAX_FILE_BYTES) {
            "File must be under 10 MB."
        }
        val presign = callWorker(
            path = "/presign-upload",
            body = JSONObject()
                .put("category", category)
                .put("fileName", fileName)
                .put("contentType", normalizedType)
                .put("size", bytes.size)
        )
        val uploadUrl = presign.getString("url")
        val objectKey = presign.getString("objectKey")

        withContext(Dispatchers.IO) {
            val putRequest = Request.Builder()
                .url(uploadUrl)
                .addHeader("Content-Type", normalizedType)
                .put(bytes.toRequestBody(normalizedType.toMediaType()))
                .build()
            httpClient.newCall(putRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Upload failed (${resp.code}). Check DBByte bucket CORS.")
                }
            }
        }
        Result.success(objectKey)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getPresignedDownloadUrl(objectKey: String): Result<String> = try {
        require(objectKey.isNotBlank()) { "Missing file key." }
        val resp = callWorker(
            path = "/presign-download",
            body = JSONObject().put("objectKey", objectKey)
        )
        Result.success(resp.getString("url"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteFile(objectKey: String): Result<Unit> = try {
        if (objectKey.isBlank()) return Result.success(Unit)
        callWorker(
            path = "/delete",
            body = JSONObject().put("objectKey", objectKey)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
