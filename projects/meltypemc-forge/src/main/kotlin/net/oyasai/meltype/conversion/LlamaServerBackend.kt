package net.oyasai.meltype.conversion

import com.google.gson.Gson
import com.google.gson.JsonParser
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.ByteBuffer
import java.time.Duration
import java.util.concurrent.CompletableFuture

class LlamaServerBackend(port: Int, private val timeoutMs: Long, private val key: String? = null) : ZenzaiBackend {
    private val endpoint = URI.create("http://127.0.0.1:" + port.also { require(it in 1..65535) })
    private val http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
        .connectTimeout(Duration.ofMillis(timeoutMs)).build()
    private val gson = Gson()

    private fun request(path: String) = HttpRequest.newBuilder(endpoint.resolve(path))
        .timeout(Duration.ofMillis(timeoutMs))
        .apply { if (key != null) header("Authorization", "Bearer $key") }

    fun healthy(): Boolean = runCatching {
        http.send(request("/health").GET().build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200
    }.getOrDefault(false)

    override fun generate(prompt: String, maxTokens: Int): CompletableFuture<String?> {
        val body = gson.toJson(mapOf("prompt" to prompt, "n_predict" to maxTokens, "temperature" to 0,
            "top_k" to 1, "cache_prompt" to true, "parse_special" to true, "stream" to false, "stop" to ZenzaiPrompt.stops))
        val post = request("/completion").header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build()
        return http.sendAsync(post, HttpResponse.BodyHandlers.ofByteArray()).thenApply { response ->
            if (response.statusCode() != 200 || response.body().size > 65536) return@thenApply null
            val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(response.body())).toString()
            val json = JsonParser.parseString(text).asJsonObject
            if (json.get("stop_type")?.asString !in listOf("word", "eos") || json.get("truncated")?.asBoolean == true) null
            else json.get("content")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
        }
    }


}
