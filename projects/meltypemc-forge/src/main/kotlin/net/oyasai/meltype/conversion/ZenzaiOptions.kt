package net.oyasai.meltype.conversion

import java.util.Properties

enum class ZenzaiModel { AUTO, V32, V35, CUSTOM }
enum class ZenzaiDevice { AUTO, CPU, VULKAN, EXTERNAL_SERVER }

data class ZenzaiOptions(
    val enabled: Boolean = false,
    val model: ZenzaiModel = ZenzaiModel.AUTO,
    val backend: ZenzaiDevice = ZenzaiDevice.AUTO,
    val context: Boolean = true,
    val timeoutMs: Long = 1000,
    val warmup: Boolean = true,
    val threads: Int = 2,
    val port: Int = 8080,
    val startTimeoutMs: Long = 30000
) {
    fun save(p: Properties) {
        p["zenzai.enabled"] = enabled.toString()
        p["zenzai.model"] = model.name
        p["zenzai.backend"] = backend.name
        p["zenzai.context"] = context.toString()
        p["zenzai.timeout_ms"] = timeoutMs.toString()
        p["zenzai.warmup"] = warmup.toString()
        p["zenzai.threads"] = threads.toString()
        p["zenzai.port"] = port.toString()
        p["zenzai.start_timeout_ms"] = startTimeoutMs.toString()
    }

    companion object {
        fun load(p: Properties): ZenzaiOptions {
            fun get(name: String) = p.getProperty("zenzai.$name")
            return ZenzaiOptions(
                enabled = get("enabled").toBoolean(),
                model = ZenzaiModel.entries.find { it.name == get("model") } ?: ZenzaiModel.AUTO,
                backend = ZenzaiDevice.entries.find { it.name == get("backend") } ?: ZenzaiDevice.AUTO,
                context = get("context")?.toBooleanStrictOrNull() ?: true,
                timeoutMs = get("timeout_ms")?.toLongOrNull()?.coerceIn(500, 1000) ?: 1000,
                warmup = get("warmup")?.toBooleanStrictOrNull() ?: true,
                threads = if (get("threads") == "4") 4 else 2,
                port = get("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 8080,
                startTimeoutMs = get("start_timeout_ms")?.toLongOrNull()?.coerceIn(1000, 60000) ?: 30000
            )
        }
    }
}
