package com.mi.litertdemo

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import android.widget.*
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import com.google.ai.edge.litertlm.tool
import kotlinx.coroutines.*
import java.io.File

class DeviceTools(private val act: Activity, private val onCall: (String) -> Unit) : ToolSet {
  @Tool(description = "Get the current battery temperature of the phone in Celsius.")
  fun get_battery_temperature(): Double {
    val t = act.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
      ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    onCall("get_battery_temperature -> ${t / 10.0}")
    return t / 10.0
  }
  @Tool(description = "Get the sum of a list of numbers.")
  fun sum(@ToolParam(description = "The numbers, could be floating point.") numbers: List<Double>): Double {
    onCall("sum($numbers)")
    return numbers.sum()
  }
}

class MainActivity : Activity() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private lateinit var out: TextView
  private lateinit var gpu: CheckBox
  private var engine: Engine? = null
  private var conv: Conversation? = null

  private fun say(s: String) { Log.i("LITERT", s); runOnUiThread { out.append(s + "\n") } }
  private fun batt(): Double = (registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
  private fun pssMb() = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    intent.getStringExtra("bench")?.let { m -> window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); scope.launch { Bench.run(this@MainActivity, m); runOnUiThread { finish() } }; return }
    val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 360, 24, 120) }
    gpu = CheckBox(this).apply { text = "GPU (si no, CPU)" }
    val load = Button(this).apply { text = "Cargar modelo" }
    val input = EditText(this).apply { hint = "Mensaje" }
    val send = Button(this).apply { text = "Enviar" }
    out = TextView(this)
    root.addView(gpu); root.addView(load); root.addView(input); root.addView(send)
    root.addView(ScrollView(this).apply { addView(out) }, LinearLayout.LayoutParams(-1, 0, 1f))
    setContentView(root); gpu.isChecked = intent.getBooleanExtra("gpu", false); root.post { load.performClick() }

    load.setOnClickListener { scope.launch {
      try {
        val path = File(getExternalFilesDir(null), "gemma-4-E2B-it.litertlm").path
        say("Cargando $path (${if (gpu.isChecked) "GPU" else "CPU"})")
        val t0 = SystemClock.elapsedRealtime()
        val e = Engine(EngineConfig(modelPath = path, backend = if (gpu.isChecked) Backend.GPU() else Backend.CPU()))
        e.initialize()
        conv = e.createConversation(ConversationConfig(
          systemInstruction = Contents.of("You can do function call."),
          tools = listOf(tool(DeviceTools(this@MainActivity) { say("[TOOL EJECUTADA] $it") }))))
        engine = e
        say("OK carga ${SystemClock.elapsedRealtime() - t0} ms | PSS ${pssMb()} MB | bat ${batt()} C")
      } catch (t: Throwable) { say("ERROR carga: $t"); Log.e("LITERT", "load", t) }
    } }

    send.setOnClickListener { scope.launch {
      val c = conv ?: return@launch say("Primero cargá el modelo")
      try {
        val t0 = SystemClock.elapsedRealtime(); var first = -1L; var n = 0
        val sb = StringBuilder()
        c.sendMessageAsync(input.text.toString()).collect {
          if (first < 0) first = SystemClock.elapsedRealtime() - t0
          n++; sb.append(it.toString())
        }
        val tot = SystemClock.elapsedRealtime() - t0
        say("MODELO: $sb")
        say("1er chunk ${first} ms | total $tot ms | $n chunks | PSS ${pssMb()} MB | bat ${batt()} C")
      } catch (t: Throwable) { say("ERROR chat: $t"); Log.e("LITERT", "chat", t) }
    } }
  }
}
