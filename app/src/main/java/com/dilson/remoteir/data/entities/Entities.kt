package com.dilson.remoteir.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val model: String,
    val isDefault: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class PageEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val name: String,
    val order: Int
)

@Entity(
    tableName = "elements",
    foreignKeys = [
        ForeignKey(
            entity = PageEntity::class,
            parentColumns = ["id"],
            childColumns = ["pageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("pageId")]
)
data class ElementEntity(
    @PrimaryKey val id: String,
    val pageId: String,
    val type: String,
    val label: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float,
    val zIndex: Int,
    val locked: Boolean,
    val hidden: Boolean,
    val groupId: String?,
    val styleJson: String,
    val cellsJson: String,
    val repeatOnHold: Boolean = false,
    val repeatIntervalMs: Long = 110,
    val hapticEnabled: Boolean = true,
    val soundEnabled: Boolean = false
)

/** Resultado de una prueba física del laboratorio. */
@Entity(
    tableName = "ir_test_results",
    indices = [Index(value = ["profileId", "byteHex", "context"], unique = true)]
)
data class TestResultEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val byteHex: String,
    val frameHex: String,
    val context: String,
    val status: String,
    val functionName: String,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** Icono personalizado importado (PNG/WebP/JPG) copiado al almacenamiento interno. */
@Entity(tableName = "custom_icons")
data class CustomIconEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mimeType: String,
    val fileName: String,
    val createdAt: Long
)

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey val id: String,
    val name: String,
    val stepsJson: String,
    val updatedAt: Long
)
