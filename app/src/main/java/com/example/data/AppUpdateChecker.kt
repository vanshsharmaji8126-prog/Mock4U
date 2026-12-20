package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val buildNumber: Int,
    val title: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String
)

/**
 * Checks GitHub Releases (latest) for a newer Mock4U APK build so users can
 * update the same installed app in place without uninstalling.
 */
object AppUpdateChecker {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/vanshsharmaji8126-prog/Mock4U/releases/latest"

    private val buildTagRegex = Regex("""(?:release-build|debug-apk-build)-(\d+)""")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdate(
        currentBuildNumber: Int = BuildConfig.VERSION_CODE
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("User-Agent", "Mock4U-Android")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext Result.failure(
                        IllegalStateException("No public release feed found yet. Make sure the GitHub repo is public and has at least one Release.")
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Update check failed (${response.code}). Try again later.")
                    )
                }

                val raw = response.body?.string().orEmpty()
                val json = JSONObject(raw)
                val tag = json.optString("tag_name").trim()
                val remoteBuild = parseBuildNumber(tag)
                    ?: return@withContext Result.success(null)

                if (remoteBuild <= currentBuildNumber) {
                    return@withContext Result.success(null)
                }

                val releasePageUrl = json.optString("html_url").trim()
                val apkUrl = extractApkUrl(json)
                val finalUrl = when {
                    isSafeHttpUrl(apkUrl) -> apkUrl
                    isSafeHttpUrl(releasePageUrl) -> releasePageUrl
                    else -> return@withContext Result.success(null)
                }

                val title = json.optString("name").trim().ifBlank { "Build #$remoteBuild" }
                val notes = json.optString("body").trim().take(280)

                Result.success(
                    AppUpdateInfo(
                        buildNumber = remoteBuild,
                        title = title,
                        releaseNotes = notes,
                        downloadUrl = finalUrl,
                        releasePageUrl = releasePageUrl.ifBlank { finalUrl }
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Unable to check for updates right now.")
            )
        }
    }

    private fun parseBuildNumber(tagName: String): Int? {
        buildTagRegex.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return tagName.trimStart('v', 'V').substringBefore('-').toIntOrNull()
    }

    private fun extractApkUrl(releaseJson: JSONObject): String {
        val assets = releaseJson.optJSONArray("assets") ?: return ""
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name").lowercase()
            val url = asset.optString("browser_download_url").trim()
            if (name.endsWith(".apk") && url.startsWith("https://")) {
                return url
            }
        }
        return ""
    }
}
