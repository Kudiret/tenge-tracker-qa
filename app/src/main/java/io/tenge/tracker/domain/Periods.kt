package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import java.time.DayOfWeek
import java.time.LocalDate

/** Периоды фильтрации списка расходов. Требование REQ-M020. */
enum class Period {
    TODAY,
    WEEK,
    MONTH,
    ALL,
}

data class DateRange(val from: LocalDate, val to: LocalDate) {
    init {
        require(!from.isAfter(to)) { "Начало периода позже его конца: $from > $to" }
    }

    operator fun contains(date: LocalDate): Boolean =
        !date.isBefore(from) && !date.isAfter(to)

    val days: Int get() = (to.toEpochDay() - from.toEpochDay()).toInt() + 1
}

object Periods {

    /** Самая ранняя дата, используемая для периода «за всё время». */
    val EPOCH_START: LocalDate = LocalDate.of(2000, 1, 1)

    /**
     * Границы периода включительны с обеих сторон.
     *
     * Неделя начинается с понедельника — принятая в Казахстане норма.
     *
     * Дефект M04: период «месяц» начинается на день раньше и захватывает
     * последний день предыдущего месяца.
     */
    fun range(period: Period, today: LocalDate): DateRange = when (period) {
        Period.TODAY -> DateRange(today, today)

        Period.WEEK -> {
            val monday = today.with(DayOfWeek.MONDAY)
            DateRange(monday, today)
        }

        Period.MONTH -> {
            val firstDay = today.withDayOfMonth(1)
            val start = if (Defects.active("M04")) firstDay.minusDays(1) else firstDay
            DateRange(start, today)
        }

        Period.ALL -> DateRange(EPOCH_START, today)
    }

    /** Границы календарного месяца, к которому относится дата — для расчёта лимита. */
    fun calendarMonth(date: LocalDate): DateRange =
        DateRange(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()))
}
