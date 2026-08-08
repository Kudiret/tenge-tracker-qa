package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/**
 * REQ-M010…REQ-M012 — месячный лимит.
 * Тест-кейсы TC-M030…TC-M037. Техника: таблица решений + границы.
 */
@DisplayName("Месячный лимит")
class BudgetRulesTest {

    @AfterEach
    fun tearDown() = Defects.reset()

    @Tag("defect_M05")
    @DisplayName("TC-M030…TC-M035: таблица решений по лимиту")
    @ParameterizedTest(name = "лимит {0}, потрачено {1} -> {2}")
    @CsvSource(
        // лимит,   потрачено, ожидаемый статус,        правило
        "0,         0,         NO_LIMIT",   // R1: лимит не задан
        "0,         500000,    NO_LIMIT",   // R1: лимит не задан, есть расходы
        "100000,    0,         WITHIN",     // R2: ничего не потрачено
        "100000,    99999,     WITHIN",     // R3: сразу под границей
        "100000,    100000,    WITHIN",     // R4: ровно лимит — граница в норме
        "100000,    100001,    EXCEEDED",   // R5: сразу за границей
        "100000,    300000,    EXCEEDED",   // R6: значительное превышение
    )
    fun decisionTable(limit: Long, spent: Long, expected: String) {
        assertEquals(
            BudgetStatus.valueOf(expected),
            BudgetRules.status(spent, limit),
            "Лимит $limit, потрачено $spent"
        )
    }

    @Tag("defect_M05")
    @Test
    @DisplayName("TC-M033: значение «ровно лимит» не считается превышением")
    fun exactLimitIsNotExceeded() {
        assertEquals(
            BudgetStatus.WITHIN,
            BudgetRules.status(spentTiyin = 100_000L, limitTiyin = 100_000L),
            "Потратить ровно лимит — это норма, а не превышение. " +
                "Классическая ошибка: >= вместо >"
        )
    }

    @DisplayName("TC-M012, TC-M037: доля израсходованного лимита")
    @ParameterizedTest(name = "лимит {0}, потрачено {1} -> {2} %")
    @CsvSource(
        "0,       50000,   0",     // лимита нет — процент не считается
        "100000,  0,       0",
        "100000,  50000,   50",
        "100000,  100000,  100",
        "100000,  250000,  250",
        "100,     1000000, 999",   // ограничение сверху
    )
    fun usagePercent(limit: Long, spent: Long, expected: Int) {
        assertEquals(expected, BudgetRules.usagePercent(spent, limit))
    }

    @DisplayName("Остаток лимита")
    @ParameterizedTest(name = "лимит {0}, потрачено {1} -> остаток {2}")
    @CsvSource(
        "0,       50000,  0",
        "100000,  30000,  70000",
        "100000,  100000, 0",
        "100000,  130000, -30000",
    )
    fun remaining(limit: Long, spent: Long, expected: Long) {
        assertEquals(expected, BudgetRules.remaining(spent, limit))
    }

    @Test
    @DisplayName("Отрицательный лимит трактуется как отсутствие лимита")
    fun negativeLimitMeansNoLimit() {
        assertEquals(BudgetStatus.NO_LIMIT, BudgetRules.status(1000L, -5000L))
    }
}
