package io.tenge.tracker.domain

import io.tenge.tracker.data.Expense
import io.tenge.tracker.defects.Defects

/** Сводные расчёты по списку расходов. Требования REQ-M021, REQ-M022. */
object Totals {

    /**
     * Сумма расходов за период.
     *
     * Удалённые записи (мягкое удаление) в итог не входят.
     * Дефект M02: удалённые записи всё равно попадают в сумму.
     */
    fun sum(expenses: List<Expense>): Long =
        expenses
            .filter { Defects.active("M02") || !it.isDeleted }
            .sumOf { it.amountTiyin }

    /** Разбивка по категориям, отсортированная по убыванию суммы. */
    fun byCategory(expenses: List<Expense>): List<CategoryTotal> =
        expenses
            .filter { !it.isDeleted }
            .groupBy { it.categoryId }
            .map { (categoryId, items) ->
                CategoryTotal(categoryId, items.sumOf { it.amountTiyin }, items.size)
            }
            .sortedWith(compareByDescending<CategoryTotal> { it.totalTiyin }.thenBy { it.categoryId })

    /** Средний расход за период; ноль, если записей нет. */
    fun average(expenses: List<Expense>): Long {
        val active = expenses.filter { !it.isDeleted }
        if (active.isEmpty()) return 0L
        return active.sumOf { it.amountTiyin } / active.size
    }

    data class CategoryTotal(
        val categoryId: Long,
        val totalTiyin: Long,
        val count: Int,
    )
}
