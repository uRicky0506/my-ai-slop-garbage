package net.oyasai.meltype.conversion

import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** 子プロセスの起動・監視をバックグラウンドに隔離する。外部サーバーは終了しない。 */
class ZenzaiRuntime(private val options: ZenzaiOptions, private val root: Path) : ZenzaiBackend {
    @Volatile override var state = ZenzaiState.DISABLED
        private set
    @Volatile var detail = ""
        private set
    @Volatile private var closed = false
    @Volatile private var child: Process? = null
    @Volatile private var server: LlamaServerBackend? = null
    val converter = ZenzaiConverter(this, options.timeoutMs,
        if (options.backend == ZenzaiDevice.VULKAN && options.model == ZenzaiModel.V32) 20 else 50)

    init {
        if (options.enabled && options.warmup) start()
    }

    @Synchronized fun start() {
        if (closed || !options.enabled || state != ZenzaiState.DISABLED) return
        state = ZenzaiState.LOADING
        kotlin.concurrent.thread(isDaemon = true, name = "Meltype-Zenzai-start") {
            try {
                if (options.backend == ZenzaiDevice.EXTERNAL_SERVER) {
                    connect(options.port, null, "127.0.0.1", null)
                } else {
                    val model = when (options.model) {
                        ZenzaiModel.AUTO -> if (installed("3.5")) ZenzaiModel.V35 else ZenzaiModel.V32
                        else -> options.model
                    }
                    // 固定版の v3.5 は Vulkan の ENGRAM_GATHER で異常終了する。
                    val vulkan = options.backend == ZenzaiDevice.VULKAN && model == ZenzaiModel.V32
                    if (vulkan) {
                        try {
                            launch(model, true)
                            return@thread
                        } catch (_: Exception) {
                            stop()
                            synchronized(this) {
                                if (closed) return@thread
                                state = ZenzaiState.RESTARTING
                            }
                        }
                    }
                    launch(model, false)
                }
            } catch (e: Exception) {
                stop()
                fail(e.message?.take(48) ?: "起動失敗")
            }
        }
    }

    private fun installed(version: String) =
        Files.isRegularFile(root.resolve("models/zenz-v$version-xsmall-Q8_0.gguf")) &&
            Files.isRegularFile(root.resolve("v$version/llama-server.exe"))

    private fun launch(model: ZenzaiModel, vulkan: Boolean) {
        val folder = when (model) {
            ZenzaiModel.V35 -> "v3.5"
            ZenzaiModel.V32 -> "v3.2"
            else -> "custom"
        }
        val file = if (folder == "custom") "custom.gguf" else "zenz-$folder-xsmall-Q8_0.gguf"
        val weights = root.resolve("models/$file")
        val exe = root.resolve("$folder/llama-server.exe")
        check(Files.isRegularFile(weights)) { "モデルなし ($folder)" }
        check(Files.isRegularFile(exe)) { "サーバーなし ($folder)" }
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val key = UUID.randomUUID().toString()
        val threads = options.threads.toString()
        val args = mutableListOf(exe.toAbsolutePath().toString(), "-m", weights.toAbsolutePath().toString(),
            "--host", "127.0.0.1", "--port", port.toString(), "--no-webui", "--no-slots",
            "-np", "1", "-c", "256", "-t", threads, "-tb", threads, "-ngl", if (vulkan) "999" else "0")
        if (vulkan) args.addAll(listOf("--device", "Vulkan0", "-fa", "off"))
        val builder = ProcessBuilder(args).redirectErrorStream(true)
        if (java.lang.Boolean.getBoolean("meltypemc.zenzai.log")) {
            builder.redirectOutput(root.resolve("server-$port.log").toFile())
        } else {
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD)
        }
        builder.environment()["LLAMA_API_KEY"] = key
        if (closed) return
        val process = builder.start()
        child = process
        if (closed) {
            process.destroyForcibly()
            return
        }
        val device = if (vulkan) "Vulkan" else "CPU " + threads + "T"
        connect(port, key, "$folder $device", process)
        process.onExit().thenAccept {
            if (child === process) fail("サーバー停止")
        }
    }

    private fun connect(port: Int, key: String?, label: String, process: Process?) {
        val client = LlamaServerBackend(port, options.timeoutMs, key)
        server = client
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(options.startTimeoutMs)
        while (!closed && System.nanoTime() < deadline) {
            check(process?.isAlive != false) { "サーバー起動失敗" }
            if (client.healthy()) {
                synchronized(this) {
                    if (!closed) {
                        detail = label
                        state = ZenzaiState.READY
                        return
                    }
                }
            }
            Thread.sleep(100)
        }
        client.close()
        error("起動タイムアウト")
    }

    @Synchronized private fun fail(reason: String) {
        if (!closed) {
            detail = reason
            state = ZenzaiState.ERROR
        }
    }

    override fun generate(prompt: String, maxTokens: Int): CompletableFuture<String?> {
        val client = server ?: return CompletableFuture.completedFuture(null)
        return client.generate(prompt, maxTokens).whenComplete { _, error ->
            if (error is java.net.ConnectException || error?.cause is java.net.ConnectException) fail("接続失敗")
        }
    }

    private fun stop() {
        child?.destroyForcibly()
        child = null
        server?.close()
        server = null
    }

    @Synchronized override fun close() {
        closed = true
        state = ZenzaiState.DISABLED
        stop()
    }
}
