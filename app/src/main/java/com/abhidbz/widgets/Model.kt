package com.abhidbz.widgets

import java.time.LocalDate

enum class Style(val label: Int) {
    MINIMAL(R.string.style_minimal),
    MATERIAL(R.string.style_material),
    IOS(R.string.style_ios),
    GLASS(R.string.style_glass),
}

/** A grid size. Android fixes a widget's starting size per provider, so each one has its own. */
enum class Slot(val columns: Int, val rows: Int, val provider: Class<out SlotWidget>) {
    S2X2(2, 2, Widget2x2::class.java),
    S3X3(3, 3, Widget3x3::class.java),
    S4X1(4, 1, Widget4x1::class.java),
    S4X2(4, 2, Widget4x2::class.java),
    S4X3(4, 3, Widget4x3::class.java),
    S5X1(5, 1, Widget5x1::class.java),
    S5X2(5, 2, Widget5x2::class.java),
    S5X3(5, 3, Widget5x3::class.java);

    companion object {
        fun of(providerClass: String?) = entries.firstOrNull { it.provider.name == providerClass } ?: S2X2
    }
}

enum class Kind(val label: Int, val slots: List<Slot>, val defaultTitle: String? = null) {
    WEATHER(R.string.kind_weather, listOf(Slot.S4X2, Slot.S4X3, Slot.S5X2, Slot.S5X3), "Black Hole"),
    SEARCH(R.string.kind_search, listOf(Slot.S4X1, Slot.S4X2, Slot.S5X1, Slot.S5X2), "GOOGLE"),
    DIGITAL(R.string.kind_digital, listOf(Slot.S2X2, Slot.S3X3)),
    ANALOG(R.string.kind_analog, listOf(Slot.S2X2, Slot.S3X3)),
    STEPS(R.string.kind_steps, listOf(Slot.S2X2, Slot.S3X3)),
    BATTERY(R.string.kind_battery, listOf(Slot.S2X2, Slot.S3X3)),
    CALENDAR(R.string.kind_calendar, listOf(Slot.S2X2, Slot.S3X3)),
    COUNTDOWN(R.string.kind_countdown, listOf(Slot.S2X2, Slot.S3X3), "New Year"),
}

data class Spec(val kind: Kind, val style: Style) {
    /** Only some designs show the user's own text. */
    val hasTitle get() = kind == Kind.SEARCH || kind == Kind.COUNTDOWN ||
        (kind == Kind.WEATHER && style == Style.MINIMAL)
}

object Catalog {
    fun kinds(style: Style) = Kind.entries.filter { it != Kind.SEARCH || style == Style.MINIMAL }

    fun specs(slot: Slot) = Style.entries.flatMap { style ->
        kinds(style).filter { slot in it.slots }.map { Spec(it, style) }
    }

    fun default(slot: Slot) = specs(slot).first()
}

/** What the user chose for one placed widget. */
data class WidgetOptions(
    val spec: Spec,
    val title: String = spec.kind.defaultTitle.orEmpty(),
    val dark: Boolean = false,
    val date: LocalDate = LocalDate.now().plusYears(1).withDayOfYear(1),
)

class Hour(val hour: Int, val celsius: Double, val code: Int)

/** Always metric; converted when drawn. */
class Weather(
    val celsius: Double,
    val humidity: Int,
    val windKmh: Double,
    val code: Int,
    val isDay: Boolean,
    val aqi: Int?,
    val high: Double,
    val low: Double,
    val hours: List<Hour>,
    val fetchedAt: Long,
)

/** Everything a widget can show, shared by all of them. */
class Shared(
    val city: String,
    val fahrenheit: Boolean,
    val clock24: Boolean,
    val weather: Weather?,
    val battery: Int,
    val charging: Boolean,
    /** Last seven days, today last. Null until step counting is allowed. */
    val steps: List<Int>?,
    val stepGoal: Int,
    val today: LocalDate,
    val hour: Int,
)
