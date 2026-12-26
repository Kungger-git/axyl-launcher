package dev.axyl.launcher.widgets

import java.util.Locale

/** Pure widget-provider filtering for the Add Custom Widget search field. */
object WidgetSearch {
    fun matches(
        label: String,
        packageName: String,
        minWidthDp: Int,
        minHeightDp: Int,
        spanLabel: String,
        query: String,
    ): Boolean {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return true
        val widths = "${minWidthDp}x${minHeightDp}"
        return label.lowercase(Locale.ROOT).contains(q) ||
            packageName.lowercase(Locale.ROOT).contains(q) ||
            spanLabel.lowercase(Locale.ROOT).contains(q) ||
            widths.contains(q) ||
            "${minWidthDp}×${minHeightDp}".contains(q)
    }

    fun matches(option: WidgetProviderOption, query: String): Boolean =
        matches(
            label = option.label,
            packageName = option.packageName,
            minWidthDp = option.minWidthDp,
            minHeightDp = option.minHeightDp,
            spanLabel = option.spanLabel,
            query = query,
        )

    fun filter(providers: List<WidgetProviderOption>, query: String): List<WidgetProviderOption> {
        if (query.isBlank()) return providers
        return providers.filter { matches(it, query) }
    }
}
