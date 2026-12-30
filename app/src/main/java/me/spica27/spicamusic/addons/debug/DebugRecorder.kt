package me.spica27.spicamusic.addons.debug

import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import java.io.File
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.animation.ScreenAnimKey
import me.spica27.spicamusic.addons.animation.TabsBlurKey
import me.spica27.spicamusic.addons.animation.TabsOnKey
import me.spica27.spicamusic.addons.animation.TabsStyleKey
import me.spica27.spicamusic.addons.animation.TabsTimeKey
import me.spica27.spicamusic.addons.animation.TabsZoomKey
import me.spica27.spicamusic.addons.audio.AudioAddon
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.addons.core.AddonRegistry
import me.spica27.spicamusic.addons.icons.IconsAddon
import me.spica27.spicamusic.addons.library.AlbumOpt
import me.spica27.spicamusic.addons.library.ArtistOpt
import me.spica27.spicamusic.addons.library.SongsOpt
import me.spica27.spicamusic.addons.mainscreen.BottomBarAddon
import me.spica27.spicamusic.addons.mainscreen.HazeBarsAddon
import me.spica27.spicamusic.addons.mainscreen.MainScreenUiAddon
import me.spica27.spicamusic.addons.thumbnails.ThumbnailsAddon
import me.spica27.spicamusic.addons.topbar.TopBarAddon
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import timber.log.Timber

/** The other parts of a frame's time, to show where a slow frame waits. */
private val stageMetrics =
    listOf(
        "delay" to FrameMetrics.UNKNOWN_DELAY_DURATION,
        "input" to FrameMetrics.INPUT_HANDLING_DURATION,
        "anim" to FrameMetrics.ANIMATION_DURATION,
        "sync" to FrameMetrics.SYNC_DURATION,
        "command" to FrameMetrics.COMMAND_ISSUE_DURATION,
        "swap" to FrameMetrics.SWAP_BUFFERS_DURATION,
    )

private fun stageText(
    values: LongArray,
    frames: Int,
): String =
    stageMetrics.indices.joinToString(" ") {
        String.format(Locale.US, "%s=%.1f", stageMetrics[it].first, values[it] / 1_000_000.0 / frames)
    }

/** Per second numbers of the frames drawn by the window. */
private class FrameSnapshot(
    val count: Int,
    val slow: Int,
    val totalSum: Long,
    val totalMax: Long,
    val layoutSum: Long,
    val layoutMax: Long,
    val drawSum: Long,
    val drawMax: Long,
    val gpuSum: Long,
    val gpuMax: Long,
    val gpuCount: Int,
)

private class FrameAgg {
    private val lock = Any()
    private var count = 0
    private var slow = 0
    private var totalSum = 0L
    private var totalMax = 0L
    private var layoutSum = 0L
    private var layoutMax = 0L
    private var drawSum = 0L
    private var drawMax = 0L
    private var gpuSum = 0L
    private var gpuMax = 0L
    private var gpuCount = 0
    private val stageSums = LongArray(stageMetrics.size)

    /** Sums of [stageMetrics] since the last call. */
    fun takeStages(): LongArray =
        synchronized(lock) {
            val out = stageSums.copyOf()
            stageSums.fill(0L)
            out
        }

    fun addStages(values: LongArray) =
        synchronized(lock) {
            for (i in values.indices) stageSums[i] += values[i]
        }

    var allFrames = 0
        private set
    var allSlow = 0
        private set
    var allWorst = 0L
        private set
    var jankLines = 0

    fun reset() =
        synchronized(lock) {
            count = 0; slow = 0; totalSum = 0; totalMax = 0; layoutSum = 0; layoutMax = 0
            drawSum = 0; drawMax = 0; gpuSum = 0; gpuMax = 0; gpuCount = 0
            allFrames = 0; allSlow = 0; allWorst = 0; jankLines = 0
            stageSums.fill(0L)
            Unit
        }

    fun add(
        total: Long,
        layout: Long,
        draw: Long,
        gpu: Long,
        budget: Long,
    ) = synchronized(lock) {
        count++
        allFrames++
        totalSum += total
        if (total > totalMax) totalMax = total
        if (total > allWorst) allWorst = total
        if (total > budget) {
            slow++
            allSlow++
        }
        layoutSum += layout
        if (layout > layoutMax) layoutMax = layout
        drawSum += draw
        if (draw > drawMax) drawMax = draw
        if (gpu >= 0) {
            gpuSum += gpu
            gpuCount++
            if (gpu > gpuMax) gpuMax = gpu
        }
        Unit
    }

    fun take(): FrameSnapshot =
        synchronized(lock) {
            val s = FrameSnapshot(count, slow, totalSum, totalMax, layoutSum, layoutMax, drawSum, drawMax, gpuSum, gpuMax, gpuCount)
            count = 0; slow = 0; totalSum = 0; totalMax = 0; layoutSum = 0; layoutMax = 0
            drawSum = 0; drawMax = 0; gpuSum = 0; gpuMax = 0; gpuCount = 0
            s
        }
}

/** Sends the app's own Timber logs (info and above, and every error) into the recording. */
private class DebugTree : Timber.Tree() {
    override fun log(
        priority: Int,
        tag: String?,
        message: String,
        t: Throwable?,
    ) {
        if (priority < Log.INFO && t == null) return
        val letter = "VDIWEA"[(priority - 2).coerceIn(0, 5)]
        val extra = if (t != null) "\n" + Log.getStackTraceString(t) else ""
        DebugLog.event("app", "$letter/${tag ?: "-"}: $message$extra")
    }
}

/**
 * Starts and stops a recording. While it runs it samples CPU (whole app and its busiest
 * threads), memory and GPU every second, takes the frame timing of the window (including GPU
 * time on Android 12+), and collects the lines the app code sends to [DebugLog].
 */
object DebugRecorder {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val recordingState = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = recordingState.asStateFlow()

    @Volatile
    var startedAt = 0L
        private set

    @Volatile
    private var startedWall = 0L

    @Volatile
    private var budgetNs = 16_666_667L

    // The platform can report one frame twice; the same frame has the same vsync time.
    @Volatile
    private var lastVsync = -1L

    private val stopping = AtomicBoolean(false)
    private var job: Job? = null
    private var window: Window? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private val frameThread: HandlerThread by lazy { HandlerThread("debug-frames").also { it.start() } }
    private var tree: Timber.Tree? = null
    private var crashHandler: Thread.UncaughtExceptionHandler? = null
    private var previousHandler: Thread.UncaughtExceptionHandler? = null
    private val agg = FrameAgg()

    fun startAsync(
        context: Context,
        window: Window?,
        prefs: PreferencesManager,
    ) {
        if (recordingState.value) return
        val app = context.applicationContext
        scope.launch {
            val header =
                try {
                    buildHeader(app, window, prefs)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "SPICaMusic debug recording (header failed: $e)\n"
                }
            withContext(Dispatchers.Main) {
                if (recordingState.value) return@withContext
                stopping.set(false)
                agg.reset()
                lastVsync = -1L
                startedAt = SystemClock.elapsedRealtime()
                startedWall = System.currentTimeMillis()
                DebugLog.begin(header)
                recordingState.value = true
                attachFrames(window)
                tree = DebugTree().also { Timber.plant(it) }
                hookCrash(app)
                job = scope.launch { sampleLoop(app) }
            }
        }
    }

    /** Stops, saves the file and calls [onDone] on the main thread with the file name (or null). */
    fun stopAsync(
        context: Context,
        onDone: (String?) -> Unit,
    ) {
        if (!recordingState.value) {
            onDone(null)
            return
        }
        if (!stopping.compareAndSet(false, true)) return
        val app = context.applicationContext
        scope.launch {
            withContext(Dispatchers.Main) { detach() }
            val name = withContext(Dispatchers.IO) { saveFile(app, crash = false) }
            withContext(Dispatchers.Main) { onDone(name) }
        }
    }

    private fun detach() {
        recordingState.value = false
        job?.cancel()
        job = null
        val w = window
        val l = listener
        if (w != null && l != null) {
            try {
                w.removeOnFrameMetricsAvailableListener(l)
            } catch (ignored: Exception) {
            }
        }
        window = null
        listener = null
        tree?.let { Timber.uproot(it) }
        tree = null
        val h = crashHandler
        if (h != null && Thread.getDefaultUncaughtExceptionHandler() === h) {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        }
        crashHandler = null
    }

    private fun hookCrash(app: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        previousHandler = prev
        val handler =
            Thread.UncaughtExceptionHandler { thread, error ->
                try {
                    DebugLog.event("CRASH", "thread=${thread.name}\n" + Log.getStackTraceString(error))
                    saveFile(app, crash = true)
                } catch (ignored: Throwable) {
                }
                prev?.uncaughtException(thread, error)
            }
        crashHandler = handler
        Thread.setDefaultUncaughtExceptionHandler(handler)
    }

    private fun attachFrames(win: Window?) {
        if (win == null) {
            DebugLog.event("frames", "no window: frame and GPU timing are not available")
            return
        }
        try {
            val hz = win.decorView.display?.refreshRate ?: 60f
            budgetNs = (1_000_000_000.0 / hz).toLong()
            val l =
                Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
                    onFrame(metrics, dropped)
                }
            win.addOnFrameMetricsAvailableListener(l, Handler(frameThread.looper))
            window = win
            listener = l
        } catch (e: Exception) {
            DebugLog.event("frames", "could not attach the frame listener: $e")
        }
    }

    private fun onFrame(
        metrics: FrameMetrics,
        dropped: Int,
    ) {
        val vsync = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        if (vsync == lastVsync) return
        lastVsync = vsync
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val layout = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION)
        val draw = metrics.getMetric(FrameMetrics.DRAW_DURATION)
        val gpu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) metrics.getMetric(FrameMetrics.GPU_DURATION) else -1L
        val budget = budgetNs
        agg.add(total, layout, draw, gpu, budget)
        val stages = LongArray(stageMetrics.size) { metrics.getMetric(stageMetrics[it].second) }
        agg.addStages(stages)
        if (total > budget * 2 && agg.jankLines < 300) {
            agg.jankLines++
            DebugLog.event(
                "jank",
                "frame ${ms(total)}ms (budget ${ms(budget)}) layout=${ms(layout)} draw=${ms(draw)}" +
                    (if (gpu >= 0) " gpu=${ms(gpu)}" else "") + " " + stageText(stages, 1) + " dropped=$dropped",
            )
        }
    }

    private fun ms(ns: Long): String = String.format(Locale.US, "%.1f", ns / 1_000_000.0)

    private fun readThreads(): Map<Int, Pair<String, Long>> {
        val out = HashMap<Int, Pair<String, Long>>()
        val dirs = File("/proc/self/task").listFiles() ?: return out
        for (dir in dirs) {
            try {
                val tid = dir.name.toIntOrNull() ?: continue
                val text = File(dir, "stat").readText()
                val open = text.indexOf('(')
                val close = text.lastIndexOf(')')
                if (open < 0 || close < open) continue
                val name = text.substring(open + 1, close)
                val rest = text.substring(close + 2).split(' ')
                val ticks = (rest[11].toLongOrNull() ?: 0L) + (rest[12].toLongOrNull() ?: 0L)
                out[tid] = name to ticks
            } catch (ignored: Exception) {
            }
        }
        return out
    }

    /** GPU files that may be readable on this phone (most are blocked on Android 10 and later). */
    private fun gpuFiles(): List<Pair<String, File>> {
        val list = ArrayList<Pair<String, File>>()
        fun add(
            label: String,
            path: String,
        ) {
            list.add(label to File(path))
        }
        add("gpu_busy", "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")
        add("gpu_clk", "/sys/class/kgsl/kgsl-3d0/gpuclk")
        add("gpu_freq", "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")
        add("gpu_load", "/sys/class/kgsl/kgsl-3d0/devfreq/gpu_load")
        add("gpu_busy", "/sys/kernel/gpu/gpu_busy")
        add("gpu_clk", "/sys/kernel/gpu/gpu_clock")
        File("/sys/devices/platform").listFiles()?.filter { it.name.contains("mali") }?.forEach {
            add("mali_util", File(it, "utilization").path)
            add("mali_freq", File(it, "cur_freq").path)
        }
        File("/sys/class/devfreq").listFiles()?.filter { it.name.contains("mali") || it.name.contains("gpu") }?.forEach {
            add("gpu_freq", File(it, "cur_freq").path)
            add("gpu_load", File(it, "load").path)
        }
        return list.filter {
            try {
                it.second.readText().isNotBlank()
            } catch (ignored: Exception) {
                false
            }
        }
    }

    private suspend fun sampleLoop(ctx: Context) {
        val hz = (try { Os.sysconf(OsConstants._SC_CLK_TCK) } catch (e: Throwable) { 100L }).let { if (it <= 0L) 100L else it }
        val power = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val gpu = gpuFiles()
        if (gpu.isEmpty()) {
            DebugLog.event("gpu", "GPU load files are not readable on this phone (normal on Android 10+). GPU time per frame is used instead (Android 12+).")
        } else {
            DebugLog.event("gpu", "readable GPU files: " + gpu.joinToString { it.second.path })
        }
        var lastWall = SystemClock.elapsedRealtime()
        var lastCpu = android.os.Process.getElapsedCpuTime()
        var lastThreads = readThreads()
        while (true) {
            delay(1000)
            try {
                val wall = SystemClock.elapsedRealtime()
                val cpu = android.os.Process.getElapsedCpuTime()
                val dWall = (wall - lastWall).coerceAtLeast(1L)
                val cpuPct = (cpu - lastCpu) * 100L / dWall
                val threads = readThreads()
                val top =
                    threads
                        .map { (tid, pair) ->
                            val before = lastThreads[tid]?.second ?: pair.second
                            val deltaMs = (pair.second - before) * 1000L / hz
                            pair.first to deltaMs * 100L / dWall
                        }.filter { it.second >= 2L }
                        .sortedByDescending { it.second }
                        .take(4)
                        .joinToString(", ") { "${it.first} ${it.second}%" }
                lastWall = wall
                lastCpu = cpu
                lastThreads = threads

                val rt = Runtime.getRuntime()
                val javaMb = (rt.totalMemory() - rt.freeMemory()) / 1_048_576L
                val nativeMb = Debug.getNativeHeapAllocatedSize() / 1_048_576L
                val f = agg.take()
                val stages = agg.takeStages()
                val line = StringBuilder()
                line.append("cpu=").append(cpuPct).append('%')
                if (power != null) line.append(" thermal=").append(power.currentThermalStatus)
                if (top.isNotEmpty()) line.append(" [").append(top).append(']')
                line.append(" heap=").append(javaMb).append("MB native=").append(nativeMb).append("MB")
                if (f.count > 0) {
                    line.append(" | frames=").append(f.count).append(" slow=").append(f.slow)
                    line.append(" avg=").append(ms(f.totalSum / f.count)).append("ms max=").append(ms(f.totalMax)).append("ms")
                    line.append(" layout avg=").append(ms(f.layoutSum / f.count)).append(" max=").append(ms(f.layoutMax))
                    line.append(" draw avg=").append(ms(f.drawSum / f.count)).append(" max=").append(ms(f.drawMax))
                    if (f.gpuCount > 0) {
                        line.append(" gpu avg=").append(ms(f.gpuSum / f.gpuCount)).append(" max=").append(ms(f.gpuMax))
                    }
                    line.append(" | stages avg ").append(stageText(stages, f.count))
                } else {
                    line.append(" | frames=0")
                }
                val cards = DebugCards.summary()
                if (cards.isNotEmpty()) line.append(" | cards ").append(cards)
                if (gpu.isNotEmpty()) {
                    val values =
                        gpu.joinToString(" ") {
                            val v = try { it.second.readText().trim().take(24) } catch (e: Exception) { "?" }
                            "${it.first}=$v"
                        }
                    line.append(" | ").append(values)
                }
                DebugLog.event("perf", line.toString())
                val counts = DebugLog.drainCounts()
                if (counts.isNotEmpty()) DebugLog.event("count", counts)
                if (power != null) DebugLog.state("thermal", power.currentThermalStatus.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DebugLog.event("perf", "sample failed: $e")
            }
        }
    }

    private suspend fun buildHeader(
        ctx: Context,
        window: Window?,
        prefs: PreferencesManager,
    ): String =
        withContext(Dispatchers.IO) {
            val h = StringBuilder()
            h.appendLine("SPICaMusic debug recording")
            h.appendLine("started: ${Date()}")
            h.appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), hardware ${Build.HARDWARE}")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) h.appendLine("soc: ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
            h.appendLine("android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            try {
                @Suppress("DEPRECATION")
                val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                h.appendLine("app: ${ctx.packageName} ${info.versionName}")
            } catch (ignored: Exception) {
            }
            h.appendLine("cpu cores: ${Runtime.getRuntime().availableProcessors()}, max heap: ${Runtime.getRuntime().maxMemory() / 1_048_576L}MB")
            h.appendLine("refresh rate: ${window?.decorView?.display?.refreshRate ?: "unknown"} Hz")
            val manager = AddonManager(AddonPreferences(prefs))
            h.appendLine("add-ons master: ${manager.masterEnabled.first()}")
            val addons =
                AddonRegistry.all +
                    listOf<Addon>(
                        MainScreenUiAddon, TopBarAddon, ThumbnailsAddon, IconsAddon,
                        HazeBarsAddon, BottomBarAddon, DebugAddon,
                        me.spica27.spicamusic.addons.amll.AmllLyricsAddon,
                    ) + AudioAddon.entries
            h.appendLine("add-on switches: " + addons.map { "${it.id}=${manager.addonSwitch(it).first()}" }.joinToString(", "))
            val keys =
                listOf(
                    "tabs_anim_on" to TabsOnKey, "tabs_anim_style" to TabsStyleKey, "tabs_anim_blur" to TabsBlurKey,
                    "tabs_anim_time" to TabsTimeKey, "tabs_anim_zoom" to TabsZoomKey, "screen_anim_on" to ScreenAnimKey,
                )
            h.appendLine("animation settings: " + keys.map { "${it.first}=${prefs.getFloat(it.second, -1f).first()}" }.joinToString(", "))
            h.appendLine("songs view: " + SongsOpt.entries.map { "${it.name}=${prefs.getFloat(it.key, it.default).first()}" }.joinToString(", "))
            h.appendLine("albums view: " + AlbumOpt.entries.map { "${it.name}=${prefs.getFloat(it.key, it.default).first()}" }.joinToString(", "))
            h.appendLine("artists view: " + ArtistOpt.entries.map { "${it.name}=${prefs.getFloat(it.key, it.default).first()}" }.joinToString(", "))
            h.appendLine("lines: +<ms since start> [tag] text. perf = every second. cpu is percent of ONE core (can pass 100).")
            h.toString()
        }

    private fun readLogcat(): String {
        return try {
            val since = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date(startedWall))
            val process =
                ProcessBuilder(
                    "logcat", "-d", "-v", "threadtime", "--pid=${android.os.Process.myPid()}",
                    "-T", since, "Choreographer:I", "*:W",
                ).redirectErrorStream(true).start()
            val lines = Collections.synchronizedList(ArrayList<String>())
            val reader =
                Thread {
                    try {
                        process.inputStream.bufferedReader().useLines { seq ->
                            seq.forEach { if (lines.size < 20000) lines.add(it) }
                        }
                    } catch (ignored: Exception) {
                    }
                }
            reader.start()
            reader.join(4000)
            process.destroy()
            val copy = synchronized(lines) { ArrayList(lines) }
            if (copy.isEmpty()) "(no logcat lines)" else copy.takeLast(400).joinToString("\n")
        } catch (e: Exception) {
            "(logcat not available: $e)"
        }
    }

    private fun saveFile(
        app: Context,
        crash: Boolean,
    ): String? {
        val seconds = (SystemClock.elapsedRealtime() - startedAt) / 1000
        val footer =
            buildString {
                appendLine()
                appendLine("===== summary =====")
                appendLine("duration: ${seconds}s" + if (crash) " (ended by a crash)" else "")
                appendLine("frames: ${agg.allFrames}, slow frames: ${agg.allSlow}, worst frame: ${ms(agg.allWorst)}ms")
                if (!crash) {
                    appendLine("===== logcat of this app (warnings, errors, Choreographer) =====")
                    appendLine(readLogcat())
                }
            }
        val text = DebugLog.finish(footer)
        val name = "rec_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + (if (crash) "_crash" else "") + ".txt"
        return try {
            val dir = DebugStore.dir(app)
            dir.mkdirs()
            File(dir, name).writeText(text)
            DebugStore.prune(app)
            name
        } catch (e: Exception) {
            null
        }
    }
}
