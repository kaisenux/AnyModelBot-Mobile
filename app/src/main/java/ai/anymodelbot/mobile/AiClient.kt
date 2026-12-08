package ai.anymodelbot.mobile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProviderConfig(val provider:String,val baseUrl:String,val model:String,val apiKey:String)
class AiClient {
    private val http=OkHttpClient.Builder().callTimeout(120,TimeUnit.SECONDS).connectTimeout(25,TimeUnit.SECONDS).readTimeout(120,TimeUnit.SECONDS).build()
    suspend fun complete(cfg:ProviderConfig,system:String,history:List<ChatMessage>,input:String):String = withContext(Dispatchers.IO) {
        require(cfg.apiKey.isNotBlank()) { "Add an API key in Settings first." }
        require(cfg.model.isNotBlank()) { "Choose a model in Settings." }
        val msgs=JSONArray()
        (history+ChatMessage("user",input)).forEach { msgs.put(JSONObject().put("role",it.role).put("content",it.content)) }
        val url:String; val body:JSONObject; val req=Request.Builder()
        if(cfg.provider=="Anthropic") {
            val base=cfg.baseUrl.trimEnd('/')
            url=if(base.endsWith("/messages")) base else "$base/messages"
            body=JSONObject().put("model",cfg.model).put("max_tokens",2048).put("system",system).put("messages",msgs)
            req.header("x-api-key",cfg.apiKey).header("anthropic-version","2023-06-01")
        } else if(cfg.provider=="Gemini") {
            val base=cfg.baseUrl.trimEnd('/')
            val modelPath=if(cfg.model.startsWith("models/")) cfg.model else "models/${cfg.model}"
            url="$base/$modelPath:generateContent?key=${java.net.URLEncoder.encode(cfg.apiKey,"UTF-8")}"
            val contents=JSONArray()
            for(i in 0 until msgs.length()) {
                val message=msgs.getJSONObject(i)
                contents.put(JSONObject()
                    .put("role",if(message.optString("role")=="assistant") "model" else "user")
                    .put("parts",JSONArray().put(JSONObject().put("text",message.optString("content")))))
            }
            body=JSONObject()
                .put("systemInstruction",JSONObject().put("parts",JSONArray().put(JSONObject().put("text",system))))
                .put("contents",contents)
                .put("generationConfig",JSONObject().put("temperature",0.7).put("maxOutputTokens",2048))
        } else {
            val base=cfg.baseUrl.trimEnd('/')
            url=if(base.endsWith("/chat/completions")) base else "$base/chat/completions"
            val all=JSONArray().put(JSONObject().put("role","system").put("content",system))
            for(i in 0 until msgs.length()) all.put(msgs.getJSONObject(i))
            body=JSONObject().put("model",cfg.model).put("messages",all).put("temperature",0.7).put("max_tokens",2048)
            req.header("Authorization","Bearer "+cfg.apiKey)
        }
        val request=req.url(url).header("Content-Type","application/json").post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(request).execute().use { response ->
            val text=response.body?.string().orEmpty()
            if(!response.isSuccessful) throw IllegalStateException("Provider HTTP "+response.code+": "+text.take(500))
            val json=JSONObject(text)
            if(cfg.provider=="Anthropic") {
                val content=json.optJSONArray("content") ?: JSONArray()
                (0 until content.length()).mapNotNull { content.optJSONObject(it)?.optString("text") }.joinToString("\n").ifBlank { "Empty provider response." }
            } else if(cfg.provider=="Gemini") {
                val parts=json.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
                (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text") }.joinToString("\n").ifBlank { "Empty provider response." }
            } else json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.takeIf { it.isNotBlank() } ?: "Empty provider response."
        }
    }
}
