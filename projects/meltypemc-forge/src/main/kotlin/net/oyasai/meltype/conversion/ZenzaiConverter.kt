package net.oyasai.meltype.conversion

import java.util.concurrent.CompletableFuture
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.NANOSECONDS

class ZenzaiConverter(
    private val backend: ZenzaiBackend,
    private val timeoutMs: Long = 1000,
    private val debounceMs: Long = 50
) : IConverter, AutoCloseable {
    private val cache = ZenzaiCache()
    private val worker = ScheduledThreadPoolExecutor(1) { task ->
        Thread(task, "Meltype-Zenzai").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
    private var batch: Any? = null
    private val pending = mutableMapOf<CompletableFuture<List<String>>, ScheduledFuture<*>>()

    @Volatile var latencyMs: Long? = null
        private set

    override fun convertAsync(reading: String) = convertAsync(ConversionRequest(reading))

    override fun convertAsync(request: ConversionRequest): CompletableFuture<List<String>> {
        val result = CompletableFuture<List<String>>()
        val prompt = ZenzaiPrompt.build(request.reading, request.before)
        val start = System.nanoTime()
        synchronized(pending) {
            if (batch !== request.batch) {
                cancelPending()
                batch = request.batch
            }
            if (worker.isShutdown || prompt == null || backend.state != ZenzaiState.READY) {
                return CompletableFuture.completedFuture(emptyList())
            }
            val key = request.before.orEmpty().takeLast(128) + '\u0000' + request.reading
            cache[key]?.let { return CompletableFuture.completedFuture(listOf(it)) }
            pending[result] = worker.schedule({
                synchronized(pending) { pending.remove(result) }
                if (result.isDone) return@schedule
                val answer = runCatching {
                    val remaining = timeoutMs - NANOSECONDS.toMillis(System.nanoTime() - start)
                    if (remaining <= 0) return@runCatching null
                    val raw = backend.generate(prompt).orTimeout(remaining, MILLISECONDS).join()
                    ZenzaiOutputValidator.validate(request.reading, raw)
                }.getOrNull()
                latencyMs = NANOSECONDS.toMillis(System.nanoTime() - start)
                if (answer != null) cache[key] = answer
                result.complete(listOfNotNull(answer))
            }, debounceMs, MILLISECONDS)
        }
        return result.completeOnTimeout(emptyList(), timeoutMs, MILLISECONDS)
    }

    private fun cancelPending() {
        pending.forEach { (future, task) ->
            task.cancel(false)
            future.cancel(false)
        }
        pending.clear()
    }

    override fun close() {
        synchronized(pending) {
            cancelPending()
            worker.shutdownNow()
        }
        backend.close()
    }
}
