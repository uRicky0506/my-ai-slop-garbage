package net.oyasai.meltype

import net.oyasai.meltype.conversion.*
import net.oyasai.meltype.engine.MeltypeSession
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.lwjgl.glfw.GLFW
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

private class FakeZenzaiBackend : ZenzaiBackend {
    val calls = LinkedBlockingQueue<Pair<String, CompletableFuture<String?>>>()
    override fun generate(prompt: String, maxTokens: Int) =
        CompletableFuture<String?>().also { calls.add(prompt to it) }

    fun next() = checkNotNull(calls.poll(2, TimeUnit.SECONDS))
}

class ZenzaiCacheTest {
    @Test fun lru() {
        val cache = ZenzaiCache(2)
        cache["川\u0000はし"] = "橋"
        cache["食\u0000はし"] = "箸"
        assertNull(cache["はし"])
        assertEquals("橋", cache["川\u0000はし"])
        cache["別"] = "別"
        assertNull(cache["食\u0000はし"])
        assertEquals("橋", cache["川\u0000はし"])
    }
}

class ZenzaiIntegrationTest : MeltypeTestBase() {
    private fun convert(session: MeltypeSession, raw: String) {
        for (c in raw) session.onCharTyped(c, "") {}
        session.onKeyPressed(GLFW.GLFW_KEY_SPACE, 0, 0) {}
    }

    @Test fun sessionUpdatesAndIgnoresStaleResult() {
        val fake = FakeZenzaiBackend()
        ZenzaiConverter(fake, debounceMs = 0).use { z ->
            val session = newHybridSession(HybridConverter({ z }, google = EchoConverter()))
            convert(session, "kyou")
            val first = fake.next()
            session.reset()
            convert(session, "ashita")
            val current = session.candidates
            first.second.complete("今日")
            val second = fake.next()
            assertEquals(current, session.candidates)
            second.second.complete("明日")
            await { session.candidates.firstOrNull() == "明日" }
            assertFalse("今日" in session.candidates)
        }
    }

    @Test fun contextAndCache() {
        val fake = FakeZenzaiBackend()
        ZenzaiConverter(fake, debounceMs = 0).use { z ->
            val q = ConversionRequest("はし", "川")
            val future = z.convertAsync(q)
            val call = fake.next()
            assertEquals("\uEE02川\uEE00ハシ\uEE01", call.first)
            call.second.complete("橋")
            assertEquals(listOf("橋"), future.get(2, TimeUnit.SECONDS))
            val start = System.nanoTime()
            repeat(1000) { assertTrue(z.convertAsync(q).isDone) }
            println("cache mean ms = " + (System.nanoTime() - start) / 1e9)
            val other = z.convertAsync(ConversionRequest("はし", "食事"))
            fake.next().second.complete("箸")
            assertEquals(listOf("箸"), other.join())
        }
    }

    @Test fun latestOnlyPreservesSiblings() {
        val fake = FakeZenzaiBackend()
        ZenzaiConverter(fake, debounceMs = 60).use { z ->
            val old = z.convertAsync("き")
            val group = Any()
            val a = z.convertAsync(ConversionRequest("きょう", batch = group))
            val b = z.convertAsync(ConversionRequest("あした", batch = group))
            assertTrue(old.isCancelled)
            fake.next().second.complete("今日")
            fake.next().second.complete("明日")
            assertEquals(listOf("今日"), a.join())
            assertEquals(listOf("明日"), b.join())
        }
    }

    @Test fun fallbackAndTimeout() {
        val fake = FakeZenzaiBackend()
        val google = DelayedConverter()
        ZenzaiConverter(fake, 200, 0).use { z ->
            val offline = HybridConverter({ z }, EchoConverter(), google) { false }
            val invalid = offline.convertAsync("きょう")
            fake.next().second.complete("今日。")
            assertEquals(listOf("漢[きょう]"), invalid.join())
            assertEquals(listOf("漢[きょう]"), offline.convertAsync("きょう").get(1, TimeUnit.SECONDS))
            fake.next()
            assertTrue(google.pending.isEmpty())
            val network = HybridConverter({ z }, EchoConverter(), google) { true }
            val failed = network.convertAsync("きょう")
            fake.next().second.completeExceptionally(IllegalStateException())
            await { google.pending.isNotEmpty() }
            google.pending.single().completeExceptionally(java.io.IOException())
            assertEquals(listOf("漢[きょう]"), failed.join())
            val legacy = HybridConverter({ null }, google = EchoConverter()) { true }
            assertEquals(listOf("漢[きょう]"), legacy.convertAsync("きょう").join())
        }
    }

    @Test fun lifecycle(@TempDir root: Path) {
        ZenzaiRuntime(ZenzaiOptions(), root).use {
            assertEquals(ZenzaiState.DISABLED, it.state)
        }
        val options = ZenzaiOptions(enabled = true, model = ZenzaiModel.V35)
        ZenzaiRuntime(options, root).use {
            await { it.state == ZenzaiState.ERROR }
            assertTrue(it.converter.convertAsync("かみ").join().isEmpty())
        }
        val props = java.util.Properties()
        options.save(props)
        assertEquals(options, ZenzaiOptions.load(props))
    }

    @Test fun serverDeathAndLazyStart(@TempDir root: Path) {
        val loopback = java.net.InetSocketAddress("127.0.0.1", 0)
        val server = com.sun.net.httpserver.HttpServer.create(loopback, 0)
        server.createContext("/health") { ex ->
            ex.sendResponseHeaders(200, -1)
            ex.close()
        }
        server.start()
        val options = ZenzaiOptions(enabled = true, backend = ZenzaiDevice.EXTERNAL_SERVER,
            warmup = false, port = server.address.port, startTimeoutMs = 2000)
        val runtime = ZenzaiRuntime(options, root)
        runtime.converter.use { converter ->
            try {
                assertEquals(ZenzaiState.DISABLED, runtime.state)
                runtime.start()
                await { runtime.state == ZenzaiState.READY }
            } finally {
                server.stop(0)
            }
            val hybrid = HybridConverter({ converter }, EchoConverter()) { false }
            assertEquals(listOf("漢[はし]"), hybrid.convertAsync("はし").get(2, TimeUnit.SECONDS))
            await { runtime.state == ZenzaiState.ERROR }
        }
    }

    @Test fun compoundProtectsEnglish() {
        val fake = FakeZenzaiBackend()
        ZenzaiConverter(fake, debounceMs = 0).use { z ->
            val session = newHybridSession(HybridConverter({ z }))
            convert(session, "diamondwosagasou")
            val call = fake.next()
            assertFalse(call.first.contains("diamond"))
            call.second.complete("を探そう")
            await { session.candidates.any { "diamondを探そう" in it } }
        }
    }

    private fun await(done: () -> Boolean) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (!done() && System.nanoTime() < until) Thread.sleep(5)
        assertTrue(done())
    }
}
