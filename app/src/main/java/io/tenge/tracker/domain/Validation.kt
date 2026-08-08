package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import java.time.LocalDate

/** Ошибки валидации формы расхода. Требования REQ-M001…REQ-M004. */
enum class ValidationError {
    AMOUNT_EMPTY,
    AMOUNT_NOT_A_NUMBER,
    AMOUNT_TOO_MANY_DECIMALS,
    AMOUNT_NOT_POSITIVE,
    AMOUNT_TOO_LARGE,
    DATE_IN_FUTURE,
    DATE_TOO_OLD,
    CATEGORY_MISSING,
    NOTE_TOO_LONG,
}

data class ExpenseInput(
    val amount: String,
    val date: LocalDate,
    val categoryId: Long?,
    val note: String = "",
)

object ExpenseValidator {

    /** REQ-M002: расход нельзя завести раньше этой даты. */
    val MIN_DATE: LocalDate = LocalDate.of(2000, 1, 1)

    /** REQ-M004: предельная длина заметки. */
    const val MAX_NOTE_LENGTH: Int = 200

    /**
     * Возвращает список нарушений. Пустой список — ввод корректен.
     *
     * Дефект M08: проверка длины заметки пропускается, из-за чего слишком
     * длинное значение доходит до слоя данных и роняет приложение.
     */
    fun validate(input: ExpenseInput, today: LocalDate): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()

        when (val parsed = Money.parse(input.amount)) {
            is Money.ParseResult.Failure -> errors += when (parsed.error) {
                Money.AmountError.EMPTY -> ValidationError.AMOUNT_EMPTY
                Money.AmountError.NOT_A_NUMBER -> ValidationError.AMOUNT_NOT_A_NUMBER
                Money.AmountError.TOO_MANY_DECIMALS -> ValidationError.AMOUNT_TOO_MANY_DECIMALS
                Money.AmountError.NOT_POSITIVE -> ValidationError.AMOUNT_NOT_POSITIVE
                Money.AmountError.TOO_LARGE -> ValidationError.AMOUNT_TOO_LARGE
            }
            is Money.ParseResult.Success -> Unit
        }

        if (input.date.isAfter(today)) errors += ValidationError.DATE_IN_FUTURE
        if (input.date.isBefore(MIN_DATE)) errors += ValidationError.DATE_TOO_OLD

        if (input.categoryId == null) errors += ValidationError.CATEGORY_MISSING

        if (!Defects.active("M08") && input.note.length > MAX_NOTE_LENGTH) {
            errors += ValidationError.NOTE_TOO_LONG
        }

        return errors
    }

    fun isValid(input: ExpenseInput, today: LocalDate): Boolean =
        validate(input, today).isEmpty()
}
