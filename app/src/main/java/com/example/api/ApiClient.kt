package com.example.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class StockQuote(
    val symbol: String,
    val price: String,
    val changePercent: String
)

object ApiClient {
    private val client = OkHttpClient()

    suspend fun fetchStockQuote(symbol: String): Result<StockQuote> = withContext(Dispatchers.IO) {
        try {
            val cleanSymbol = symbol.trim().uppercase()
            val url = "https://www.alphavantage.co/query" +
                    "?function=GLOBAL_QUOTE&symbol=$cleanSymbol&apikey=${BuildConfig.ALPHA_VANTAGE_KEY}"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}"))
                }

                val json = JSONObject(body)

                if (json.has("Information")) {
                    return@withContext Result.failure(Exception(json.getString("Information")))
                }

                val quote = json.optJSONObject("Global Quote")
                if (quote == null || quote.length() == 0) {
                    return@withContext Result.failure(
                        Exception("No data for '$cleanSymbol'. (Note: apikey=demo only works for IBM)")
                    )
                }

                Result.success(
                    StockQuote(
                        symbol = quote.optString("01. symbol", cleanSymbol),
                        price = quote.optString("05. price", "N/A"),
                        changePercent = quote.optString("10. change percent", "N/A")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun askChatbot(prompt: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank() || apiKey.contains("PASTE_YOUR")) {
                return@withContext Result.failure(
                    Exception("Add your GEMINI_API_KEY in local.properties and rebuild.")
                )
            }

            val url =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"

            val payload = JSONObject().put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )

            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}: $body"))
                }

                val json = JSONObject(body)
                val reply = json
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                Result.success(reply.trim())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}