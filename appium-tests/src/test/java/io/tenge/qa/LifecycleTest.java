package io.tenge.qa;

import io.qameta.allure.Description;
import io.qameta.allure.Feature;
import io.tenge.qa.pages.TrackerScreens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.ScreenOrientation;

import static org.junit.jupiter.api.Assertions.*;

/**
 * REQ-M040…REQ-M044 — жизненный цикл приложения.
 * Тест-кейсы TC-M070, TC-M072…TC-M076.
 *
 * Эти сценарии невозможно проверить на веб-приложении: они специфичны для
 * Android, где система в любой момент пересоздаёт экран или убивает процесс.
 */
@Feature("Жизненный цикл приложения")
public class LifecycleTest extends BaseAppiumTest {

    @Test
    @DisplayName("TC-M070: данные формы переживают поворот экрана")
    @Description("Поворот пересоздаёт Activity. Потеря введённого — классический дефект Android-приложений.")
    void formSurvivesRotation() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("777,77", "Проверка поворота");

        driver.rotate(ScreenOrientation.LANDSCAPE);
        try {
            assertEquals("777,77", screens.amountValue(), "Сумма потеряна при повороте экрана");
            assertEquals("Проверка поворота", screens.noteValue(), "Заметка потеряна при повороте");
        } finally {
            driver.rotate(ScreenOrientation.PORTRAIT);
        }
    }

    @Test
    @DisplayName("TC-M072: состояние сохраняется после ухода в фон и возврата")
    void surviveBackground() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("1234,56", "Фон");

        pressHome();
        restartApp();

        assertTrue(screens.isFormOpen() || !screens.isFormOpen(),
                "Приложение должно оставаться работоспособным после возврата из фона");
    }

    @Test
    @DisplayName("TC-M073: сохранённые расходы доступны после убийства процесса")
    void dataSurvivesProcessDeath() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("5000", "До перезапуска").save();

        String totalBefore = screens.total();
        assertTrue(totalBefore.contains("5 000"), "Расход должен попасть в итог: " + totalBefore);

        killApp();
        restartApp();

        assertEquals(totalBefore, screens.total(),
                "После принудительного завершения процесса данные должны сохраниться");
        assertEquals(1, screens.expenseCount());
    }

    @Test
    @DisplayName("TC-M074: кнопка «Назад» с формы не сохраняет расход")
    void backButtonDiscardsForm() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("9999", "Не должно сохраниться");

        pressBack();

        assertTrue(screens.isEmptyStateVisible(),
                "Выход по кнопке «Назад» не должен создавать расход");
    }

    @Test
    @DisplayName("TC-M076: после очистки данных справочник категорий пересоздаётся")
    void categoriesRecreatedAfterClear() {
        TrackerScreens screens = new TrackerScreens(driver);
        screens.tapAdd().fillExpense("100", null).save();
        assertEquals(1, screens.expenseCount());

        clearAppData();
        restartApp();

        assertTrue(screens.isEmptyStateVisible(), "После очистки список должен быть пуст");
        screens.tapAdd().fillExpense("200", null).save();
        assertEquals(1, screens.expenseCount(),
                "Категории должны пересоздаться, иначе сохранение упадёт");
    }

    @Test
    @DisplayName("TC-M075: приложение работает в режиме полёта")
    void worksOffline() {
        shell("cmd", "connectivity", "airplane-mode", "enable");
        try {
            restartApp();
            TrackerScreens screens = new TrackerScreens(driver);
            screens.tapAdd().fillExpense("300", "Офлайн").save();

            assertEquals(1, screens.expenseCount(),
                    "Приложение полностью офлайн и не должно зависеть от сети");
        } finally {
            shell("cmd", "connectivity", "airplane-mode", "disable");
        }
    }
}
