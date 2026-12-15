package com.example.network

import com.example.security.ApiCategory
import com.example.security.SecureCredentialStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class NewsArticle(
    val title: String,
    val source: String,
    val category: String,
    val publishedAt: String,
    val articleUrl: String
)

sealed interface NewsResult {
    data class Success(val articles: List<NewsArticle>) : NewsResult
    data class SetupRequired(val message: String) : NewsResult
    data class Error(val message: String) : NewsResult
}

class NewsRepository(
    private val credentialStore: SecureCredentialStore,
    private val client: OkHttpClient = ApiClient.createOkHttpClient()
) {
    suspend fun fetchHeadlines(category: String = "general"): NewsResult = withContext(Dispatchers.IO) {
        val config = credentialStore.getConfig(ApiCategory.NEWS)
        val apiKey = credentialStore.getDecryptedApiKey(ApiCategory.NEWS)

        if (config.endpoint.isBlank() || apiKey.isNullOrBlank()) {
            return@withContext NewsResult.SetupRequired(
                "News API key is not configured. Open API Settings to add your News API key."
            )
        }

        val baseUrl = config.endpoint.toHttpUrlOrNull()
            ?: return@withContext NewsResult.Error("Invalid News API endpoint URL.")

        val isNewsApiOrg = baseUrl.host.contains("newsapi.org", ignoreCase = true)
        val urlBuilder = baseUrl.newBuilder()
            .addQueryParameter("category", category)
            .addQueryParameter("country", config.modelIdentifier.ifBlank { "in" })
        if (isNewsApiOrg) {
            urlBuilder.addQueryParameter("apiKey", apiKey)
        } else {
            // GNews format uses token / apikey
            urlBuilder.addQueryParameter("apikey", apiKey)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = parseErrorMessage(body, "HTTP ${response.code}: ${response.message}")
                    credentialStore.updateConnectionResult(ApiCategory.NEWS, false, errMsg)
                    return@withContext NewsResult.Error(errMsg)
                }

                val json = JSONObject(body)
                val articlesJson = json.optJSONArray("articles")
                    ?: return@withContext NewsResult.Error("Unexpected news response structure.")

                val list = mutableListOf<NewsArticle>()
                for (i in 0 until articlesJson.length()) {
                    val obj = articlesJson.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val url = obj.optString("url").trim()
                    if (title.isBlank() || url.isBlank()) continue
                    val sourceObj = obj.optJSONObject("source")
                    val sourceName = sourceObj?.optString("name")?.takeIf { it.isNotBlank() } ?: "News"
                    val publishedAt = obj.optString("publishedAt", "")
                    list.add(
                        NewsArticle(
                            title = title,
                            source = sourceName,
                            category = category,
                            publishedAt = publishedAt,
                            articleUrl = url
                        )
                    )
                }
                credentialStore.updateConnectionResult(ApiCategory.NEWS, true, null)
                NewsResult.Success(list)
            }
        } catch (e: IOException) {
            val msg = "Network error while fetching news: ${e.localizedMessage ?: "Timeout or offline"}"
            credentialStore.updateConnectionResult(ApiCategory.NEWS, false, msg)
            NewsResult.Error(msg)
        } catch (e: Exception) {
            val msg = "Failed to parse news response: ${e.localizedMessage ?: "Invalid payload"}"
            credentialStore.updateConnectionResult(ApiCategory.NEWS, false, msg)
            NewsResult.Error(msg)
        }
    }

    private fun parseErrorMessage(body: String, fallback: String): String {
        return try {
            val obj = JSONObject(body)
            obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optJSONArray("errors")?.optString(0)?.takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }
}
