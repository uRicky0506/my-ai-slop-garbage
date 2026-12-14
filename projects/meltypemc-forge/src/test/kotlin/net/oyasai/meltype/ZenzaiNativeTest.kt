package net.oyasai.meltype

import net.oyasai.meltype.conversion.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.nio.file.Path
import java.util.concurrent.TimeUnit

@EnabledIfEnvironmentVariable(named = "MELTYPE_ZENZAI_TEST_ROOT", matches = ".+")
class ZenzaiNativeTest {
    @Test fun managedServers() {
        val root = Path.of(System.getenv("MELTYPE_ZENZAI_TEST_ROOT"))
        for (model in listOf(ZenzaiModel.V35)) {
            val options = ZenzaiOptions(enabled = true, model = model, backend = ZenzaiDevice.VULKAN)
            val runtime = ZenzaiRuntime(options, root)
            runtime.converter.use { converter ->
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(35)
                while (runtime.state in setOf(ZenzaiState.LOADING, ZenzaiState.RESTARTING) && System.nanoTime() < deadline) {
                    Thread.sleep(20)
                }
                assertEquals(ZenzaiState.READY, runtime.state, runtime.detail)
                assertTrue(runtime.detail.contains(if (model == ZenzaiModel.V35) "CPU" else "Vulkan"), runtime.detail)
                for ((context, expected) in listOf("食事に使う" to "箸", "川に架かる" to "橋")) {
                    assertEquals(listOf(expected), converter.convertAsync(ConversionRequest("はし", context)).get(2, TimeUnit.SECONDS))
                }
            }
            assertEquals(ZenzaiState.DISABLED, runtime.state)
        }
    }
}
