package it.timerserie

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

class Field(
    val key: String,
    val label: String,
    val min: Int,
    val max: Int,
    val unit: String,
    val fixed: Boolean
)

class Phase(val type: String, val dur: Int, val idx: Int)

val FIELDS = listOf(
    Field("serie", "Serie", 1, 50, "", true),
    Field("durata", "Durata serie", 1, 3600, " s", false),
    Field("riposo", "Riposo", 0, 3600, " s", false),
    Field("prep", "Preparazione", 0, 120, " s", false),
    Field("avvisi", "Avvisi finali", 0, 10, " s", true),
    Field("fcmin", "FC min", 0, 220, " bpm", false),
    Field("fcmax", "FC max", 0, 220, " bpm", false),
    Field("boost", "Potenza voce", 0, 12, " dB", true)
)

val DEFAULTS: Map<String, Int> = mapOf(
    "serie" to 5,
    "durata" to 40,
    "riposo" to 20,
    "prep" to 10,
    "avvisi" to 5,
    "fcmin" to 100,
    "fcmax" to 150,
    "boost" to 6
)

object Engine {
    lateinit var app: Context

    var cfg by mutableStateOf(DEFAULTS)
    var stepIdx by mutableStateOf(1)
    val STEPS = listOf(1, 5, 10)

    var view by mutableStateOf("cfg")
    var phaseType by mutableStateOf("prep")
    var title by mutableStateOf("")
    var secLeft by mutableStateOf(0)
    var nextText by mutableStateOf("")
    var paused by mutableStateOf(false)
    var finished by mutableStateOf(false)
    var hrText by mutableStateOf("FC --")
    var hrLevel by mutableStateOf(0)

    private var phases: List<Phase> = emptyList()
    private var pi = 0
    private var phaseEnd = 0L
    private var pauseLeft = 0L
    private var lastSec = 0
    private var hrAt = 0L
    private var hrAlertAt = 0L
    private var hrLowAt = 0L
    private var job: Job? = null
    private var wake: PowerManager.WakeLock? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        val sp = app.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val m = HashMap<String, Int>()
        for ((k, d) in DEFAULTS) m[k] = sp.getInt(k, d)
        cfg = m
        // Se l'app era stata chiusa durante un allenamento, rimette a posto il volume.
        if (view != "run") Voice.restoreVolume(app)
    }

    private fun save() {
        val e = app.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit()
        for ((k, v) in cfg) e.putInt(k, v)
        e.apply()
    }

    fun change(f: Field, dir: Int) {
        val st = if (f.fixed) 1 else STEPS[stepIdx]
        val m = HashMap(cfg)
        m[f.key] = ((cfg[f.key] ?: 0) + dir * st).coerceIn(f.min, f.max)
        cfg = m
        save()
    }

    fun nextStep() {
        stepIdx = (stepIdx + 1) % STEPS.size
    }

    fun rowText(f: Field): String {
        val v = cfg[f.key] ?: 0
        if ((f.key == "fcmin" || f.key == "fcmax") && v == 0) return "off"
        return "$v${f.unit}"
    }

    private fun c(k: String): Int = cfg[k] ?: 0

    private fun say(name: String, important: Boolean) {
        Voice.boostDb = c("boost")
        Voice.speak(app, name, important)
    }

    fun startRun() {
        val list = ArrayList<Phase>()
        if (c("prep") > 0) list.add(Phase("prep", c("prep"), 0))
        val n = c("serie")
        for (i in 1..n) {
            list.add(Phase("serie", c("durata"), i))
            if (i < n && c("riposo") > 0) list.add(Phase("riposo", c("riposo"), i))
        }
        phases = list
        save()
        hrAlertAt = 0L
        hrLowAt = 0L
        finished = false
        paused = false
        try {
            val pm = app.getSystemService(PowerManager::class.java)
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "timerserie:run")
            wake?.acquire(4 * 60 * 60 * 1000L)
        } catch (e: Exception) {
        }
        Voice.prepareVolume(app)
        view = "run"
        startPhase(0)
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                tick()
                delay(200)
            }
        }
    }

    private fun nameOf(p: Phase): String = when (p.type) {
        "prep" -> "PREPARATI"
        "riposo" -> "RIPOSO"
        else -> "SERIE ${p.idx}/${c("serie")}"
    }

    private fun startPhase(i: Int) {
        pi = i
        val ph = phases[i]
        val nx = phases.getOrNull(i + 1)
        phaseEnd = System.currentTimeMillis() + ph.dur * 1000L
        lastSec = ph.dur + 1
        phaseType = ph.type
        title = nameOf(ph)
        secLeft = ph.dur
        nextText = if (nx != null) {
            "Dopo: " + (if (nx.type == "riposo") "riposo" else "serie") + " ${nx.dur}s"
        } else {
            "Ultimo blocco"
        }
        when (ph.type) {
            "prep" -> {
                say("preparati", true)
                Vib.tick(app)
            }
            "serie" -> {
                if (c("serie") <= 1 || ph.idx != c("serie")) {
                    say(if (ph.idx <= 20) "serie_${ph.idx}" else "via", true)
                } else {
                    say("ultima", true)
                }
                Vib.start(app)
            }
            else -> {
                say("riposo", true)
                Vib.rest(app)
            }
        }
    }

    private fun finishRun() {
        finished = true
        job?.cancel()
        job = null
        title = "COMPLETATO"
        secLeft = 0
        nextText = ""
        say("fine", true)
        Vib.end(app)
        releaseWake()
    }

    fun togglePause() {
        if (finished) {
            stopRun()
        } else if (!paused) {
            paused = true
            pauseLeft = phaseEnd - System.currentTimeMillis()
        } else {
            paused = false
            phaseEnd = System.currentTimeMillis() + pauseLeft
        }
    }

    fun stopRun() {
        job?.cancel()
        job = null
        Voice.stop(app)
        Voice.restoreVolume(app)
        Vib.stop()
        releaseWake()
        view = "cfg"
        finished = false
        paused = false
    }

    private fun releaseWake() {
        try {
            if (wake?.isHeld == true) wake?.release()
        } catch (e: Exception) {
        }
        wake = null
    }

    private fun hrUpdate() {
        val fcmin = c("fcmin")
        val fcmax = c("fcmax")
        val live = Hr.live()
        val v = Hr.value
        hrText = if (live) "FC $v" else if (v > 0) "FC ~$v" else "FC --"
        hrLevel = 0
        if (live) {
            if (fcmax > 0 && v >= fcmax) hrLevel = 2
            else if (fcmax > 0 && v >= fcmax - 10) hrLevel = 1
            else if (fcmin > 0 && v < fcmin) hrLevel = 3
        }
        if (view == "run" && live && !paused && !finished) {
            val now = System.currentTimeMillis()
            if (fcmax > 0 && v >= fcmax) {
                if (now - hrAlertAt > 8000) {
                    hrAlertAt = now
                    Vib.start(app)
                }
            } else if (fcmin > 0 && v < fcmin) {
                val ph = phases.getOrNull(pi)
                val elapsed = if (ph != null) ph.dur * 1000L - (phaseEnd - now) else 0L
                if (ph != null && ph.type == "serie" && elapsed > 10000 && now - hrLowAt > 20000) {
                    hrLowAt = now
                    Vib.low(app)
                }
            }
        }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        if (!finished && now - hrAt > 1000) {
            hrAt = now
            hrUpdate()
        }
        if (paused || finished) return
        val left = phaseEnd - now
        if (left <= 0) {
            if (pi + 1 < phases.size) startPhase(pi + 1) else finishRun()
            return
        }
        val sec = ceil(left / 1000.0).toInt()
        if (sec != lastSec) {
            lastSec = sec
            secLeft = sec
            val ph = phases[pi]
            val av = c("avvisi")
            if (av > 0 && sec in 1..av && sec < ph.dur && sec <= 10) {
                say("n$sec", false)
                Vib.tick(app)
            }
        }
    }
}
