package io.tenge.tracker.domain

import io.tenge.tracker.data.Expense
import io.tenge.tracker.defects.Defects
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * REQ-M021, REQ-M024 — итоги и разбивка по категориям.
 * Тест-кейсы TC-M046, TC-M047, TC-M080.
 */
@DisplayName("Итоги за период")
class TotalsTest {

    private val date: LocalDate = LocalDate.of(2026, 8, 8)

    @AfterEach
    fun tearDown() = Defects.reset()

    private fun expense(amount: Long, categoryId: Long = 1L, deleted: Boolean = false) =
        Expense.of(amountTiyin = amount, categoryId = categoryId, date = date, isDeleted = deleted)

    @Test
    @DisplayName("TC-M046: итог равен сумме активных расходов")
    fun sumsActiveExpenses() {
        val expenses = listOf(expense(10_000), expense(25_050), expense(1))
        assertEquals(35_051L, Totals.sum(expenses))
    }

    @Tag("defect_M02")
    @Test
    @DisplayName("TC-M047: удалённые расходы не входят в итог")
    fun excludesDeleted() {
        val expenses = listOf(
            expense(10_000),
            expense(25_000, deleted = true),
            expense(5_000),
        )
        assertEquals(
            15_000L, Totals.sum(expenses),
            "Удалённая запись не должна учитываться в итоге — иначе пользователь " +
                "видит расход, которого нет в списке"
        )
    }

    @Test
    @DisplayName("Пустой список даёт нулевой итог")
    fun emptyListGivesZero() {
        assertEquals(0L, Totals.sum(emptyList()))
    }

    @Tag("defect_M02")
    @Test
    @DisplayName("Список из одних удалённых записей даёт нулевой итог")
    fun onlyDeletedGivesZero() {
        val expenses = listOf(expense(10_000, deleted = true), expense(20_000, deleted = true))
        assertEquals(0L, Totals.sum(expenses))
    }

    @Test
    @DisplayName("TC-M080: копейки не теряются при суммировании")
    fun keepsKopecksInSum() {
        val expenses = listOf(expense(10), expense(20))
        assertEquals(30L, Totals.sum(expenses))
        assertEquals("0,30", Money.format(Totals.sum(expenses)))
    }

    @Test
    @DisplayName("TC-M024: разбивка по категориям отсортирована по убыванию суммы")
    fun categoryBreakdownIsSorted() {
        val expenses = listOf(
            expense(1_000, categoryId = 1),
            expense(5_000, categoryId = 2),
            expense(2_000, categoryId = 3),
            expense(4_000, categoryId = 1),
        )

        val totals = Totals.byCategory(expenses)

        assertEquals(3, totals.size)
        // Категории 1 и 2 набрали по 5 000; при равенстве сумм порядок задаётся
        // возрастанием идентификатора, поэтому первой идёт категория 1.
        assertEquals(5_000L, totals[0].totalTiyin, "Категория 1: 1000 + 4000")
        assertEquals(1L, totals[0].categoryId)
        assertEquals(5_000L, totals[1].totalTiyin)
        assertEquals(2L, totals[1].categoryId)
        assertEquals(2_000L, totals[2].totalTiyin)
        assertEquals(3L, totals[2].categoryId)
    }

    @Test
    @DisplayName("Разбивка по категориям не учитывает удалённые записи")
    fun categoryBreakdownExcludesDeleted() {
        val expenses = listOf(
            expense(1_000, categoryId = 1),
            expense(9_000, categoryId = 1, deleted = true),
        )

        val totals = Totals.byCategory(expenses)

        assertEquals(1, totals.size)
        assertEquals(1_000L, totals[0].totalTiyin)
        assertEquals(1, totals[0].count)
    }

    @Test
    @DisplayName("Средний расход считается только по активным записям")
    fun averageUsesActiveOnly() {
        val expenses = listOf(
            expense(10_000),
            expense(20_000),
            expense(90_000, deleted = true),
        )
        assertEquals(15_000L, Totals.average(expenses))
        assertEquals(0L, Totals.average(emptyList()))
    }
}
