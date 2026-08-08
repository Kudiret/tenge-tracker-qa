package io.tenge.tracker.data

import io.tenge.tracker.defects.Defects
import io.tenge.tracker.domain.ExpenseValidator
import io.tenge.tracker.domain.Period
import io.tenge.tracker.domain.Periods
import io.tenge.tracker.domain.Totals
import java.time.LocalDate

/**
 * Точка входа в данные для экранов приложения.
 *
 * Здесь же живёт инвариант слоя данных: заметка не длиннее допустимого. Если
 * валидация формы пропустила слишком длинное значение (дефект M08), инвариант
 * срабатывает и приложение падает — ровно так, как это происходит в реальных
 * продуктах, где проверку сделали только на экране.
 */
class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val categoryDao: CategoryDao,
) {

    suspend fun ensureCategories() {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(Category.DEFAULTS)
        }
    }

    suspend fun categories(): List<Category> = categoryDao.all()

    suspend fun add(
        amountTiyin: Long,
        categoryId: Long,
        date: LocalDate,
        note: String = "",
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        requireValidNote(note)
        return expenseDao.insert(
            Expense.of(
                amountTiyin = amountTiyin,
                categoryId = categoryId,
                date = date,
                note = note,
                createdAtMillis = nowMillis,
            )
        )
    }

    suspend fun update(expense: Expense) {
        requireValidNote(expense.note)
        expenseDao.update(expense)
    }

    suspend fun byId(id: Long): Expense? = expenseDao.byId(id)

    suspend fun listFor(
        period: Period,
        today: LocalDate,
        categoryId: Long? = null,
    ): List<ExpenseWithCategory> {
        val range = Periods.range(period, today)
        return expenseDao.withCategory(range.from.toEpochDay(), range.to.toEpochDay(), categoryId)
    }

    /** Итог за период. Считается по данным из БД, а не по отображённому списку. */
    suspend fun totalFor(period: Period, today: LocalDate): Long {
        val range = Periods.range(period, today)
        return if (Defects.active("M02")) {
            // дефект: в сумму попадают и удалённые записи
            Totals.sum(
                expenseDao.inRangeIncludingDeleted(range.from.toEpochDay(), range.to.toEpochDay())
            )
        } else {
            expenseDao.sumInRange(range.from.toEpochDay(), range.to.toEpochDay())
        }
    }

    /** Потрачено за календарный месяц, к которому относится дата — для лимита. */
    suspend fun spentInMonthOf(date: LocalDate): Long {
        val month = Periods.calendarMonth(date)
        return expenseDao.sumInRange(month.from.toEpochDay(), month.to.toEpochDay())
    }

    suspend fun delete(id: Long) = expenseDao.softDelete(id)

    /**
     * Отмена удаления (REQ-M030).
     *
     * Дефект M06: запись возвращается только в отображаемый список, но в базе
     * остаётся помеченной удалённой — после перезапуска расход исчезает.
     */
    suspend fun undoDelete(id: Long) {
        if (Defects.active("M06")) return
        expenseDao.restore(id)
    }

    suspend fun deleteAll() = expenseDao.deleteAll()

    suspend fun activeCount(): Int = expenseDao.activeCount()

    private fun requireValidNote(note: String) {
        require(note.length <= ExpenseValidator.MAX_NOTE_LENGTH) {
            "Заметка длиннее ${ExpenseValidator.MAX_NOTE_LENGTH} символов: ${note.length}"
        }
    }
}
