herepackage com.example.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.model.ChatMessage
import com.example.model.MessageSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed class GeminiResult {
    data class Success(val reply: String) : GeminiResult()
    data class Error(val message: String) : GeminiResult()
}

// Handles requests to Gemini Flash REST API using the user's saved API key
class GeminiService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun generateReply(
        apiKey: String,
        history: List<ChatMessage>,
        userPrompt: String,
    ): GeminiResult = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable()) {
            return@withContext GeminiResult.Error("Internet nahi hai")
        }

        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext GeminiResult.Error("API key galat lagti hai, Settings mein check karein")
        }

        // Send only the last 10 non-error messages as conversation context
        val contextMessages = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(10)

        val contentsArray = JSONArray().apply {
            contextMessages.forEach { msg ->
                val role = if (msg.sender == MessageSender.USER) "user" else "model"
                put(
                    JSONObject().apply {
                        put("role", role)
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", msg.text)),
                        )
                    }
                )
            }
            // Append the current user prompt if not already the final message
            if (contextMessages.lastOrNull()?.sender != MessageSender.USER ||
                contextMessages.lastOrNull()?.text != userPrompt
            ) {
                put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", userPrompt)),
                        )
                    }
                )
            }
        }

        val requestPayload = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", SYSTEM_INSTRUCTION)),
                ),
            )
            put("contents", contentsArray)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 350)
                },
            )
        }

        val url =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent?key=$trimmedKey"

        val request = Request.Builder()
            .url(url)
            .post(requestPayload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                when (response.code) {
                    in 200..299 -> parseSuccessBody(bodyString)
                    429 -> GeminiResult.Error("Limit khatam ho gayi, thodi der baad try karein")
                    400, 401, 403 -> GeminiResult.Error("API key galat lagti hai, Settings mein check karein")
                    else -> {
                        val serverMsg = extractApiErrorMessage(bodyString)
                        if (serverMsg?.contains("API key", ignoreCase = true) == true) {
                            GeminiResult.Error("API key galat lagti hai, Settings mein check karein")
                        } else {
                            // Show the real Google error text so the cause is visible
                            val detail = serverMsg?.let { "\n($it)" }.orEmpty()
                            GeminiResult.Error(
                                "Kuch technical masla aa gaya (${response.code}). Thodi der baad try karein.$detail"
                            )
                        }
                    }
                }
            }
        } catch (_: UnknownHostException) {
            GeminiResult.Error("Internet nahi hai")
        } catch (_: IOException) {
            if (!isNetworkAvailable()) {
                GeminiResult.Error("Internet nahi hai")
            } else {
                GeminiResult.Error("Network connection toot gaya. Dobara try karein.")
            }
        } catch (_: Exception) {
            GeminiResult.Error("Jawab lene mein masla aaya. Dobara try karein.")
        }
    }

    private fun parseSuccessBody(bodyString: String): GeminiResult {
        return try {
            val json = JSONObject(bodyString)
            val candidates = json.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val content = firstCandidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }.trim()

            if (text.isNotEmpty()) {
                GeminiResult.Success(text)
            } else {
                GeminiResult.Error("Jarvis ko jawab nahi mila. Dobara poochein.")
            }
        } catch (_: Exception) {
            GeminiResult.Error("Response samajh nahi aaya. Dobara try karein.")
        }
    }

    private fun extractApiErrorMessage(bodyString: String): String? {
        return try {
            JSONObject(bodyString).optJSONObject("error")?.optString("message")
        } catch (_: Exception) {
            null
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        // Alias that always points to the current Flash model
        private const val MODEL_NAME = "gemini-flash-latest"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val SYSTEM_INSTRUCTION =
            "Tum Pardhan Jarvis ho, ek helpful AI assistant. Roman Urdu / Hinglish mein short, clear aur friendly jawab do. Jawab 2 to 4 sentences mein rakho jab tak user detail na maange. Agar user kuch karne ke liye kahe jo tum browser mein nahi kar sakte, to batao aur alternative suggest karo."
    }
}
