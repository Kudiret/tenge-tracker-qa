package io.tenge.tracker

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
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
 * REQ-M010 — отображение состояния месячного лимита.
 * Тест-кейсы TC-M030, TC-M033, TC-M034.
 */
@RunWith(AndroidJUnit4::class)
class BudgetLimitTest : BaseUiTest() {

    private fun spend(amountTiyin: Long) = runBlocking {
        val database = AppDatabase.get(context)
        ExpenseRepository(database.expenseDao(), database.categoryDao())
            .add(amountTiyin, categoryId = 1L, date = LocalDate.now())
    }

    @Test
    fun TC_M030_без_лимита_показывается_соответствующий_статус() {
        settings.monthlyLimitTiyin = 0L
        spend(50_000)

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.budget_status)).check(matches(withText(R.string.budget_no_limit)))
        }
    }

    @Test
    fun TC_M033_расход_ровно_по_лимиту_не_считается_превышением() {
        settings.monthlyLimitTiyin = 100_000L
        spend(100_000)

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.budget_status))
                .check(matches(withText(containsString("В пределах лимита"))))
        }
    }

    @Test
    fun TC_M034_превышение_лимита_показывает_предупреждение() {
        settings.monthlyLimitTiyin = 100_000L
        spend(100_001)

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.budget_status))
                .check(matches(withText(containsString("Лимит превышен"))))
        }
    }
}
