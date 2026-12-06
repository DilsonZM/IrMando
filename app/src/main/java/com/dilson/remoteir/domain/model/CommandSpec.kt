package com.dilson.remoteir.domain.model

import com.dilson.remoteir.core.ir.IrSignal
import com.dilson.remoteir.core.ir.NecBitOrder
import com.dilson.remoteir.core.ir.NecCode
import com.dilson.remoteir.core.ir.RawEncoder
import kotlinx.serialization.Serializable

/** Protocolo de una señal. */
@Serializable
enum class IrProtocol {
    NEC,
    RAW
}

/** Origen del comando, para trazabilidad y verificación física. */
@Serializable
enum class CommandSource {
    /** Código escrito manualmente por el usuario. */
    MANUAL,

    /** Importado desde un JSON de IR Blaster. */
    IR_BLASTER,

    /** Captura RAW original conservada tal cual. */
    RAW_CAPTURE,

    /** Derivado del laboratorio de códigos. */
    LABORATORY
}

/** Estado de verificación física de una función. */
@Serializable
enum class VerificationState {
    /** El propietario comprobó que funciona en el equipo. */
    CONFIRMED,

    /** Código candidato, pendiente de comprobar. */
    PENDING,

    /** Se probó y no produjo respuesta. */
    DISCARDED,

    /** Aún no se ha probado. */
    UNTESTED;

    val label: String
        get() = when (this) {
            CONFIRMED -> "Confirmado"
            PENDING -> "Pendiente"
            DISCARDED -> "Descartado"
            UNTESTED -> "Sin probar"
        }
}

/**
 * Especificación de un comando infrarrojo tal como se guarda en base de datos.
 * Conserva tanto la trama calculada como la captura RAW original.
 */
@Serializable
data class CommandSpec(
    val protocol: IrProtocol = IrProtocol.NEC,
    val hex: String = "",
    val rawPattern: String = "",
    val frequency: Int = 38_000,
    val bitOrder: NecBitOrder = NecBitOrder.MSB_FIRST,
    val repeats: Int = 1,
    val source: CommandSource = CommandSource.MANUAL,
    val state: VerificationState = VerificationState.UNTESTED,
    /** Alternativa hexadecimal conservada por discrepancias entre documentos. */
    val alternativeHex: String = "",
    /** Identificador original en el JSON de IR Blaster, si procede. */
    val sourceId: String = "",
    val notes: String = ""
) {

    val isEmpty: Boolean
        get() = when (protocol) {
            IrProtocol.NEC -> hex.isBlank()
            IrProtocol.RAW -> rawPattern.isBlank()
        }

    /** Convierte a señal lista para el motor IR. */
    fun toSignal(): IrSignal? {
        return when (protocol) {
            IrProtocol.NEC -> {
                val value = NecCode.parseFrame(hex).getOrNull() ?: return null
                IrSignal.Nec(value, frequency, bitOrder, repeats)
            }

            IrProtocol.RAW -> {
                val pattern = RawEncoder.parse(rawPattern).getOrNull() ?: return null
                IrSignal.Raw(pattern, frequency, repeats)
            }
        }
    }

    /** Descripción legible del comando. */
    val displayCode: String
        get() = when (protocol) {
            IrProtocol.NEC -> hex.uppercase()
            IrProtocol.RAW -> "RAW ${rawPattern.take(24)}…"
        }

    companion object {
        fun nec(
            hex: String,
            state: VerificationState = VerificationState.UNTESTED,
            source: CommandSource = CommandSource.IR_BLASTER,
            alternativeHex: String = "",
            sourceId: String = "",
            notes: String = "",
            bitOrder: NecBitOrder = NecBitOrder.MSB_FIRST
        ) = CommandSpec(
            protocol = IrProtocol.NEC,
            hex = NecCode.parseFrame(hex).getOrNull()?.let(NecCode::toHex) ?: hex,
            bitOrder = bitOrder,
            source = source,
            state = state,
            alternativeHex = alternativeHex,
            sourceId = sourceId,
            notes = notes
        )

        fun raw(
            pattern: String,
            state: VerificationState = VerificationState.UNTESTED,
            sourceId: String = "",
            notes: String = ""
        ) = CommandSpec(
            protocol = IrProtocol.RAW,
            rawPattern = pattern,
            frequency = 38_000,
            source = CommandSource.RAW_CAPTURE,
            state = state,
            sourceId = sourceId,
            notes = notes
        )
    }
}
