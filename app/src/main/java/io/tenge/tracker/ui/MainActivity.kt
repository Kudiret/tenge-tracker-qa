package io.tenge.tracker.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import io.tenge.tracker.R
import io.tenge.tracker.TengeApp
import io.tenge.tracker.databinding.ActivityMainBinding
import io.tenge.tracker.defects.Defects
import io.tenge.tracker.domain.BudgetRules
import io.tenge.tracker.domain.BudgetStatus
import io.tenge.tracker.domain.Money
import io.tenge.tracker.domain.Period
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: ExpenseAdapter

    private var period: Period = Period.MONTH

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        savedInstanceState?.getString(STATE_PERIOD)?.let { period = Period.valueOf(it) }

        adapter = ExpenseAdapter(
            onClick = { item ->
                startActivity(
                    Intent(this, AddEditExpenseActivity::class.java)
                        .putExtra(AddEditExpenseActivity.EXTRA_EXPENSE_ID, item.id)
                )
            },
            onDelete = { item -> deleteWithUndo(item.id) },
        )
        binding.expenseList.layoutManager = LinearLayoutManager(this)
        binding.expenseList.adapter = adapter

        binding.btnPeriodToday.setOnClickListener { switchPeriod(Period.TODAY) }
        binding.btnPeriodWeek.setOnClickListener { switchPeriod(Period.WEEK) }
        binding.btnPeriodMonth.setOnClickListener { switchPeriod(Period.MONTH) }
        binding.btnPeriodAll.setOnClickListener { switchPeriod(Period.ALL) }

        binding.fabAdd.setOnClickListener {
            startActivity(Intent(this, AddEditExpenseActivity::class.java))
        }
        binding.btnStats.setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PERIOD, period.name)
    }

    override fun onResume() {
        super.onResume()
        showDefectsBanner()
        reload()
    }

    private fun switchPeriod(next: Period) {
        period = next
        reload()
    }

    private fun reload() {
        val app = TengeApp.from(this)
        val today = LocalDate.now()

        lifecycleScope.launch {
            app.repository.ensureCategories()

            val items = app.repository.listFor(period, today)
            adapter.submitList(items)
            binding.emptyState.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE

            val total = app.repository.totalFor(period, today)
            binding.totalValue.text = Money.formatWithCurrency(total)

            val limit = app.settings.monthlyLimitTiyin
            val spentThisMonth = app.repository.spentInMonthOf(today)
            binding.budgetStatus.text = when (BudgetRules.status(spentThisMonth, limit)) {
                BudgetStatus.NO_LIMIT -> getString(R.string.budget_no_limit)
                BudgetStatus.WITHIN -> getString(R.string.budget_within) +
                    " (" + BudgetRules.usagePercent(spentThisMonth, limit) + " %)"
                BudgetStatus.EXCEEDED -> getString(R.string.budget_exceeded) +
                    " (" + BudgetRules.usagePercent(spentThisMonth, limit) + " %)"
            }
        }
    }

    /** REQ-M030: удаление с возможностью отмены в течение показа Snackbar. */
    private fun deleteWithUndo(expenseId: Long) {
        val repository = TengeApp.from(this).repository
        lifecycleScope.launch {
            repository.delete(expenseId)
            reload()

            Snackbar.make(binding.root, R.string.expense_deleted, Snackbar.LENGTH_LONG)
                .setAction(R.string.action_undo) {
                    lifecycleScope.launch {
                        repository.undoDelete(expenseId)
                        reload()
                    }
                }
                .show()
        }
    }

    private fun showDefectsBanner() {
        if (Defects.codes.isEmpty()) {
            binding.defectsBanner.visibility = View.GONE
        } else {
            binding.defectsBanner.visibility = View.VISIBLE
            binding.defectsBanner.text = "Сборка с дефектами: " + Defects.describe()
        }
    }

    private companion object {
        const val STATE_PERIOD = "state_period"
    }
}
