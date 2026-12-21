package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.util.UUID

class KeyboardRepository(private val dao: KeyboardDao) {

    val keyboards: Flow<List<KeyboardLayout>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun ensureSeeded() {
        val existing = dao.getById(ATIFIYAH_BUILTIN_ID)
        if (existing == null && dao.count() == 0) {
            dao.upsert(createDefaultAtifiyahEntity())
        } else if (existing == null) {
            // Keep Atifiyah always available if DB somehow lacks it
            dao.upsert(createDefaultAtifiyahEntity())
        }
    }

    suspend fun getById(id: String): KeyboardLayout? = dao.getById(id)?.toDomain()

    suspend fun addKeyboard(
        name: String,
        shortLabel: String,
        contentRows: List<List<String>>,
        symbolsRows: List<List<String>> = DEFAULT_SYMBOLS_ROWS
    ): KeyboardLayout {
        val cleanName = name.trim()
        val cleanShort = shortLabel.trim().ifEmpty { cleanName.take(2) }.take(4)
        val fullRows = ensureControlRow(contentRows)
        val nextOrder = dao.maxSortOrder() + 1
        val layout = KeyboardLayout(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            shortLabel = cleanShort,
            rows = fullRows,
            symbolsRows = ensureControlRow(symbolsRows),
            isBuiltIn = false,
            sortOrder = nextOrder,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(layout.toEntity())
        return layout
    }

    suspend fun updateKeyboard(
        id: String,
        name: String,
        shortLabel: String,
        contentRows: List<List<String>>,
        symbolsRows: List<List<String>> = DEFAULT_SYMBOLS_ROWS
    ) {
        val current = dao.getById(id) ?: return
        val cleanName = name.trim().ifEmpty { current.name }
        val cleanShort = shortLabel.trim().ifEmpty { current.shortLabel }.take(4)
        val updated = current.copy(
            name = cleanName,
            shortLabel = cleanShort,
            rowsJson = encodeRows(ensureControlRow(contentRows)),
            symbolsRowsJson = encodeRows(ensureControlRow(symbolsRows)),
            updatedAt = System.currentTimeMillis()
        )
        dao.update(updated)
    }

    suspend fun addKeyToKeyboard(keyboardId: String, rowIndex: Int, symbol: String): Boolean {
        val trimmed = symbol.trim()
        if (trimmed.isEmpty()) return false
        val current = dao.getById(keyboardId)?.toDomain() ?: return false
        val mutableRows = current.editableRows.map { it.toMutableList() }.toMutableList()
        if (mutableRows.isEmpty()) {
            mutableRows.add(mutableListOf(trimmed))
        } else {
            val safeIndex = rowIndex.coerceIn(0, mutableRows.lastIndex)
            mutableRows[safeIndex].add(trimmed)
        }
        updateKeyboard(
            id = current.id,
            name = current.name,
            shortLabel = current.shortLabel,
            contentRows = mutableRows,
            symbolsRows = current.symbolsRows
        )
        return true
    }

    suspend fun duplicateKeyboard(source: KeyboardLayout): KeyboardLayout {
        return addKeyboard(
            name = "${source.name} (نسخة)",
            shortLabel = source.shortLabel,
            contentRows = source.editableRows,
            symbolsRows = source.symbolsRows
        )
    }

    suspend fun resetAtifiyah() {
        dao.upsert(createDefaultAtifiyahEntity())
    }

    suspend fun deleteKeyboard(id: String) {
        if (id == ATIFIYAH_BUILTIN_ID) return
        dao.deleteById(id)
    }

    private fun createDefaultAtifiyahEntity(): KeyboardEntity {
        return KeyboardEntity(
            id = ATIFIYAH_BUILTIN_ID,
            name = "اللغة الاتيفية",
            shortLabel = "AT",
            rowsJson = encodeRows(ATIFIYAH_DEFAULT_KEYS),
            symbolsRowsJson = encodeRows(DEFAULT_SYMBOLS_ROWS),
            isBuiltIn = true,
            sortOrder = 0,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun KeyboardEntity.toDomain(): KeyboardLayout = KeyboardLayout(
        id = id,
        name = name,
        shortLabel = shortLabel,
        rows = decodeRows(rowsJson).ifEmpty { ATIFIYAH_DEFAULT_KEYS },
        symbolsRows = decodeRows(symbolsRowsJson).ifEmpty { DEFAULT_SYMBOLS_ROWS },
        isBuiltIn = isBuiltIn,
        sortOrder = sortOrder,
        updatedAt = updatedAt
    )

    private fun KeyboardLayout.toEntity(): KeyboardEntity = KeyboardEntity(
        id = id,
        name = name,
        shortLabel = shortLabel,
        rowsJson = encodeRows(rows),
        symbolsRowsJson = encodeRows(symbolsRows),
        isBuiltIn = isBuiltIn,
        sortOrder = sortOrder,
        updatedAt = updatedAt
    )

    companion object {
        fun encodeRows(rows: List<List<String>>): String {
            val outer = JSONArray()
            rows.forEach { row ->
                val inner = JSONArray()
                row.forEach { key -> inner.put(key) }
                outer.put(inner)
            }
            return outer.toString()
        }

        fun decodeRows(json: String): List<List<String>> {
            return try {
                val outer = JSONArray(json)
                val result = mutableListOf<List<String>>()
                for (i in 0 until outer.length()) {
                    val inner = outer.optJSONArray(i) ?: continue
                    val row = mutableListOf<String>()
                    for (j in 0 until inner.length()) {
                        val value = inner.optString(j)
                        if (value.isNotEmpty()) row.add(value)
                    }
                    if (row.isNotEmpty()) result.add(row)
                }
                result
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
