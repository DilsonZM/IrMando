package com.dilson.remoteir.ui.icons

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.dilson.remoteir.R
import java.util.concurrent.ConcurrentHashMap

/** Entrada del catálogo Material Symbols. */
data class SymbolEntry(
    val name: String,
    val codepoint: Int,
    val category: SymbolCategory
)

/** Categorías del selector de iconos. */
enum class SymbolCategory(val label: String, val icon: String) {
    ALL("Todos", "apps"),
    MULTIMEDIA("Multimedia", "play_circle"),
    AUDIO("Audio", "graphic_eq"),
    NAVIGATION("Navegación", "explore"),
    DEVICES("Dispositivos", "devices"),
    AUTOMOTIVE("Automóvil", "directions_car"),
    SETTINGS("Configuración", "settings"),
    COMMUNICATION("Comunicación", "call"),
    FILES("Archivos", "folder"),
    SYMBOLS("Símbolos", "star"),
    OTHER("Otros", "category")
}

/** Familia tipográfica de Material Symbols incluida offline. */
val MaterialSymbolsFamily: FontFamily = FontFamily(
    Font(R.font.material_symbols, FontWeight.Normal)
)

/**
 * Catálogo completo de Material Symbols cargado desde el índice de codepoints
 * empaquetado en assets. Funciona completamente offline.
 *
 * Versión del catálogo: Material Symbols (variablefont) — 4304 nombres,
 * 4004 codepoints únicos. Licencia Apache 2.0 empaquetada en assets/licenses.
 */
object SymbolCatalog {

    const val VERSION = "Material Symbols 2024 (4304 nombres)"

    private val cache = ConcurrentHashMap<String, List<SymbolEntry>>()
    private val byName = ConcurrentHashMap<String, Int>()

    fun entries(context: Context): List<SymbolEntry> {
        cache[context.packageName]?.let { return it }
        val loaded = load(context)
        cache[context.packageName] = loaded
        return loaded
    }

    private fun load(context: Context): List<SymbolEntry> {
        val result = ArrayList<SymbolEntry>(4304)
        runCatching {
            context.assets.open("icons/material_symbols_codepoints.txt").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val parts = line.trim().split(' ')
                    if (parts.size >= 2) {
                        val name = parts[0]
                        val code = parts[1].toIntOrNull(16) ?: return@forEach
                        byName[name] = code
                        result.add(SymbolEntry(name, code, categorize(name)))
                    }
                }
            }
        }
        return result.sortedBy { it.name }
    }

    fun codepointOf(context: Context, name: String): Int? {
        if (byName.isEmpty()) entries(context)
        return byName[name]
    }

    /** Búsqueda con soporte de alias en español. */
    fun search(
        context: Context,
        query: String,
        category: SymbolCategory = SymbolCategory.ALL
    ): List<SymbolEntry> {
        val all = entries(context)
        val filtered = if (category == SymbolCategory.ALL) all else all.filter { it.category == category }
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return filtered

        val tokens = buildList {
            addAll(normalized.split(' ', '_').filter { it.isNotBlank() })
            SpanishAliases.expand(normalized).forEach { add(it) }
        }.distinct()

        return filtered.filter { entry ->
            tokens.all { token ->
                entry.name.contains(token) || SpanishAliases.matches(entry.name, token)
            }
        }
    }

    private fun categorize(name: String): SymbolCategory {
        val rules = listOf(
            SymbolCategory.AUTOMOTIVE to listOf(
                "directions_car", "car_", "garage", "local_gas", "ev_station", "route", "map", "navigation", "speed", "tire"
            ),
            SymbolCategory.AUDIO to listOf(
                "volume", "music", "equalizer", "graphic_eq", "headphones", "speaker", "mic", "audiotrack", "album", "queue_music", "radio"
            ),
            SymbolCategory.MULTIMEDIA to listOf(
                "play_", "pause", "stop_", "skip_", "fast_", "rewind", "shuffle", "repeat", "movie", "video", "slow_motion", "replay", "forward", "theaters", "cast"
            ),
            SymbolCategory.NAVIGATION to listOf(
                "arrow", "chevron", "navigate", "keyboard_arrow", "keyboard_return", "home", "menu", "expand_", "first_page", "last_page", "subdirectory", "turn_"
            ),
            SymbolCategory.DEVICES to listOf(
                "phone", "smartphone", "tablet", "computer", "tv", "devices", "bluetooth", "usb", "wifi", "battery", "power", "settings_remote", "cable", "desktop"
            ),
            SymbolCategory.SETTINGS to listOf(
                "settings", "tune", "build", "construction", "admin", "manage", "dashboard", "toggle", "check_box", "edit", "delete", "display"
            ),
            SymbolCategory.COMMUNICATION to listOf(
                "call", "mail", "message", "chat", "contact", "person", "group", "notifications", "forum", "voicemail", "ring_volume"
            ),
            SymbolCategory.FILES to listOf(
                "folder", "file", "save", "upload", "download", "drive", "document", "attach", "cloud", "sd_card"
            ),
            SymbolCategory.SYMBOLS to listOf(
                "check", "add", "remove", "cancel", "star", "favorite", "info", "warning", "help", "lock", "visibility", "search", "refresh", "sync", "done", "close"
            )
        )
        rules.forEach { (category, keywords) ->
            if (keywords.any { name.contains(it) }) return category
        }
        return SymbolCategory.OTHER
    }
}

/** Alias en español para la búsqueda de iconos. */
object SpanishAliases {

    private val map: Map<String, List<String>> = mapOf(
        "volumen" to listOf("volume"),
        "subir" to listOf("up", "add", "plus"),
        "bajar" to listOf("down", "remove", "minus"),
        "encendido" to listOf("power"),
        "apagado" to listOf("power"),
        "silencio" to listOf("mute", "volume_off"),
        "mudo" to listOf("mute", "volume_off"),
        "fuente" to listOf("input", "devices", "source"),
        "entrada" to listOf("input"),
        "inicio" to listOf("home"),
        "casa" to listOf("home"),
        "atras" to listOf("arrow_back", "back"),
        "regresar" to listOf("arrow_back"),
        "adelante" to listOf("arrow_forward"),
        "arriba" to listOf("arrow_up", "keyboard_arrow_up"),
        "abajo" to listOf("arrow_down", "keyboard_arrow_down"),
        "izquierda" to listOf("arrow_left", "keyboard_arrow_left"),
        "derecha" to listOf("arrow_right", "keyboard_arrow_right"),
        "siguiente" to listOf("next", "skip_next"),
        "anterior" to listOf("previous", "skip_previous"),
        "reproducir" to listOf("play"),
        "pausa" to listOf("pause"),
        "detener" to listOf("stop"),
        "parar" to listOf("stop"),
        "avanzar" to listOf("fast_forward"),
        "retroceder" to listOf("fast_rewind"),
        "aleatorio" to listOf("shuffle"),
        "repetir" to listOf("repeat"),
        "ecualizador" to listOf("equalizer", "graphic_eq"),
        "brillo" to listOf("brightness"),
        "sonido" to listOf("volume", "sound"),
        "ajustes" to listOf("settings"),
        "configuracion" to listOf("settings"),
        "menu" to listOf("menu"),
        "lista" to listOf("list", "queue"),
        "carpeta" to listOf("folder"),
        "archivo" to listOf("file"),
        "usb" to listOf("usb"),
        "radio" to listOf("radio"),
        "telefono" to listOf("phone", "call"),
        "llamada" to listOf("call"),
        "colgar" to listOf("call_end"),
        "contestar" to listOf("call"),
        "dvd" to listOf("album", "disc"),
        "video" to listOf("video", "movie"),
        "foto" to listOf("photo", "image"),
        "imagen" to listOf("image"),
        "expulsar" to listOf("eject"),
        "reloj" to listOf("schedule", "timer"),
        "bateria" to listOf("battery"),
        "senal" to listOf("signal"),
        "bluetooth" to listOf("bluetooth"),
        "rueda" to listOf("settings"),
        "estrella" to listOf("star"),
        "favorito" to listOf("favorite", "star"),
        "borrar" to listOf("delete"),
        "editar" to listOf("edit"),
        "buscar" to listOf("search"),
        "cerrar" to listOf("close"),
        "comprobar" to listOf("check"),
        "uno" to listOf("1"),
        "dos" to listOf("2"),
        "tres" to listOf("3")
    )

    fun expand(query: String): List<String> =
        map.entries.filter { query.contains(it.key) }.flatMap { it.value }

    /** Búsqueda inversa: permite que un token español coincida con un nombre inglés. */
    fun matches(name: String, token: String): Boolean {
        val aliases = map[token] ?: return false
        return aliases.any { name.contains(it) }
    }
}

/** Renderiza un icono del catálogo Material Symbols. */
@Composable
fun SymbolIcon(
    name: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    size: TextUnit = 24.sp,
    fallbackText: String? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val codepoint = SymbolCatalog.codepointOf(context, name)
    if (codepoint == null) {
        val text = fallbackText?.takeIf { it.isNotBlank() }
            ?: name.take(1).uppercase().ifBlank { "?" }
        Text(
            text = text,
            modifier = modifier,
            color = color,
            fontSize = size * 0.7f,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    } else {
        Text(
            text = String(Character.toChars(codepoint)),
            modifier = modifier,
            color = color,
            fontSize = size,
            lineHeight = size,
            textAlign = TextAlign.Center,
            fontFamily = MaterialSymbolsFamily
        )
    }
}
