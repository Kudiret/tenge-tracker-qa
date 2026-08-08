package io.tenge.tracker.ui

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.tenge.tracker.R
import io.tenge.tracker.TengeApp
import io.tenge.tracker.databinding.ActivityStatsBinding
import io.tenge.tracker.domain.BudgetRules
import io.tenge.tracker.domain.BudgetStatus
import io.tenge.tracker.domain.Money
import io.tenge.tracker.domain.Period
import io.tenge.tracker.domain.Periods
import io.tenge.tracker.domain.Totals
import kotlinx.coroutines.launch
import java.time.LocalDate

class StatsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStatsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStatsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val app = TengeApp.from(this)
        val today = LocalDate.now()
        val range = Periods.range(Period.MONTH, today)

        lifecycleScope.launch {
            val items = app.repository.listFor(Period.MONTH, today)
            val total = app.repository.totalFor(Period.MONTH, today)
            val limit = app.settings.monthlyLimitTiyin

            binding.statsTotal.text = Money.formatWithCurrency(total)
            binding.statsPeriod.text = range.from.toString() + " — " + range.to.toString()
            binding.statsCount.text = getString(R.string.stats_count) + " " + items.size
            binding.statsAverage.text = getString(R.string.stats_average) + " " +
                Money.formatWithCurrency(if (items.isEmpty()) 0 else total / items.size)

            binding.statsBudgetStatus.text = when (BudgetRules.status(total, limit)) {
                BudgetStatus.NO_LIMIT -> getString(R.string.budget_no_limit)
                BudgetStatus.WITHIN -> getString(R.string.budget_within)
                BudgetStatus.EXCEEDED -> getString(R.string.budget_exceeded)
            }
            binding.statsBudgetProgress.progress =
                BudgetRules.usagePercent(total, limit).coerceAtMost(100)

            binding.statsEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            renderCategories(items)
        }
    }

    private fun renderCategories(items: List<io.tenge.tracker.data.ExpenseWithCategory>) {
        binding.statsCategories.removeAllViews()

        val names = items.associate { it.categoryId to (it.categoryEmoji + " " + it.categoryName) }
        val totals = Totals.byCategory(
            items.map {
                io.tenge.tracker.data.Expense.of(
                    amountTiyin = it.amountTiyin,
                    categoryId = it.categoryId,
                    date = it.date,
                )
            }
        )

        totals.forEach { entry ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 12, 0, 12)
                tag = "category_row_" + entry.categoryId
            }
            row.addView(TextView(this).apply {
                text = names[entry.categoryId] ?: ("Категория " + entry.categoryId)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(this).apply {
                text = Money.formatWithCurrency(entry.totalTiyin)
                gravity = Gravity.END
                contentDescription = "category_total_" + entry.categoryId
            })
            binding.statsCategories.addView(row)
        }
    }
}
