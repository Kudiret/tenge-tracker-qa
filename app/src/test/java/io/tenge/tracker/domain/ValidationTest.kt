package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate

/**
 * REQ-M001…REQ-M005 — валидация формы расхода.
 * Тест-кейсы TC-M013…TC-M022.
 */
@DisplayName("Валидация формы расхода")
class ValidationTest {

    private val today: LocalDate = LocalDate.of(2026, 8, 8)

    private fun input(
        amount: String = "1000",
        date: LocalDate = today,
        categoryId: Long? = 1L,
        note: String = "",
    ) = ExpenseInput(amount, date, categoryId, note)

    @AfterEach
    fun tearDown() = Defects.reset()

    @Test
    @DisplayName("Корректный ввод не даёт ошибок")
    fun acceptsValidInput() {
        assertTrue(ExpenseValidator.isValid(input(), today))
    }

    @DisplayName("TC-M013…TC-M017: границы даты расхода")
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "1999-12-31, DATE_TOO_OLD",   // раньше минимума
        "2000-01-01, NONE",           // нижняя граница включительно
        "2026-08-07, NONE",           // вчера
        "2026-08-08, NONE",           // сегодня — верхняя граница включительно
        "2026-08-09, DATE_IN_FUTURE", // завтра
        "2030-01-01, DATE_IN_FUTURE", // далёкое будущее
    )
    fun validatesDateBoundaries(date: String, expected: String) {
        val errors = ExpenseValidator.validate(input(date = LocalDate.parse(date)), today)

        if (expected == "NONE") {
            assertTrue(errors.isEmpty(), "Дата $date должна приниматься, получено: $errors")
        } else {
            assertTrue(
                errors.contains(ValidationError.valueOf(expected)),
                "Дата $date должна давать ошибку $expected, получено: $errors"
            )
        }
    }

    @Test
    @DisplayName("TC-M018: категория обязательна")
    fun requiresCategory() {
        val errors = ExpenseValidator.validate(input(categoryId = null), today)
        assertTrue(errors.contains(ValidationError.CATEGORY_MISSING))
    }

    @Test
    @DisplayName("TC-M019: заметка необязательна")
    fun allowsEmptyNote() {
        assertTrue(ExpenseValidator.isValid(input(note = ""), today))
    }

    @Tag("defect_M08")
    @Test
    @DisplayName("TC-M020: заметка ровно 200 символов принимается")
    fun acceptsNoteAtLimit() {
        val note = "я".repeat(ExpenseValidator.MAX_NOTE_LENGTH)
        assertTrue(
            ExpenseValidator.isValid(input(note = note), today),
            "Граница длины заметки включительна"
        )
    }

    @Tag("defect_M08")
    @DisplayName("TC-M021: заметка длиннее лимита отклоняется")
    @ParameterizedTest(name = "длина {0}")
    @ValueSource(ints = [201, 500, 2000])
    fun rejectsTooLongNote(length: Int) {
        val errors = ExpenseValidator.validate(input(note = "x".repeat(length)), today)
        assertTrue(
            errors.contains(ValidationError.NOTE_TOO_LONG),
            "Заметка длиной $length должна отклоняться на уровне формы, " +
                "иначе значение дойдёт до слоя данных и уронит приложение"
        )
    }

    @Tag("defect_M08")
    @Test
    @DisplayName("TC-M021: длинная заметка с эмодзи тоже отклоняется")
    fun rejectsTooLongNoteWithEmoji() {
        val note = "☕".repeat(150) + "кофе".repeat(20)
        val errors = ExpenseValidator.validate(input(note = note), today)
        assertTrue(errors.contains(ValidationError.NOTE_TOO_LONG))
    }

    @Test
    @DisplayName("Ошибки суммы транслируются в ошибки формы")
    fun mapsAmountErrors() {
        assertEquals(
            listOf(ValidationError.AMOUNT_EMPTY),
            ExpenseValidator.validate(input(amount = ""), today)
        )
        assertEquals(
            listOf(ValidationError.AMOUNT_NOT_POSITIVE),
            ExpenseValidator.validate(input(amount = "0"), today)
        )
        assertEquals(
            listOf(ValidationError.AMOUNT_TOO_LARGE),
            ExpenseValidator.validate(input(amount = "10000000"), today)
        )
    }

    @Test
    @DisplayName("Несколько нарушений возвращаются одновременно")
    fun reportsMultipleErrors() {
        val errors = ExpenseValidator.validate(
            input(amount = "", date = today.plusDays(5), categoryId = null), today
        )
        assertTrue(errors.contains(ValidationError.AMOUNT_EMPTY))
        assertTrue(errors.contains(ValidationError.DATE_IN_FUTURE))
        assertTrue(errors.contains(ValidationError.CATEGORY_MISSING))
        assertFalse(errors.contains(ValidationError.NOTE_TOO_LONG))
    }
}
