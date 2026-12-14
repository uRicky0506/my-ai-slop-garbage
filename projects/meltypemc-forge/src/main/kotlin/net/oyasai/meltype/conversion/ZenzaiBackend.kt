package net.oyasai.meltype.conversion

import java.util.concurrent.CompletableFuture

enum class ZenzaiState { DISABLED, LOADING, READY, ERROR, RESTARTING }

interface ZenzaiBackend : AutoCloseable {
    val state: ZenzaiState get() = ZenzaiState.READY
    fun generate(prompt: String, maxTokens: Int = ZenzaiPrompt.MAX_TOKENS): CompletableFuture<String?>
    override fun close() {}
}
