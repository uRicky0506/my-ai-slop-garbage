package net.oyasai.meltype.conversion

import net.oyasai.meltype.config.MeltypeConfig
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture

class HybridConverter(
    private val zenzai: () -> IConverter?,
    private val local: IConverter = LocalDictionaryConverter(),
    private val google: IConverter = GoogleCgiConverter(local),
    private val googleEnabled: () -> Boolean = { MeltypeConfig.useGoogleCgi }
) : IConverter {
    override fun convertAsync(reading: String) = convertAsync(ConversionRequest(reading))

    override fun convertAsync(request: ConversionRequest): CompletableFuture<List<String>> {
        fun fallback(): CompletableFuture<List<String>> {
            if (!googleEnabled()) return local.convertAsync(request.reading)
            return runCatching { google.convertAsync(request.reading) }.getOrElse {
                return local.convertAsync(request.reading)
            }.handle { result, _ -> result.orEmpty() }.thenCompose {
                if (it.isEmpty()) local.convertAsync(request.reading) else CompletableFuture.completedFuture(it)
            }
        }
        val primary = zenzai() ?: return fallback()
        return runCatching { primary.convertAsync(request) }.getOrElse { return fallback() }
            .handle { result, error ->
                when {
                    error is CancellationException -> CompletableFuture.completedFuture(emptyList<String>())
                    result.isNullOrEmpty() -> fallback()
                    else -> CompletableFuture.completedFuture(result)
                }
            }.thenCompose { it }
    }
}
