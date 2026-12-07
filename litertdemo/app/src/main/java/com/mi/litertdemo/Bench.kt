package com.mi.litertdemo

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.*
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile

object Bench {
  private fun batt(a: Activity) = (a.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
  private fun pss() = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024

  private fun diagnoseModelFile(path: String, tag: String) {
    val f = File(path)
    // 1. exists, canRead, length
    try {
      Log.i(tag, "DIAG: exists=${f.exists()} canRead=${f.canRead()} length=${f.length()} bytes")
    } catch (t: Throwable) {
      Log.e(tag, "DIAG step 1", t)
    }
    // 2. First 16 bytes via FileInputStream
    try {
      FileInputStream(f).use { fis ->
        val buf = ByteArray(16)
        val read = fis.read(buf)
        val hex = buf.take(read).joinToString(" ") { "%02X".format(it) }
        Log.i(tag, "DIAG first16: $hex")
      }
    } catch (t: Throwable) {
      Log.e(tag, "DIAG step 2", t)
    }
    // 3. Middle 16 bytes via RandomAccessFile
    try {
      RandomAccessFile(f, "r").use { raf ->
        val len = raf.length()
        if (len >= 16) {
          raf.seek(len / 2)
          val buf = ByteArray(16)
          val read = raf.read(buf)
          val hex = buf.take(read).joinToString(" ") { "%02X".format(it) }
          Log.i(tag, "DIAG mid16: $hex")
        } else {
          Log.i(tag, "DIAG mid16: file too small (${len} bytes)")
        }
      }
    } catch (t: Throwable) {
      Log.e(tag, "DIAG step 3", t)
    }
  }

  @OptIn(ExperimentalApi::class)
  suspend fun run(a: Activity, mode: String) {
    val tag = "BENCH"
    try {
      ExperimentalFlags.enableBenchmark = true
      val path = File(a.getExternalFilesDir(null), "gemma-4-E2B-it.litertlm").path
      val backend = if (mode == "gpu") Backend.GPU() else Backend.CPU()
      Log.i(tag, "START backend=$mode pss=${pss()}MB bat=${batt(a)}C")
      diagnoseModelFile(path, tag)
      val t0 = SystemClock.elapsedRealtime()
      Engine(EngineConfig(modelPath = path, backend = backend)).use { e ->
        e.initialize()
        Log.i(tag, "LOAD backend=$mode ms=${SystemClock.elapsedRealtime() - t0} pss=${pss()}MB bat=${batt(a)}C")
        repeat(3) { i ->
          e.createConversation(ConversationConfig(systemInstruction = Contents.of("Responde en español."))).use { c ->
            val t1 = SystemClock.elapsedRealtime()
            var n = 0
            c.sendMessageAsync("Explica en un párrafo qué es la fotosíntesis.").collect { n++ }
            val ms = SystemClock.elapsedRealtime() - t1
            val b = c.getBenchmarkInfo()
            Log.i(tag, "RUN${i + 1} backend=$mode total_ms=$ms ttft_s=${b.timeToFirstTokenInSecond} prefill_tok=${b.lastPrefillTokenCount} prefill_tps=${b.lastPrefillTokensPerSecond} decode_tok=${b.lastDecodeTokenCount} decode_tps=${b.lastDecodeTokensPerSecond} pss=${pss()}MB bat=${batt(a)}C")
          }
        }
      }
      Log.i(tag, "DONE backend=$mode")
    } catch (t: Throwable) { Log.e(tag, "FAIL backend=$mode $t", t) }
  }
}
