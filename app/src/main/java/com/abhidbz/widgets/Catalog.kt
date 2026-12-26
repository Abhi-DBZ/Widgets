package com.abhidbz.widgets

import com.abhidbz.widgets.weather.*

enum class Design(val label: Int, val defaultTitle: String) {
    WEATHER(R.string.weather_widget_name, "Black Hole"),
    SEARCH(R.string.search_widget_name, "GOOGLE"),
}

class WidgetSize(val columns: Int, val rows: Int, val provider: Class<out BaseWidget>)

class WidgetEntry(val design: Design, val sizes: List<WidgetSize>)

class Category(val name: Int, val widgets: List<WidgetEntry>)

/**
 * Every widget in the app. Android fixes a widget's starting size per provider, so each grid
 * size has its own provider class, manifest entry and res/xml info file.
 */
object Catalog {
    val categories = listOf(
        Category(R.string.category_minimal, listOf(
            WidgetEntry(Design.WEATHER, listOf(
                WidgetSize(4, 2, Weather4x2::class.java),
                WidgetSize(4, 3, WeatherWidget::class.java),
                WidgetSize(5, 2, Weather5x2::class.java),
                WidgetSize(5, 3, Weather5x3::class.java),
            )),
            WidgetEntry(Design.SEARCH, listOf(
                WidgetSize(4, 1, Search4x1::class.java),
                WidgetSize(4, 2, Search4x2::class.java),
                WidgetSize(5, 1, Search5x1::class.java),
                WidgetSize(5, 2, Search5x2::class.java),
            )),
        )),
    )

    val entries = categories.flatMap { it.widgets }

    val providers = entries.flatMap { e -> e.sizes.map { it.provider } }

    fun design(providerClass: String?): Design =
        entries.firstOrNull { e -> e.sizes.any { it.provider.name == providerClass } }?.design ?: Design.WEATHER
}
