package net.oyasai.meltype

import net.oyasai.meltype.conversion.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ZenzaiPromptTest {
    @Test fun protocol() {
        assertEquals("\uEE02今日A!\uEE00アシタ1\uEE01", ZenzaiPrompt.build("あした１", "今日Ａ！"))
        assertEquals("\uEE00ハシ\uEE01", ZenzaiPrompt.build("はし", null))
        assertEquals(ZenzaiPrompt.build("はし", null), ZenzaiPrompt.build("はし", "\uEE01"))
        assertNull(ZenzaiPrompt.build("は\uEE01", null))
        assertTrue(ZenzaiPrompt.build("きょう", "文".repeat(150))!!.toByteArray().size < 160)
    }
}

class ZenzaiOutputValidatorTest {
    @Test fun valid() {
        assertEquals("今日は！", ZenzaiOutputValidator.validate("きょうは！", "今日は!"))
        assertEquals("マインクラフト", ZenzaiOutputValidator.validate("まいんくらふと", "マインクラフト"))
    }

    @Test fun invalid() {
        for (s in listOf("", "今日!", "今日です", "今日\n", "今\u0000日", "今\uE000日",
            "今日\uEE01", "今日\uFFFD", "\uD800", "今日明日", "</s>")) {
            assertNull(ZenzaiOutputValidator.validate("きょう", s), s)
        }
        assertNull(ZenzaiOutputValidator.validate("きょう！", "今日"))
        assertNull(ZenzaiOutputValidator.validate("あああああ", "あああああ"))
        assertNull(ZenzaiOutputValidator.validate("はーどうぇ", "ハードウェアウェア"))
    }
}

class LlamaServerBackendTest {
    @Test fun protocolAndFailures() {
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        val responses = listOf("""{"content":"橋","stop_type":"eos"}""".toByteArray(),
            """{"content":"橋","stop_type":"limit"}""".toByteArray(), byteArrayOf(-1))
        val n = java.util.concurrent.atomic.AtomicInteger()
        server.createContext("/completion") { ex ->
            val body = ex.requestBody.readAllBytes().decodeToString()
            val bytes = responses[n.getAndIncrement()]
            ex.sendResponseHeaders(if ("\"top_k\":1" in body && "\"temperature\":0" in body) 200 else 400, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            LlamaServerBackend(server.address.port, 1000).use {
                assertEquals("橋", it.generate("test").join())
                assertNull(it.generate("test").join())
                assertThrows(java.util.concurrent.CompletionException::class.java) { it.generate("test").join() }
            }
        } finally {
            server.stop(0)
        }
    }
}
