package com.cineframe.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the latest server-lab report per category next to the rest of the
 * library, so "Clear library" removes benchmark history as well. Stats that
 * feed player ordering live in [LibraryStore]; this store only keeps the
 * reports shown on the lab screen.
 */
class LabStore(context: Context) {

    private val prefs = context.getSharedPreferences("cineframe_library", Context.MODE_PRIVATE)

    private val _reports = MutableStateFlow(load())
    internal val reports: StateFlow<List<LabReport>> = _reports

    internal fun latest(category: LabCategory): LabReport? = _reports.value.firstOrNull { it.category == category }

    internal fun save(report: LabReport) {
        val next = (_reports.value.filterNot { it.category == report.category } + report)
            .sortedBy { it.category.ordinal }
        _reports.value = next
        persist(next)
    }

    internal fun clear() {
        _reports.value = emptyList()
        prefs.edit().remove(KEY).apply()
    }

    internal fun refresh() {
        _reports.value = load()
    }

    /** Raw report JSON, included in the library backup. */
    internal fun backupJson(): String = prefs.getString(KEY, "{}") ?: "{}"

    internal fun restore(json: String) {
        prefs.edit().putString(KEY, json).apply()
        refresh()
    }
    private fun load(): List<LabReport> = runCatching {
        val root = JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        root.keys().asSequence().mapNotNull { key ->
            val category = LabCategory.byKey(key) ?: return@mapNotNull null
            val report = root.optJSONObject(key) ?: return@mapNotNull null
            val rows = report.optJSONArray("results") ?: JSONArray()
            val results = (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val provider = row.optString("provider")
                if (Providers.catalog.none { it.id == provider }) return@mapNotNull null
                val outcome = LabOutcome.byKey(row.optString("outcome")) ?: return@mapNotNull null
                LabResult(provider, outcome, row.optLong("latencyMs"))
            }
            if (results.isEmpty()) null else LabReport(
                category = category,
                checkedAt = report.optLong("checkedAt"),
                results = results,
                scope = LabScope.byKey(report.optString("scope")),
            )
        }.sortedBy { it.category.ordinal }.toList()
    }.getOrDefault(emptyList())

    private fun persist(reports: List<LabReport>) {
        val root = JSONObject()
        reports.forEach { report ->
            root.put(report.category.key, JSONObject().apply {
                put("checkedAt", report.checkedAt)
                put("scope", report.scope.key)
                put("results", JSONArray().apply {
                    report.results.forEach { result ->
                        put(JSONObject().apply {
                            put("provider", result.provider)
                            put("outcome", result.outcome.key)
                            put("latencyMs", result.latencyMs)
                        })
                    }
                })
            })
        }
        prefs.edit().putString(KEY, root.toString()).apply()
    }

    private companion object {
        const val KEY = "server_lab"
    }
}
