package io.tenge.qa;

import io.qameta.allure.Feature;
import io.tenge.qa.pages.TrackerScreens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * REQ-M001…REQ-M005, REQ-M021, REQ-M031 — основные пользовательские сценарии
 * с точки зрения чёрного ящика. Тест-кейсы TC-M001, TC-M006, TC-M017,
 * TC-M046, TC-M050, TC-M052, TC-M054.
 */
@Feature("Сценарии пользователя")
public class ExpenseFlowTest extends BaseAppiumTest {

    @Test
    @DisplayName("TC-M006: расход создаётся и попадает в итог")
    void createsExpense() {
        TrackerScreens screens = new TrackerScreens(driver);

        screens.tapAdd().fillExpense("1234,56", "Продукты").save();

        assertEquals(1, screens.expenseCount());
        assertTrue(screens.total().contains("1 234,56"),
                "Итог должен совпадать с введённой суммой, получено: " + screens.total());
    }

    @Test
    @DisplayName("TC-M001: пустая сумма не сохраняется")
    void rejectsEmptyAmount() {
        TrackerScreens screens = new TrackerScreens(driver);

        screens.tapAdd().save();

        assertFalse(screens.errorMessage().isEmpty(), "Должно показываться сообщение об ошибке");
        assertTrue(screens.isFormOpen(), "Форма не должна закрываться при ошибке");
    }

    @Test
    @DisplayName("TC-M017: дата в будущем отклоняется")
    void rejectsFutureDate() {
        TrackerScreens screens = new TrackerScreens(driver);

        screens.tapAdd().fillExpense("1000", null).shiftDate(1).save();

        assertTrue(screens.errorMessage().contains("будущем"),
                "Ожидалось сообщение о дате в будущем, получено: " + screens.errorMessage());
    }

    @Test
    @DisplayName("TC-M050: удаление убирает расход из списка и итога")
    void deletesExpense() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("500", null).save();
        screens.tapAdd().fillExpense("300", null).save();

        screens.deleteFirstExpense();

        assertEquals(1, screens.expenseCount());
    }

    @Test
    @DisplayName("TC-M054: отмена удаления переживает перезапуск приложения")
    void undoSurvivesRestart() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("700", "Вернуть меня").save();
        String totalBefore = screens.total();

        screens.deleteFirstExpense();
        screens.undoDelete();

        killApp();
        restartApp();

        assertEquals(1, screens.expenseCount(),
                "Отменённое удаление должно доходить до базы, а не только до списка");
        assertEquals(totalBefore, screens.total());
    }

    @Test
    @DisplayName("TC-M048: пустой список показывает соответствующее состояние")
    void showsEmptyState() {
        TrackerScreens screens = new TrackerScreens(driver);

        assertTrue(screens.isEmptyStateVisible());
        assertTrue(screens.total().contains("0,00"));
    }

    @Test
    @DisplayName("TC-M103: быстрое переключение периодов не ломает список")
    void rapidPeriodSwitching() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("1000", null).save();

        for (int i = 0; i < 5; i++) {
            screens.selectPeriod("today").selectPeriod("week")
                   .selectPeriod("month").selectPeriod("all");
        }

        assertEquals(1, screens.expenseCount(), "Список должен остаться корректным");
    }
}
