package io.tenge.qa.pages;

import io.appium.java_client.android.AndroidDriver;
import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Page Object приложения Tenge Tracker.
 *
 * <p>Локаторы строятся по {@code resource-id} — именно поэтому приложение
 * написано на классических View, а не на Compose: у Compose-элементов
 * resource-id нет, и Appium приходится искать по тексту, что хрупко.
 */
public class TrackerScreens {

    private static final String PACKAGE = "io.tenge.tracker.debug";

    private final AndroidDriver driver;

    public TrackerScreens(AndroidDriver driver) {
        this.driver = driver;
    }

    private By id(String name) {
        return By.id(PACKAGE + ":id/" + name);
    }

    private WebElement find(String name) {
        return driver.findElement(id(name));
    }

    private List<WebElement> findAll(String name) {
        return driver.findElements(id(name));
    }

    // --- главный экран ----------------------------------------------------

    @Step("Открыть форму добавления расхода")
    public TrackerScreens tapAdd() {
        find("fab_add").click();
        return this;
    }

    public String total() {
        return find("total_value").getText();
    }

    public String budgetStatus() {
        return find("budget_status").getText();
    }

    public int expenseCount() {
        return findAll("expense_row").size();
    }

    public List<String> expenseAmounts() {
        return findAll("item_amount").stream()
                .map(WebElement::getText)
                .collect(Collectors.toList());
    }

    public boolean isEmptyStateVisible() {
        return !findAll("empty_state").isEmpty()
                && find("empty_state").isDisplayed();
    }

    @Step("Выбрать период: {period}")
    public TrackerScreens selectPeriod(String period) {
        find("btn_period_" + period).click();
        return this;
    }

    @Step("Удалить первый расход в списке")
    public TrackerScreens deleteFirstExpense() {
        findAll("item_delete").get(0).click();
        return this;
    }

    @Step("Отменить удаление")
    public TrackerScreens undoDelete() {
        driver.findElement(By.xpath("//*[@text='Вернуть']")).click();
        return this;
    }

    // --- форма расхода ----------------------------------------------------

    @Step("Заполнить форму: сумма={amount}, заметка={note}")
    public TrackerScreens fillExpense(String amount, String note) {
        WebElement amountField = find("input_amount");
        amountField.clear();
        amountField.sendKeys(amount);

        if (note != null) {
            WebElement noteField = find("input_note");
            noteField.clear();
            noteField.sendKeys(note);
        }
        return this;
    }

    @Step("Сдвинуть дату на {days} дней")
    public TrackerScreens shiftDate(int days) {
        String button = days > 0 ? "btn_date_next" : "btn_date_prev";
        for (int i = 0; i < Math.abs(days); i++) {
            find(button).click();
        }
        return this;
    }

    public String dateValue() {
        return find("input_date").getText();
    }

    public String amountValue() {
        return find("input_amount").getText();
    }

    public String noteValue() {
        return find("input_note").getText();
    }

    @Step("Сохранить расход")
    public TrackerScreens save() {
        find("btn_save").click();
        return this;
    }

    public String errorMessage() {
        List<WebElement> errors = findAll("error_message");
        return errors.isEmpty() ? "" : errors.get(0).getText();
    }

    public boolean isFormOpen() {
        return !findAll("input_amount").isEmpty();
    }
}
