package com.dilson.remoteir.core.ir

import android.content.Context
import java.io.File

/**
 * Registro de transmisiones para verificación automatizada en builds de
 * depuración.
 *
 * Algunos fabricantes desactivan `logd`, por lo que `logcat` no sirve para
 * comprobar que un gesto no dispara infrarrojos. Este registro escribe una
 * línea por transmisión en `filesDir/tx_log.txt`, legible con `run-as`.
 *
 * En builds de release no escribe nada.
 */
object IrTxRecorder {

    private var file: File? = null
    private var enabled = false

    fun install(context: Context, debugBuild: Boolean) {
        enabled = debugBuild
        if (!debugBuild) return
        file = File(context.filesDir, "tx_log.txt").apply {
            runCatching {
                if (!exists()) createNewFile()
                writeText("")
            }
        }
    }

    /** Marca de diagnóstico (p. ej. inicio de repetición). */
    fun mark(text: String) {
        if (!enabled) return
        runCatching { file?.appendText("${System.currentTimeMillis()} MARK $text\n") }
    }

    fun record(hex: String, success: Boolean) {
        if (!enabled) return
        runCatching {
            file?.appendText("${System.currentTimeMillis()} $hex $success\n")
        }
    }

    /** Cuenta las transmisiones registradas. Solo para pruebas. */
    fun count(): Int = runCatching {
        file?.takeIf { it.exists() }?.readLines()?.count { it.isNotBlank() } ?: 0
    }.getOrDefault(0)
}
