package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import kotlin.math.roundToLong

/**
 * Денежные суммы хранятся в тиынах (1 ₸ = 100 тиын) целым числом.
 *
 * Хранить деньги в Double нельзя: 0.1 + 0.2 != 0.3. Целочисленное представление
 * убирает целый класс дефектов округления ещё на этапе проектирования.
 */
object Money {

    /** REQ-M001: максимальная сумма одного расхода — 9 999 999,99 ₸. */
    const val MAX_TIYIN: Long = 999_999_999L

    /** REQ-M001: минимальная сумма — 0,01 ₸. */
    const val MIN_TIYIN: Long = 1L

    const val MAX_DECIMALS: Int = 2

    sealed interface ParseResult {
        data class Success(val tiyin: Long) : ParseResult
        data class Failure(val error: AmountError) : ParseResult
    }

    enum class AmountError {
        EMPTY,            // поле не заполнено
        NOT_A_NUMBER,     // не число
        TOO_MANY_DECIMALS,// больше двух знаков после запятой
        NOT_POSITIVE,     // ноль или отрицательное значение
        TOO_LARGE,        // больше максимума
    }

    /**
     * Разбирает пользовательский ввод суммы. Принимает как точку, так и запятую.
     *
     * Дефект M07: перестаёт отбраковывать больше двух знаков после запятой.
     * Дефект M01: отбрасывает копейки — 0,99 ₸ превращается в 0 ₸.
     */
    fun parse(input: String): ParseResult {
        val normalized = input.trim().replace(',', '.').replace(" ", "")
        if (normalized.isEmpty()) return ParseResult.Failure(AmountError.EMPTY)

        // Сначала проверяем, что это вообще число: «1.2.3» — не число,
        // а не «слишком много знаков после запятой».
        val value = normalized.toDoubleOrNull()
            ?: return ParseResult.Failure(AmountError.NOT_A_NUMBER)

        val decimals = normalized.substringAfter('.', "").length
        if (decimals > MAX_DECIMALS && !Defects.active("M07")) {
            return ParseResult.Failure(AmountError.TOO_MANY_DECIMALS)
        }

        val tiyin = if (Defects.active("M01")) {
            // потеря копеек: усечение до целых тенге
            value.toLong() * 100
        } else {
            (value * 100).roundToLong()
        }

        if (tiyin < MIN_TIYIN) return ParseResult.Failure(AmountError.NOT_POSITIVE)
        if (tiyin > MAX_TIYIN) return ParseResult.Failure(AmountError.TOO_LARGE)
        return ParseResult.Success(tiyin)
    }

    /** Форматирование для интерфейса: 123456 тиын -> "1 234,56". */
    fun format(tiyin: Long): String {
        val sign = if (tiyin < 0) "-" else ""
        val absolute = kotlin.math.abs(tiyin)
        val whole = absolute / 100
        val fraction = absolute % 100
        val groupedWhole = whole.toString()
            .reversed()
            .chunked(3)
            .joinToString(" ")
            .reversed()
        return sign + groupedWhole + "," + fraction.toString().padStart(2, '0')
    }

    fun formatWithCurrency(tiyin: Long): String = format(tiyin) + " ₸"
}
