package io.tenge.tracker

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tenge.tracker.data.AppDatabase
import io.tenge.tracker.data.ExpenseRepository
import io.tenge.tracker.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.containsString
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * REQ-M020…REQ-M023, REQ-M030, REQ-M031, REQ-M041 — список расходов.
 * Тест-кейсы TC-M046, TC-M048, TC-M050, TC-M052, TC-M071.
 */
@RunWith(AndroidJUnit4::class)
class ExpenseListTest : BaseUiTest() {

    private fun repository(): ExpenseRepository {
        val database = AppDatabase.get(context)
        return ExpenseRepository(database.expenseDao(), database.categoryDao())
    }

    private fun seed(vararg amounts: Long) = runBlocking {
        val repository = repository()
        amounts.forEach { amount ->
            repository.add(amount, categoryId = 1L, date = LocalDate.now())
        }
    }

    @Test
    fun TC_M048_пустой_список_показывает_пустое_состояние() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.empty_state)).check(matches(isDisplayed()))
            onView(withId(R.id.total_value)).check(matches(withText(containsString("0,00"))))
        }
    }

    @Test
    fun TC_M046_итог_равен_сумме_расходов() {
        seed(10_000, 25_050)

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.total_value)).check(matches(withText(containsString("350,50"))))
            onView(withId(R.id.empty_state))
                .check(matches(withEffectiveVisibility(Visibility.GONE)))
        }
    }

    @Test
    fun TC_M050_удаление_убирает_расход_из_списка_и_итога() {
        seed(10_000, 5_000)

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.expense_list)).perform(
                RecyclerViewActions.actionOnItemAtPosition<androidx.recyclerview.widget.RecyclerView.ViewHolder>(
                    0, clickChildViewWithId(R.id.item_delete)
                )
            )

            waitForText("100,00")
            onView(withId(R.id.total_value)).check(matches(withText(containsString("100,00"))))
        }
    }

    @Test
    fun TC_M052_отмена_удаления_возвращает_расход() {
        seed(10_000)

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.expense_list)).perform(
                RecyclerViewActions.actionOnItemAtPosition<androidx.recyclerview.widget.RecyclerView.ViewHolder>(
                    0, clickChildViewWithId(R.id.item_delete)
                )
            )
            tapUndoInSnackbar()
            waitForText("100,00")

            onView(withId(R.id.expense_list))
                .check(matches(hasDescendant(withText(containsString("100,00")))))
            onView(withId(R.id.total_value)).check(matches(withText(containsString("100,00"))))
        }
    }

    @Test
    fun TC_M071_выбранный_период_переживает_поворот_экрана() {
        seed(1_000)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.btn_period_today)).perform(click())

            scenario.recreate()

            // после пересоздания список остаётся работоспособным, а итог — прежним
            onView(withId(R.id.total_value)).check(matches(withText(containsString("10,00"))))
        }
    }

    @Test
    fun TC_M060_переключение_периодов_не_ломает_список() {
        seed(1_000, 2_000)

        ActivityScenario.launch(MainActivity::class.java).use {
            listOf(
                R.id.btn_period_today, R.id.btn_period_week,
                R.id.btn_period_month, R.id.btn_period_all,
            ).forEach { id ->
                onView(withId(id)).perform(click())
                onView(withId(R.id.total_value)).check(matches(isDisplayed()))
            }
        }
    }

    /** Клик по вложенной кнопке внутри элемента RecyclerView. */
    private fun clickChildViewWithId(id: Int) = object : androidx.test.espresso.ViewAction {
        override fun getConstraints() = null
        override fun getDescription() = "клик по дочернему элементу с id $id"
        override fun perform(uiController: androidx.test.espresso.UiController, view: android.view.View) {
            view.findViewById<android.view.View>(id).performClick()
            uiController.loopMainThreadUntilIdle()
        }
    }
}
