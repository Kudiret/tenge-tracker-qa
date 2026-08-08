package io.tenge.tracker

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.clearText
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tenge.tracker.ui.AddEditExpenseActivity
import androidx.test.core.app.ActivityScenario
import io.tenge.tracker.data.AppDatabase
import io.tenge.tracker.data.ExpenseRepository
import io.tenge.tracker.domain.Period
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.containsString
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * REQ-M001…REQ-M005, REQ-M040 — форма расхода на эмуляторе.
 * Тест-кейсы TC-M001, TC-M006, TC-M016, TC-M017, TC-M070.
 */
@RunWith(AndroidJUnit4::class)
class AddExpenseTest : BaseUiTest() {

    private fun launchForm(): ActivityScenario<AddEditExpenseActivity> =
        ActivityScenario.launch(AddEditExpenseActivity::class.java)

    @Test
    fun TC_M001_пустая_сумма_показывает_ошибку() {
        launchForm().use {
            onView(withId(R.id.btn_save)).perform(click())

            onView(withId(R.id.error_message))
                .check(matches(isDisplayed()))
                .check(matches(withText(R.string.error_amount_empty)))
        }
    }

    @Test
    fun TC_M017_дата_в_будущем_показывает_ошибку() {
        launchForm().use {
            onView(withId(R.id.input_amount)).perform(replaceText("1000"), closeSoftKeyboard())
            onView(withId(R.id.btn_date_next)).perform(click())
            onView(withId(R.id.btn_save)).perform(click())

            onView(withId(R.id.error_message))
                .check(matches(isDisplayed()))
                .check(matches(withText(R.string.error_date_in_future)))
        }
    }

    @Test
    fun TC_M016_расход_за_сегодня_сохраняется() {
        // Форму намеренно не закрываем через use: после сохранения Activity
        // завершается сама, и обращение к ней уже невозможно. Результат
        // проверяем по сохранённым данным — это и есть ожидаемый эффект действия.
        launchForm()

        onView(withId(R.id.input_amount)).perform(replaceText("1234,56"), closeSoftKeyboard())
        onView(withId(R.id.input_note)).perform(replaceText("Кофе"), closeSoftKeyboard())
        onView(withId(R.id.btn_save)).perform(click())

        val database = AppDatabase.get(context)
        val repository = ExpenseRepository(database.expenseDao(), database.categoryDao())
        val saved = runBlocking { repository.listFor(Period.ALL, LocalDate.now()) }

        assertEquals("Расход должен быть сохранён", 1, saved.size)
        assertEquals("Копейки не должны теряться", 123456L, saved[0].amountTiyin)
        assertEquals("Кофе", saved[0].note)
    }

    /**
     * TC-M070, REQ-M040 — ключевой мобильный сценарий: пересоздание Activity
     * при повороте экрана не должно терять введённые данные.
     */
    @Test
    fun TC_M070_данные_формы_переживают_поворот_экрана() {
        launchForm().use { scenario ->
            onView(withId(R.id.input_amount)).perform(replaceText("777,77"), closeSoftKeyboard())
            onView(withId(R.id.input_note)).perform(replaceText("Проверка поворота"), closeSoftKeyboard())

            scenario.recreate()

            onView(withId(R.id.input_amount)).check(matches(withText("777,77")))
            onView(withId(R.id.input_note)).check(matches(withText("Проверка поворота")))
        }
    }

    @Test
    fun TC_M070_дата_переживает_поворот_экрана() {
        launchForm().use { scenario ->
            val expected = LocalDate.now().minusDays(3).toString()
            onView(withId(R.id.input_date)).perform(clearText(), replaceText(expected), closeSoftKeyboard())

            scenario.recreate()

            onView(withId(R.id.input_date)).check(matches(withText(expected)))
        }
    }

    @Test
    fun TC_M010_три_знака_после_запятой_отклоняются() {
        launchForm().use {
            onView(withId(R.id.input_amount)).perform(replaceText("1,005"), closeSoftKeyboard())
            onView(withId(R.id.btn_save)).perform(click())

            onView(withId(R.id.error_message))
                .check(matches(withText(R.string.error_amount_too_many_decimals)))
        }
    }

    @Test
    fun TC_M008_сумма_выше_максимума_отклоняется() {
        launchForm().use {
            onView(withId(R.id.input_amount)).perform(replaceText("10000000"), closeSoftKeyboard())
            onView(withId(R.id.btn_save)).perform(click())

            onView(withId(R.id.error_message))
                .check(matches(withText(R.string.error_amount_too_large)))
        }
    }

    @Test
    fun TC_M021_слишком_длинная_заметка_не_роняет_приложение() {
        launchForm().use {
            onView(withId(R.id.input_amount)).perform(replaceText("500"), closeSoftKeyboard())
            onView(withId(R.id.input_note))
                .perform(replaceText("я".repeat(250)), closeSoftKeyboard())
            onView(withId(R.id.btn_save)).perform(click())

            onView(withId(R.id.error_message))
                .check(matches(isDisplayed()))
                .check(matches(withText(containsString("200"))))
        }
    }
}
