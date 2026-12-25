package com.silkworm.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SkipRecord(
    val timestampMs: Long,
    val packageName: String,
    val appLabel: String,
    val tierLabel: String,
    val matchedLabel: String,
    val executionMethod: String
)

class SkipLogStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _records = MutableStateFlow(loadRecords())
    val records: StateFlow<List<SkipRecord>> = _records.asStateFlow()

    fun append(record: SkipRecord) {
        val updated = (listOf(record) + _records.value).take(MAX_RECORDS)
        _records.value = updated
        prefs.edit().putString(KEY_RECORDS, json.encodeToString(updated)).apply()
    }

    fun clear() {
        _records.value = emptyList()
        prefs.edit().remove(KEY_RECORDS).apply()
    }

    private fun loadRecords(): List<SkipRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SkipRecord>>(raw) }
            .getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "silkworm_logs"
        private const val KEY_RECORDS = "recent_skip_records"
        private const val MAX_RECORDS = 50
    }
}
