package com.dilson.remoteir.domain.model

import com.dilson.remoteir.core.ir.NecBitOrder
import com.dilson.remoteir.core.ir.NecCode

/**
 * Migración del diseño por defecto.
 *
 * El rediseño del mando cambia la disposición de los botones. Para no perder
 * nada de lo que el propietario ya hizo en el teléfono se aplica esta regla:
 *
 *  1. Se parte del diseño nuevo ([DefaultRemoteFactory.create]).
 *  2. Los códigos IR y los estados de verificación del perfil anterior se
 *     reinyectan en el botón equivalente (por etiqueta, rol o `sourceId`).
 *  3. Los botones que el usuario añadió y que no existen en el diseño nuevo
 *     se conservan al final de la página "Funciones" o en una página propia.
 *
 * Nunca se borra el perfil ni se cambia su identificador.
 */
object DesignMigration {

    /** Versión actual del diseño visual. */
    const val CURRENT_VERSION = 3

    /**
     * Etiquetas de los elementos que formaban parte del diseño anterior.
     *
     * Se excluyen siempre del rescate: son piezas del mando que el rediseño ya
     * recoloca. Sin esta lista, la migración las tomaba por «botones añadidos
     * por el usuario» y las duplicaba al final de la página de funciones.
     */
    private val LEGACY_ELEMENT_LABELS = setOf(
        "fila superior",
        "fila navegacion",
        "volumen",
        "cruceta",
        "pista",
        "multimedia",
        "teclado",
        "funciones",
        "capturas raw"
    )

    fun migrate(
        existing: RemoteProfile,
        fresh: RemoteProfile = DefaultRemoteFactory.create()
    ): MigrationResult {
        val previousCells = buildIndex(existing)

        // Etiquetas que ya existen en el diseño nuevo (elementos y celdas).
        // Cualquier cosa que coincida ya está recolocada: no debe rescatarse.
        val freshLabels = buildSet {
            fresh.pages.forEach { page ->
                page.elements.forEach { element ->
                    element.label.trim().lowercase().takeIf { it.isNotBlank() }?.let(::add)
                    element.cells.forEach { cell ->
                        cell.label.trim().lowercase().takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
        }

        // 1) Reinyectar códigos en el diseño nuevo.
        val newPages = fresh.pages.map { page ->
            page.copy(
                elements = page.elements.map { element ->
                    element.copy(
                        cells = element.cells.map { cell ->
                            val match = findMatch(cell, previousCells)
                            if (match != null) {
                                cell.copy(command = mergeCommand(fresh = cell.command, old = match.command))
                            } else {
                                cell
                            }
                        }
                    )
                }
            )
        }

        // 2) Rescatar únicamente botones sueltos que el usuario añadió.
        val preserved = existing.pages.flatMap { it.elements }
            .filter { element ->
                // Solo botones individuales: los componentes compuestos
                // (cruceta, teclado, balancines) ya existen en el rediseño y
                // rescatarlos duplicaría el control.
                element.type == ElementType.BUTTON
            }
            .filter { element ->
                val label = element.label.trim().lowercase()
                // Se descartan los elementos del diseño anterior y los que ya
                // existen en el rediseño con la misma etiqueta.
                label !in LEGACY_ELEMENT_LABELS && label !in freshLabels
            }
            .filter { element ->
                // Solo se rescatan los que tienen algún código: los vacíos del
                // diseño anterior no aportan nada y ensuciarían el nuevo.
                element.cells.any { !it.command.isEmpty }
            }

        val resultPages = if (preserved.isEmpty()) {
            newPages
        } else {
            newPages.mapIndexed { index, page ->
                if (index != 1) page
                else {
                    val bottom = page.elements.maxOfOrNull { it.y + it.height } ?: 0.02f
                    val extra = preserved.mapIndexed { i, element ->
                        element.copy(
                            x = 0.05f + (i % 4) * 0.235f,
                            y = (bottom + 0.02f + (i / 4) * 0.12f).coerceAtMost(0.86f)
                        )
                    }
                    page.copy(elements = page.elements + extra)
                }
            }
        }

        return MigrationResult(
            profile = fresh.copy(
                id = existing.id,
                name = existing.name,
                model = existing.model,
                isDefault = existing.isDefault,
                createdAt = existing.createdAt,
                updatedAt = System.currentTimeMillis(),
                pages = resultPages
            ),
            preservedElements = preserved.size,
            mergedCells = previousCells.size
        )
    }

    data class MigrationResult(
        val profile: RemoteProfile,
        val preservedElements: Int,
        val mergedCells: Int
    )

    // ---------------- Internos ----------------

    private data class CellKey(
        val labelKey: String,
        val role: String,
        val sourceId: String
    )

    private fun buildIndex(profile: RemoteProfile): Map<CellKey, RemoteCell> {
        val index = LinkedHashMap<CellKey, RemoteCell>()
        profile.pages.forEach { page ->
            page.elements.forEach { element ->
                element.cells.forEach { cell ->
                    index[CellKey(cellLabel(cell, element), cell.role, cell.command.sourceId)] = cell
                }
            }
        }
        return index
    }

    private fun cellLabel(cell: RemoteCell, element: RemoteElement): String =
        (cell.label.ifBlank { element.label }).trim().lowercase()

    private fun findMatch(cell: RemoteCell, index: Map<CellKey, RemoteCell>): RemoteCell? {
        val label = cell.label.trim().lowercase()
        val role = cell.role
        val sourceId = cell.command.sourceId

        // 1. Mismo rol y misma etiqueta: es el mismo botón físico.
        index.entries.firstOrNull { (key, _) ->
            key.role == role && key.labelKey == label
        }?.let { return it.value }

        // 2. Mismo identificador del export de IR Blaster.
        if (sourceId.isNotBlank()) {
            index.entries.firstOrNull { (key, _) -> key.sourceId == sourceId }
                ?.let { return it.value }
        }

        // 3. Misma etiqueta en cualquier rol (por ejemplo, al mover un botón).
        if (label.isNotBlank()) {
            index.entries.firstOrNull { (key, _) -> key.labelKey == label }
                ?.let { return it.value }
        }

        return null
    }

    /** Conserva el código del usuario si existe; si no, usa el del diseño. */
    private fun mergeCommand(fresh: CommandSpec, old: CommandSpec): CommandSpec {
        if (old.isEmpty) return fresh
        // Si el usuario cambió el código, su versión manda.
        val sameAsDefault = old.hex.equals(fresh.hex, ignoreCase = true) &&
            old.rawPattern == fresh.rawPattern
        return if (sameAsDefault) {
            // Mismo código: conservar el estado de verificación del usuario.
            fresh.copy(state = old.state)
        } else {
            old.copy(
                bitOrder = if (old.bitOrder == NecBitOrder.LSB_FIRST && fresh.bitOrder == NecBitOrder.MSB_FIRST) {
                    NecBitOrder.MSB_FIRST
                } else {
                    old.bitOrder
                },
                hex = if (old.hex.isNotBlank()) {
                    NecCode.parseFrame(old.hex).getOrNull()?.let(NecCode::toHex) ?: old.hex
                } else {
                    old.hex
                }
            )
        }
    }
}
