package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * REQ-M020 — границы периодов фильтрации.
 * Тест-кейсы TC-M040…TC-M045. Техника: анализ граничных значений.
 *
 * Даты зафиксированы: 2026-08-08 — суббота, поэтому неделя начинается
 * в понедельник 2026-08-03, а месяц — 2026-08-01.
 */
@DisplayName("Периоды фильтрации")
class PeriodsTest {

    private val today: LocalDate = LocalDate.of(2026, 8, 8)

    @AfterEach
    fun tearDown() = Defects.reset()

    @Test
    @DisplayName("TC-M040: период «Сегодня» — один день")
    fun todayRange() {
        val range = Periods.range(Period.TODAY, today)
        assertEquals(today, range.from)
        assertEquals(today, range.to)
        assertEquals(1, range.days)
    }

    @Test
    @DisplayName("TC-M041: период «Неделя» начинается с понедельника")
    fun weekStartsOnMonday() {
        val range = Periods.range(Period.WEEK, today)
        assertEquals(LocalDate.of(2026, 8, 3), range.from, "Понедельник текущей недели")
        assertEquals(today, range.to)
    }

    @Test
    @DisplayName("TC-M042: воскресенье прошлой недели не входит в период «Неделя»")
    fun previousSundayIsOutsideWeek() {
        val range = Periods.range(Period.WEEK, today)
        val previousSunday = LocalDate.of(2026, 8, 2)

        assertFalse(previousSunday in range, "Прошлое воскресенье относится к прошлой неделе")
        assertTrue(LocalDate.of(2026, 8, 3) in range, "Понедельник — нижняя граница включительно")
    }

    @Tag("defect_M04")
    @Test
    @DisplayName("TC-M043: период «Месяц» начинается с первого числа")
    fun monthStartsOnFirstDay() {
        val range = Periods.range(Period.MONTH, today)
        assertEquals(
            LocalDate.of(2026, 8, 1), range.from,
            "Период «Месяц» должен начинаться первого числа текущего месяца"
        )
        assertEquals(today, range.to)
    }

    @Tag("defect_M04")
    @Test
    @DisplayName("TC-M044: последний день прошлого месяца не входит в период «Месяц»")
    fun lastDayOfPreviousMonthIsOutside() {
        val range = Periods.range(Period.MONTH, today)
        val lastDayOfJuly = LocalDate.of(2026, 7, 31)

        assertFalse(
            lastDayOfJuly in range,
            "Расход 31 июля не должен попадать в августовский период — " +
                "иначе итог месяца завышается"
        )
    }

    @Test
    @DisplayName("TC-M043: границы месяца проверены и в начале, и в конце месяца")
    fun monthBoundariesOnEdgeDays() {
        val firstDay = LocalDate.of(2026, 8, 1)
        val firstDayRange = Periods.range(Period.MONTH, firstDay)
        assertEquals(firstDay, firstDayRange.from)
        assertEquals(firstDay, firstDayRange.to)

        val lastDay = LocalDate.of(2026, 8, 31)
        val lastDayRange = Periods.range(Period.MONTH, lastDay)
        assertEquals(LocalDate.of(2026, 8, 1), lastDayRange.from)
        assertEquals(lastDay, lastDayRange.to)
    }

    @Test
    @DisplayName("TC-M045: период «Всё время» включает все допустимые даты")
    fun allTimeRange() {
        val range = Periods.range(Period.ALL, today)
        assertTrue(LocalDate.of(2000, 1, 1) in range)
        assertTrue(today in range)
        assertFalse(today.plusDays(1) in range)
    }

    @Test
    @DisplayName("Календарный месяц для лимита охватывает месяц целиком")
    fun calendarMonthCoversWholeMonth() {
        val month = Periods.calendarMonth(today)
        assertEquals(LocalDate.of(2026, 8, 1), month.from)
        assertEquals(LocalDate.of(2026, 8, 31), month.to)
        assertEquals(31, month.days)
    }

    @Test
    @DisplayName("Календарный месяц корректен для февраля високосного года")
    fun calendarMonthHandlesLeapFebruary() {
        val month = Periods.calendarMonth(LocalDate.of(2028, 2, 10))
        assertEquals(LocalDate.of(2028, 2, 1), month.from)
        assertEquals(LocalDate.of(2028, 2, 29), month.to)
        assertEquals(29, month.days)
    }
}
