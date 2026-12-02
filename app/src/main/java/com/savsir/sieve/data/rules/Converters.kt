package com.savsir.sieve.data.rules

import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TimeWindow
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** JSON helpers used by the pure entity mappers (rule columns holding structured values). */
internal object RuleJson {
    private val json = Json { ignoreUnknownKeys = true }
    private val packagesSerializer = SetSerializer(String.serializer())

    fun encodePackages(value: Set<String>): String = json.encodeToString(packagesSerializer, value)
    fun decodePackages(value: String): Set<String> = json.decodeFromString(packagesSerializer, value)

    fun encodeCondition(value: TextCondition?): String? =
        value?.let { json.encodeToString(TextCondition.serializer(), it) }

    fun decodeCondition(value: String?): TextCondition? =
        value?.let { json.decodeFromString(TextCondition.serializer(), it) }

    fun encodeTimeWindow(value: TimeWindow?): String? =
        value?.let { json.encodeToString(TimeWindow.serializer(), it) }

    fun decodeTimeWindow(value: String?): TimeWindow? =
        value?.let { json.decodeFromString(TimeWindow.serializer(), it) }
}
