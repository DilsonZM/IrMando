package com.dilson.remoteir.core.ir

/**
 * Utilidades de interpretación de códigos NEC.
 *
 * Mantiene separadas tres representaciones que suelen confundirse:
 *  - La trama hexadecimal de 32 bits mostrada por IR Blaster (0x807F12ED).
 *  - El byte de comando (0x12).
 *  - El valor decimal sin signo (2155815645), que excede Int.MAX_VALUE.
 *
 * Todos los valores se manejan con [Long] para no truncar los 32 bits.
 */
object NecCode {

    /** Cabecera habitual del perfil Soundstream: 0x807F (bytes 0x80, 0x7F). */
    const val DEFAULT_HEADER: Int = 0x807F

    /** Máscara de 32 bits. */
    const val MASK_32: Long = 0xFFFF_FFFFL

    /** Complemento a un byte: comando XOR 0xFF. */
    fun complementByte(command: Int): Int = (command and 0xFF) xor 0xFF

    /** Construye la trama completa a partir de cabecera (16 bits) y comando (8 bits). */
    fun buildFrame(header: Int, command: Int): Long {
        val cmd = command and 0xFF
        return ((header.toLong() and 0xFFFF) shl 16) or
            (cmd.toLong() shl 8) or
            complementByte(cmd).toLong()
    }

    /** Extrae la cabecera (16 bits altos). */
    fun headerOf(value: Long): Int = ((value ushr 16) and 0xFFFF).toInt()

    /** Extrae el byte de comando. */
    fun commandOf(value: Long): Int = ((value ushr 8) and 0xFF).toInt()

    /** Extrae el byte de complemento almacenado en la trama. */
    fun complementOf(value: Long): Int = (value and 0xFF).toInt()

    /**
     * Comprueba si el complemento almacenado corresponde al comando.
     * Devuelve false en tramas cuyo último byte no es ~comando.
     */
    fun hasValidComplement(value: Long): Boolean =
        complementOf(value) == complementByte(commandOf(value))

    /** Formatea como hexadecimal de 8 dígitos en mayúsculas. */
    fun toHex(value: Long): String = String.format("%08X", value and MASK_32)

    /** Formatea un byte como hexadecimal de 2 dígitos. */
    fun byteToHex(value: Int): String = String.format("%02X", value and 0xFF)

    /** Valor decimal sin signo de una trama de 32 bits. */
    fun toUnsignedDecimal(value: Long): Long = value and MASK_32

    /**
     * Interpreta texto libre como trama NEC.
     *
     * Acepta:
     *  - Hexadecimal completo: "807F12ED", "0x807F12ED", "80 7F 12 ED".
     *  - Decimal sin signo: "2155815645".
     *  - Un único byte de comando (2 dígitos hex o 0..255 decimal) usando
     *    la cabecera indicada.
     */
    fun parseFrame(text: String, header: Int = DEFAULT_HEADER): Result<Long> {
        val cleaned = text.trim()
            .replace("0x", "", ignoreCase = true)
            .replace(" ", "")
            .replace(":", "")
            .replace("-", "")
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Código vacío"))

        // Hexadecimal completo de 8 dígitos.
        if (cleaned.length == 8 && cleaned.all { it.isHexDigit() }) {
            val value = cleaned.toLongOrNull(16)
                ?: return Result.failure(IllegalArgumentException("Hexadecimal no válido"))
            return Result.success(value and MASK_32)
        }

        // Byte de comando de dos dígitos: se interpreta en hexadecimal.
        if (cleaned.length == 2 && cleaned.all { it.isHexDigit() }) {
            return Result.success(buildFrame(header, cleaned.toInt(16)))
        }

        // Byte de comando decimal (1 o 3 dígitos).
        if (cleaned.length in 1..3 && cleaned.all { it.isDigit() }) {
            val numeric = cleaned.toLongOrNull()
            if (numeric != null && numeric in 0..255) {
                return Result.success(buildFrame(header, numeric.toInt()))
            }
        }

        // Decimal sin signo de 32 bits.
        val decimal = cleaned.toLongOrNull()
        if (decimal != null && decimal in 0..MASK_32) {
            return Result.success(decimal)
        }

        return Result.failure(IllegalArgumentException("Código no reconocido: $text"))
    }

    /**
     * Interpreta un byte de comando.
     * Dos caracteres se leen en hexadecimal ("12" -> 0x12); una o tres cifras
     * se leen en decimal ("18" escrito como "18" es hexadecimal; "018" es 18).
     */
    fun parseCommandByte(text: String): Result<Int> {
        val cleaned = text.trim().replace("0x", "", ignoreCase = true)
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Byte vacío"))
        if (cleaned.length == 2 && cleaned.all { it.isHexDigit() }) {
            return Result.success(cleaned.toInt(16))
        }
        val decimal = cleaned.toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Byte no válido"))
        if (decimal !in 0..255) return Result.failure(IllegalArgumentException("Byte fuera de rango"))
        return Result.success(decimal)
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
