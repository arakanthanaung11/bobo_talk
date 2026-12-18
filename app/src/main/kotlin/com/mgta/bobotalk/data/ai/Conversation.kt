package com.mgta.bobotalk.data.ai

import com.mgta.bobotalk.domain.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Conversation provider abstraction.
 *
 * Two implementations:
 * - [LocalConversationProvider]: built-in demo brain, works offline with no
 *   API key. The UI labels it as a local demo; it is NOT a real AI service.
 * - [RemoteConversationProvider]: optional secure backend proxy. The Android
 *   app never contains an AI API key; your backend holds the key and exposes
 *   POST { "messages": [{"role":"user"|"assistant","content":"..."}] }
 *   -> 200 { "reply": "..." }
 */
interface AiConversationRepository {
    val isRemote: Boolean
    suspend fun sendMessage(history: List<ChatMessage>, message: String): Result<String>
    fun clearConversation()
}

class LocalConversationProvider : AiConversationRepository {
    override val isRemote: Boolean = false
    private var userName: String? = null
    private var turnCount = 0

    override fun clearConversation() {
        userName = null
        turnCount = 0
    }

    override suspend fun sendMessage(
        history: List<ChatMessage>,
        message: String
    ): Result<String> {
        turnCount++
        val text = message.trim()
        val lower = text.lowercase()

        Regex("(?i)my name is ([a-zA-Z\\u1000-\\u109F ]{1,30})").find(text)?.let {
            userName = it.groupValues[1].trim().trimEnd('.', '!')
            return Result.success("Nice to meet you, $userName! I'm BOBO. How are you today?")
        }

        val reply = when {
            lower.contains("မင်္ဂလာပါ") || lower.contains("mingalabar") ->
                "မင်္ဂလာပါ! ကျွန်တော် BOBO ပါ။ ဒီနေ့ နေကောင်းလား?"
            lower.contains("နေကောင်းလား") ->
                "နေကောင်းပါတယ်! ကျေးဇူးတင်ပါတယ်။ သင်ရော နေကောင်းလား?"
            lower.contains("ကျေးဇူး") ->
                "ရပါတယ်! နောက်ထပ် ဘာကူညီပေးရမလဲ?"
            lower.contains("နာမည်") ->
                "ကျွန်တော့်နာမည်က BOBO ပါ။ သင့်နာမည်က ဘာလဲ?"
            lower.startsWith("hello") || lower.startsWith("hi") || lower.startsWith("hey") ->
                greeting()
            lower.contains("how are you") ->
                "I'm happy and full of energy! How are you${nameSuffix()}?"
            lower.contains("your name") || lower.contains("who are you") ->
                "I'm BOBO, your talking pet friend! What's your name?"
            lower.contains("joke") ->
                JOKES[turnCount % JOKES.size]
            lower.contains("sing") || lower.contains("song") ->
                "La la la! BOBO loves to sing. Tap Mimic Me and sing, and I'll sing it back in a funny voice!"
            lower.contains("story") ->
                "Once upon a time, a little mint-green creature named BOBO found an orange scarf " +
                    "and learned that listening to friends is the best magic of all. The end!"
            lower.contains("thank") -> "You're very welcome${nameSuffix()}!"
            lower.contains("bye") || lower.contains("goodbye") ->
                "Goodbye${nameSuffix()}! Come back and talk with me again soon!"
            lower.contains("love you") -> "I love you too! You're my favourite human."
            lower.contains("sad") || lower.contains("tired") ->
                "I'm sorry you're feeling that way. Take a deep breath with me... " +
                    "In... and out. I'm here with you."
            lower.contains("happy") || lower.contains("great") || lower.contains("good") ->
                "Yay! That makes my leaf ears wiggle with happiness!"
            lower.contains("what can you do") || lower.contains("help") ->
                "I can repeat your voice in funny pitches, chat with you, speak text you type, " +
                    "and react when you tap me. Try tapping my head or belly!"
            lower.endsWith("?") ->
                "That's a great question! In this local demo I don't know everything yet, " +
                    "but I love chatting. Tell me more about it."
            else -> FALLBACKS[turnCount % FALLBACKS.size]
        }
        return Result.success(reply)
    }

    private fun greeting(): String =
        if (userName != null) "Hello, $userName! Great to see you again!"
        else "Hello! I'm BOBO, your talking pet. What's your name?"

    private fun nameSuffix(): String = userName?.let { ", $it" } ?: ""

    companion object {
        private val JOKES = listOf(
            "Why did the leaf go to school? To turn over a new leaf!",
            "What do you call a mint-green pet with an orange scarf? BOBO, of course!",
            "Why don't skeletons fight each other? They don't have the guts!"
        )
        private val FALLBACKS = listOf(
            "Oh, interesting! Tell me more.",
            "Hee hee! I like talking with you. What else?",
            "Wow! And then what happened?",
            "That sounds fun! Can you teach me something new?"
        )
    }
}

/**
 * Optional remote AI through YOUR backend. No API key is stored in the app;
 * the backend URL is entered by the user in Settings.
 */
class RemoteConversationProvider(private val backendUrl: String) : AiConversationRepository {
    override val isRemote: Boolean = true

    override fun clearConversation() {
        // Stateless: history is sent with each request, nothing stored here.
    }

    override suspend fun sendMessage(
        history: List<ChatMessage>,
        message: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (backendUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "No AI backend URL is configured. Add one in Settings, " +
                        "or turn off remote AI to use the local demo."
                )
            )
        }
        var connection: HttpURLConnection? = null
        try {
            val messages = JSONArray()
            history.takeLast(12).forEach { msg ->
                messages.put(
                    JSONObject()
                        .put("role", if (msg.fromUser) "user" else "assistant")
                        .put("content", msg.text)
                )
            }
            messages.put(JSONObject().put("role", "user").put("content", message))
            val body = JSONObject().put("messages", messages).toString()

            connection = (URL(backendUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val responseText = (if (code in 200..299) connection.inputStream
            else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                .orEmpty()
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("AI backend returned HTTP $code.")
                )
            }
            val reply = JSONObject(responseText).optString("reply").trim()
            if (reply.isEmpty()) {
                Result.failure(IllegalStateException("AI backend returned an empty reply."))
            } else {
                Result.success(reply)
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Could not reach the AI backend. Check the URL and your connection. " +
                        "(${e.message})"
                )
            )
        } finally {
            connection?.disconnect()
        }
    }
}
