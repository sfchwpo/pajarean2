package com.example.data.local

import android.content.Context
import org.json.JSONArray
import java.text.Normalizer
import java.util.Locale

data class SpeciesCatalogEntry(
    val commonName: String,
    val scientificName: String,
    val habitatGroup: String,
    val normalizedSearchKey: String
)

/**
 * Local offline species list loaded from assets/species_list.json.
 * Supports accent-insensitive search ("tagua" matches "Tagua común", "aguila" matches "Águila mora").
 */
class SpeciesCatalog(private val entries: List<SpeciesCatalogEntry>) {

    val allEntries: List<SpeciesCatalogEntry> get() = entries

    val size: Int get() = entries.size

    fun search(
        query: String,
        recentNames: List<String> = emptyList(),
        limit: Int = 50
    ): List<SpeciesCatalogEntry> {
        val normalizedQuery = normalizeForSearch(query)
        val filtered = if (normalizedQuery.isBlank()) {
            entries
        } else {
            entries.filter { it.normalizedSearchKey.contains(normalizedQuery) }
        }

        if (recentNames.isEmpty()) {
            return filtered.take(limit)
        }

        val recentRank = recentNames.withIndex().associate { it.value to it.index }
        return filtered
            .sortedWith(
                compareBy<SpeciesCatalogEntry> { recentRank[it.commonName] ?: Int.MAX_VALUE }
                    .thenBy { it.commonName }
            )
            .take(limit)
    }

    companion object {
        private const val ASSET_FILE = "species_list.json"
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

        fun normalizeForSearch(raw: String): String {
            val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            return DIACRITICS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
        }

        fun fromAssets(context: Context): SpeciesCatalog {
            return runCatching {
                val jsonText = context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
                fromJson(jsonText)
            }.getOrElse {
                SpeciesCatalog(emptyList())
            }
        }

        fun fromJson(jsonText: String): SpeciesCatalog {
            val array = JSONArray(jsonText)
            val list = ArrayList<SpeciesCatalogEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val common = obj.getString("common_name")
                val scientific = obj.getString("scientific_name")
                val habitat = obj.optString("group", "General")
                list += SpeciesCatalogEntry(
                    commonName = common,
                    scientificName = scientific,
                    habitatGroup = habitat,
                    normalizedSearchKey = normalizeForSearch("$common $scientific $habitat")
                )
            }
            return SpeciesCatalog(list)
        }
    }
}
