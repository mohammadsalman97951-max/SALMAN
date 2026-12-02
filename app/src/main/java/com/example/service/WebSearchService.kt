package com.example.service

import android.net.Uri
import com.example.model.YesminSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WebSourceLink(
    val title: String,
    val url: String,
    val snippet: String
)

data class WebSearchResult(
    val query: String,
    val summary: String,
    val sources: List<WebSourceLink>,
    val isLiveSearchAvailable: Boolean
)

class WebSearchService(
    private val geminiService: GeminiService,
    private val aiService: YesminAIService
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String, settings: YesminSettings): WebSearchResult =
        withContext(Dispatchers.IO) {
            if (!geminiService.isOnline()) {
                return@withContext WebSearchResult(
                    query = query,
                    summary = "Your phone is currently offline. Please turn on Wi-Fi or mobile data for live web search.",
                    sources = emptyList(),
                    isLiveSearchAvailable = false
                )
            }

            val sources = mutableListOf<WebSourceLink>()
            runCatching { fetchDuckDuckGoResults(query, sources) }
            runCatching { fetchWikipediaResults(query, sources) }

            val distinctSources = sources.distinctBy { it.url }.take(6)
            val contextNotes = if (distinctSources.isNotEmpty()) {
                distinctSources.joinToString("\n") { "- ${it.title} (${it.url}): ${it.snippet}" }
            } else {
                "No direct live search snippets returned; rely on verified general knowledge and clearly note if live data may not be current."
            }

            val prompt = """
                User web search query: "$query"
                Live search snippets found:
                $contextNotes
                
                Instructions:
                - Answer clearly in the user's preferred language (${settings.language.displayName}).
                - If the query is about Indian government services, prefer official .gov.in / .nic.in portals and never invent fake URLs.
                - If live snippets are empty or might be outdated, politely clarify that information may not reflect real-time changes.
            """.trimIndent()

            val aiSummary = geminiService.generateSingleReply(
                settings = settings,
                systemPrompt = aiService.buildSystemPrompt(settings, ""),
                prompt = prompt
            )

            WebSearchResult(
                query = query,
                summary = aiSummary,
                sources = distinctSources,
                isLiveSearchAvailable = distinctSources.isNotEmpty()
            )
        }

    private fun fetchDuckDuckGoResults(query: String, out: MutableList<WebSourceLink>) {
        val url = "https://api.duckduckgo.com/?q=${Uri.encode(query)}&format=json&no_html=1&skip_disambig=1"
        val req = Request.Builder().url(url).header("User-Agent", "YesminAI-Android/1.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val json = JSONObject(resp.body?.string().orEmpty())
            val abstractUrl = json.optString("AbstractURL")
            val abstractText = json.optString("AbstractText")
            val heading = json.optString("Heading").ifBlank { query }
            if (abstractUrl.isNotBlank() && abstractText.isNotBlank()) {
                out.add(WebSourceLink(heading, abstractUrl, abstractText.take(220)))
            }
            val related = json.optJSONArray("RelatedTopics") ?: return
            for (i in 0 until minOf(related.length(), 4)) {
                val obj = related.optJSONObject(i) ?: continue
                val firstUrl = obj.optString("FirstURL")
                val text = obj.optString("Text")
                if (firstUrl.isNotBlank() && text.isNotBlank()) {
                    out.add(WebSourceLink(text.take(60), firstUrl, text.take(180)))
                }
            }
        }
    }

    private fun fetchWikipediaResults(query: String, out: MutableList<WebSourceLink>) {
        val url = "https://en.wikipedia.org/w/api.php?action=opensearch&search=${Uri.encode(query)}&limit=3&format=json"
        val req = Request.Builder().url(url).header("User-Agent", "YesminAI-Android/1.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return
            val arr = JSONArray(resp.body?.string().orEmpty())
            if (arr.length() < 4) return
            val titles = arr.optJSONArray(1) ?: return
            val descs = arr.optJSONArray(2) ?: return
            val urls = arr.optJSONArray(3) ?: return
            for (i in 0 until minOf(titles.length(), urls.length())) {
                val title = titles.optString(i)
                val link = urls.optString(i)
                val desc = descs.optString(i)
                if (title.isNotBlank() && link.isNotBlank()) {
                    out.add(WebSourceLink("Wikipedia: $title", link, desc.ifBlank { "Encyclopedia reference" }))
                }
            }
        }
    }
}
