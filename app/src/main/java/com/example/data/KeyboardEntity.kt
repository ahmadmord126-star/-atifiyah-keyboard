package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "keyboards")
data class KeyboardEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortLabel: String,
    val rowsJson: String,
    val symbolsRowsJson: String,
    val isBuiltIn: Boolean,
    val sortOrder: Int,
    val updatedAt: Long
)
