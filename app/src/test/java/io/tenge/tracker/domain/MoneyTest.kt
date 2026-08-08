package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/**
 * REQ-M001 — разбор и границы суммы расхода.
 * Тест-кейсы TC-M001…TC-M012. Техника: анализ граничных значений.
 */
@DisplayName("Сумма расхода")
class MoneyTest {

    @AfterEach
    fun tearDown() = Defects.reset()

    private fun tiyinOf(input: String): Long =
        (Money.parse(input) as Money.ParseResult.Success).tiyin

    private fun errorOf(input: String): Money.AmountError =
        (Money.parse(input) as Money.ParseResult.Failure).error

    @Tag("defect_M01")
    @DisplayName("TC-M005…TC-M009: допустимые суммы разбираются без потери копеек")
    @ParameterizedTest(name = "{0} -> {1} тиын")
    @CsvSource(
        "'0,01',       1",           // нижняя граница
        "'0.01',       1",           // тот же результат с точкой
        "'1,5',        150",         // один знак после запятой
        "'1234,56',    123456",      // обычная сумма
        "'9999999,99', 999999999",   // верхняя граница
    )
    fun parsesValidAmounts(input: String, expected: Long) {
        assertEquals(expected, tiyinOf(input), "Сумма «$input» разобрана неверно")
    }

    @Tag("defect_M01")
    @Test
    @DisplayName("TC-M080: копейки не теряются при сложении — 0,10 + 0,20 = 0,30")
    fun keepsKopecks() {
        val total = tiyinOf("0,10") + tiyinOf("0,20")
        assertEquals(30L, total, "Потеря копеек: деньги нельзя считать в Double")
        assertEquals("0,30", Money.format(total))
    }

    @Test
    @DisplayName("TC-M011: точка и запятая дают одинаковый результат")
    fun dotAndCommaAreEquivalent() {
        assertEquals(tiyinOf("1,50"), tiyinOf("1.50"))
    }

    @Test
    @DisplayName("TC-M012: пробелы в сумме игнорируются")
    fun ignoresSpaces() {
        assertEquals(100000L, tiyinOf(" 1 000,00 "))
    }

    @Test
    @DisplayName("TC-M001: пустая сумма отклоняется")
    fun rejectsEmpty() {
        assertEquals(Money.AmountError.EMPTY, errorOf(""))
        assertEquals(Money.AmountError.EMPTY, errorOf("   "))
    }

    @DisplayName("TC-M002: не число отклоняется")
    @ParameterizedTest(name = "«{0}»")
    @ValueSource(strings = ["abc", "1.2.3", "12,34,56", "1e5x", "--5"])
    fun rejectsNotANumber(input: String) {
        assertEquals(Money.AmountError.NOT_A_NUMBER, errorOf(input))
    }

    @DisplayName("TC-M003, TC-M004: ноль и отрицательные значения отклоняются")
    @ParameterizedTest(name = "«{0}»")
    @ValueSource(strings = ["0", "0,00", "-1", "-100,50"])
    fun rejectsNonPositive(input: String) {
        assertEquals(Money.AmountError.NOT_POSITIVE, errorOf(input))
    }

    @Test
    @DisplayName("TC-M008: сумма выше максимума отклоняется")
    fun rejectsTooLarge() {
        assertEquals(Money.AmountError.TOO_LARGE, errorOf("10000000,00"))
        assertEquals(999_999_999L, tiyinOf("9999999,99"), "Сама граница должна приниматься")
    }

    @Tag("defect_M07")
    @DisplayName("TC-M010: больше двух знаков после запятой отклоняется")
    @ParameterizedTest(name = "«{0}»")
    @ValueSource(strings = ["1,005", "10,123", "0,001"])
    fun rejectsTooManyDecimals(input: String) {
        assertEquals(
            Money.AmountError.TOO_MANY_DECIMALS, errorOf(input),
            "Три знака после запятой недопустимы: скрытое округление вводит пользователя в заблуждение"
        )
    }

    @DisplayName("Форматирование суммы для интерфейса")
    @ParameterizedTest(name = "{0} тиын -> «{1}»")
    @CsvSource(
        "1,          '0,01'",
        "150,        '1,50'",
        "123456,     '1 234,56'",
        "999999999,  '9 999 999,99'",
        "0,          '0,00'",
    )
    fun formatsAmount(tiyin: Long, expected: String) {
        assertEquals(expected, Money.format(tiyin))
    }

    @Test
    @DisplayName("Форматирование добавляет символ валюты")
    fun formatsWithCurrency() {
        assertEquals("1 234,56 ₸", Money.formatWithCurrency(123456L))
    }
}
