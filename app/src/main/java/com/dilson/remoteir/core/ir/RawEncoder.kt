package com.dilson.remoteir.core.ir

/**
 * Codificador RAW: convierte capturas en microsegundos a un patrón válido para
 * [android.hardware.ConsumerIrManager].
 */
object RawEncoder {

    /**
     * Convierte una cadena "8892 4446 572 ..." en un IntArray.
     * Los elementos alternan marca/espacio y deben ser positivos.
     */
    fun parse(text: String): Result<IntArray> {
        val tokens = text.trim()
            .split(' ', '\n', '\t', ',', ';')
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return Result.failure(IllegalArgumentException("Patrón vacío"))
        val values = IntArray(tokens.size)
        tokens.forEachIndexed { index, token ->
            val value = token.trim().toIntOrNull()
                ?: return Result.failure(IllegalArgumentException("Valor no numérico: $token"))
            if (value <= 0) {
                return Result.failure(IllegalArgumentException("Valor no positivo en posición $index"))
            }
            if (value > MAX_PULSE_US) {
                return Result.failure(IllegalArgumentException("Pulso demasiado largo en posición $index"))
            }
            values[index] = value
        }
        return Result.success(values)
    }

    /** Serializa un patrón a la representación usada por IR Blaster. */
    fun toText(pattern: IntArray): String = pattern.joinToString(" ")

    /**
     * Decodifica una captura NEC en orden MSB-first.
     *
     * El export de IR Blaster del propietario guarda las capturas en este orden:
     * la trama `8e3da57f` decodifica como 807FE817, no como E817FE01.
     * Devuelve null si la captura no contiene 32 bits NEC válidos.
     */
    fun decodeNecMsbFirst(patternText: String): Long? {
        val pattern = parse(patternText).getOrNull() ?: return null
        if (pattern.size < 2 + 32 * 2) return null
        var value = 0L
        var index = 2
        var bits = 0
        while (index + 1 < pattern.size && bits < 32) {
            val mark = pattern[index]
            if (mark !in MIN_MARK_US..MAX_MARK_US) return null
            val space = pattern[index + 1]
            value = (value shl 1) or if (space > ONE_SPACE_THRESHOLD_US) 1L else 0L
            index += 2
            bits++
        }
        return if (bits == 32) value else null
    }

    /**
     * Igual que [decodeNecMsbFirst] pero asumiendo bit menos significativo
     * primero. Permite reconocer capturas de mandos que usan ese orden.
     */
    fun decodeNecLsbFirst(patternText: String): Long? {
        val pattern = parse(patternText).getOrNull() ?: return null
        if (pattern.size < 2 + 32 * 2) return null
        var value = 0L
        var index = 2
        var bits = 0
        while (index + 1 < pattern.size && bits < 32) {
            val mark = pattern[index]
            if (mark !in MIN_MARK_US..MAX_MARK_US) return null
            val space = pattern[index + 1]
            if (space > ONE_SPACE_THRESHOLD_US) {
                value = value or (1L shl bits)
            }
            index += 2
            bits++
        }
        return if (bits == 32) value else null
    }

    private const val MIN_MARK_US = 300
    private const val MAX_MARK_US = 1200
    private const val ONE_SPACE_THRESHOLD_US = 1000

    /** Comprueba que el patrón sea transmisible. */
    fun isValid(pattern: IntArray): Boolean =
        pattern.isNotEmpty() && pattern.all { it > 0 && it <= MAX_PULSE_US }

    /** Máximo pulso aceptado (200 ms) para evitar bloqueos del emisor. */
    const val MAX_PULSE_US = 200_000
}
