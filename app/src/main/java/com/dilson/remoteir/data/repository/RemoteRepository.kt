package com.dilson.remoteir.data.repository

import androidx.room.withTransaction
import com.dilson.remoteir.data.database.AppDatabase
import com.dilson.remoteir.data.entities.ElementEntity
import com.dilson.remoteir.data.entities.PageEntity
import com.dilson.remoteir.data.entities.ProfileEntity
import com.dilson.remoteir.data.entities.TestResultEntity
import com.dilson.remoteir.data.serialization.AppJson
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.domain.model.CommandSpec
import com.dilson.remoteir.domain.model.RemoteCell
import com.dilson.remoteir.domain.model.RemoteElement
import com.dilson.remoteir.domain.model.RemotePage
import com.dilson.remoteir.domain.model.RemoteProfile
import com.dilson.remoteir.domain.model.ElementType
import com.dilson.remoteir.domain.model.VerificationState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Repositorio único de perfiles. Mantiene la coherencia entre las entidades
 * normalizadas (perfil, página, elemento) y los modelos de dominio serializables.
 */
class RemoteRepository(private val db: AppDatabase) {

    private val json = AppJson.instance

    fun observeProfiles(): Flow<List<RemoteProfile>> = combine(
        db.profileDao().observeAll(),
        db.pageDao().observeAll(),
        db.elementDao().observeAll()
    ) { profiles, pages, elements ->
        val pagesByProfile = pages.groupBy { it.profileId }
        val elementsByPage = elements.groupBy { it.pageId }
        profiles.map { it.toDomain(pagesByProfile[it.id].orEmpty(), elementsByPage) }
    }

    fun observeProfile(id: String): Flow<RemoteProfile?> =
        observeProfiles().map { list -> list.firstOrNull { it.id == id } }

    suspend fun getProfile(id: String): RemoteProfile? {
        val profile = db.profileDao().getById(id) ?: return null
        val pages = db.pageDao().getByProfile(id)
        val elements = if (pages.isEmpty()) emptyList()
        else db.elementDao().getByPages(pages.map { it.id })
        return profile.toDomain(pages, elements.groupBy { it.pageId })
    }

    suspend fun getAllProfiles(): List<RemoteProfile> {
        val profiles = db.profileDao().getAll()
        val pages = profiles.flatMap { db.pageDao().getByProfile(it.id) }
        val elements = if (pages.isEmpty()) emptyList()
        else db.elementDao().getByPages(pages.map { it.id })
        val pagesByProfile = pages.groupBy { it.profileId }
        val elementsByPage = elements.groupBy { it.pageId }
        return profiles.map { it.toDomain(pagesByProfile[it.id].orEmpty(), elementsByPage) }
    }

    /** Guarda el perfil completo de forma transaccional. */
    suspend fun saveProfile(profile: RemoteProfile) {
        db.withTransaction {
            db.profileDao().upsert(profile.toEntity())

            val previousPageIds = db.pageDao().getByProfile(profile.id).map { it.id }
            if (previousPageIds.isNotEmpty()) {
                db.elementDao().deleteByPages(previousPageIds)
            }
            db.pageDao().deleteByProfile(profile.id)

            val pageEntities = profile.pages.mapIndexed { index, page ->
                PageEntity(
                    id = page.id,
                    profileId = profile.id,
                    name = page.name,
                    order = index
                )
            }
            db.pageDao().upsertAll(pageEntities)

            val elementEntities = profile.pages.flatMap { page ->
                page.elements.map { element -> element.toEntity(page.id) }
            }
            if (elementEntities.isNotEmpty()) {
                db.elementDao().upsertAll(elementEntities)
            }
        }
    }

    suspend fun deleteProfile(id: String) {
        db.profileDao().delete(id)
    }

    suspend fun setDefaultProfile(id: String) {
        db.withTransaction {
            db.profileDao().clearDefaults()
            db.profileDao().markDefault(id)
        }
    }

    suspend fun ensureSeeded(seed: () -> RemoteProfile) {
        if (db.profileDao().getAll().isEmpty()) {
            saveProfile(seed())
        }
    }

    // ----------------- Pruebas del laboratorio -----------------

    fun observeTestResults(profileId: String): Flow<List<TestResultEntity>> =
        db.testResultDao().observeByProfile(profileId)

    fun observeAllTestResults(): Flow<List<TestResultEntity>> = db.testResultDao().observeAll()

    suspend fun saveTestResult(
        profileId: String,
        byteHex: String,
        frameHex: String,
        context: String,
        status: String,
        functionName: String,
        notes: String
    ) {
        val existing = db.testResultDao().getAll().firstOrNull {
            it.profileId == profileId && it.byteHex == byteHex && it.context == context
        }
        val now = System.currentTimeMillis()
        db.testResultDao().upsert(
            TestResultEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                profileId = profileId,
                byteHex = byteHex,
                frameHex = frameHex,
                context = context,
                status = status,
                functionName = functionName,
                notes = notes,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteTestResult(id: String) = db.testResultDao().delete(id)

    suspend fun getAllTestResults(): List<TestResultEntity> = db.testResultDao().getAll()
}

// ----------------- Mapeos -----------------

internal fun RemoteProfile.toEntity() = ProfileEntity(
    id = id,
    name = name,
    model = model,
    isDefault = isDefault,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun RemoteElement.toEntity(pageId: String): ElementEntity = ElementEntity(
    id = id,
    pageId = pageId,
    type = type.name,
    label = label,
    x = x,
    y = y,
    width = width,
    height = height,
    rotation = rotation,
    zIndex = zIndex,
    locked = locked,
    hidden = hidden,
    groupId = groupId,
    repeatOnHold = repeatOnHold,
    repeatIntervalMs = repeatIntervalMs,
    hapticEnabled = hapticEnabled,
    soundEnabled = soundEnabled,
    styleJson = AppJson.instance.encodeToString(ButtonStyle.serializer(), style),
    cellsJson = AppJson.instance.encodeToString(
        kotlinx.serialization.builtins.ListSerializer(RemoteCell.serializer()),
        cells
    )
)

internal fun ProfileEntity.toDomain(
    pages: List<PageEntity>,
    elementsByPage: Map<String, List<ElementEntity>>
): RemoteProfile = RemoteProfile(
    id = id,
    name = name,
    model = model,
    isDefault = isDefault,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pages = pages.sortedBy { it.order }.map { page ->
        RemotePage(
            id = page.id,
            name = page.name,
            order = page.order,
            elements = elementsByPage[page.id].orEmpty()
                .sortedBy { it.zIndex }
                .mapNotNull { it.toDomain() }
        )
    }
)

private fun ElementEntity.toDomain(): RemoteElement? {
    val type = runCatching { ElementType.valueOf(type) }.getOrDefault(ElementType.BUTTON)
    val style = runCatching {
        AppJson.instance.decodeFromString(ButtonStyle.serializer(), styleJson)
    }.getOrDefault(ButtonStyle.DEFAULT)
    val cells = runCatching {
        AppJson.instance.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(RemoteCell.serializer()),
            cellsJson
        )
    }.getOrDefault(emptyList())
    return RemoteElement(
        id = id,
        type = type,
        label = label,
        x = x,
        y = y,
        width = width,
        height = height,
        rotation = rotation,
        zIndex = zIndex,
        locked = locked,
        hidden = hidden,
        groupId = groupId,
        style = style,
        repeatOnHold = repeatOnHold,
        repeatIntervalMs = repeatIntervalMs,
        hapticEnabled = hapticEnabled,
        soundEnabled = soundEnabled,
        cells = cells
    )
}

/** Utilidad para comprobar el estado de verificación de un comando. */
fun CommandSpec.isConfirmed(): Boolean = state == VerificationState.CONFIRMED
