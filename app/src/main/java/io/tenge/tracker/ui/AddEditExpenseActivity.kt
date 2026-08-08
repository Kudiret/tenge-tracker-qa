package io.tenge.tracker.ui

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.tenge.tracker.R
import io.tenge.tracker.TengeApp
import io.tenge.tracker.data.Category
import io.tenge.tracker.databinding.ActivityAddEditBinding
import io.tenge.tracker.defects.Defects
import io.tenge.tracker.domain.ExpenseInput
import io.tenge.tracker.domain.ExpenseValidator
import io.tenge.tracker.domain.Money
import io.tenge.tracker.domain.ValidationError
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeParseException

class AddEditExpenseActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddEditBinding
    private var categories: List<Category> = emptyList()
    private var expenseId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddEditBinding.inflate(layoutInflater)
        setContentView(binding.root)

        expenseId = intent.getLongExtra(EXTRA_EXPENSE_ID, 0L)
        title = getString(
            if (expenseId == 0L) R.string.title_add_expense else R.string.title_edit_expense
        )

        binding.inputDate.setText(LocalDate.now().toString())

        binding.btnDatePrev.setOnClickListener { shiftDate(-1) }
        binding.btnDateNext.setOnClickListener { shiftDate(1) }
        binding.btnCancel.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { save() }

        lifecycleScope.launch {
            val app = TengeApp.from(this@AddEditExpenseActivity)
            app.repository.ensureCategories()
            categories = app.repository.categories()

            binding.inputCategory.adapter = ArrayAdapter(
                this@AddEditExpenseActivity,
                android.R.layout.simple_spinner_dropdown_item,
                categories.map { it.emoji + " " + it.name },
            )

            if (expenseId != 0L) {
                app.repository.byId(expenseId)?.let { existing ->
                    binding.inputAmount.setText(Money.format(existing.amountTiyin))
                    binding.inputDate.setText(existing.date.toString())
                    binding.inputNote.setText(existing.note)
                    val index = categories.indexOfFirst { it.id == existing.categoryId }
                    if (index >= 0) binding.inputCategory.setSelection(index)
                }
            }
        }
    }

    /**
     * REQ-M040: введённые данные переживают поворот экрана.
     *
     * Дефект M03: состояние формы не сохраняется, и после поворота экрана
     * пользователь теряет введённое.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (Defects.active("M03")) {
            outState.clear()
            return
        }
        outState.putString(STATE_AMOUNT, binding.inputAmount.text.toString())
        outState.putString(STATE_DATE, binding.inputDate.text.toString())
        outState.putString(STATE_NOTE, binding.inputNote.text.toString())
        outState.putInt(STATE_CATEGORY, binding.inputCategory.selectedItemPosition)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        savedInstanceState.getString(STATE_AMOUNT)?.let { binding.inputAmount.setText(it) }
        savedInstanceState.getString(STATE_DATE)?.let { binding.inputDate.setText(it) }
        savedInstanceState.getString(STATE_NOTE)?.let { binding.inputNote.setText(it) }
        if (savedInstanceState.containsKey(STATE_CATEGORY)) {
            binding.inputCategory.setSelection(savedInstanceState.getInt(STATE_CATEGORY))
        }
    }

    private fun shiftDate(days: Long) {
        val current = parseDate() ?: LocalDate.now()
        binding.inputDate.setText(current.plusDays(days).toString())
    }

    private fun parseDate(): LocalDate? = try {
        LocalDate.parse(binding.inputDate.text.toString().trim())
    } catch (error: DateTimeParseException) {
        null
    }

    private fun save() {
        val date = parseDate()
        if (date == null) {
            showError(getString(R.string.error_date_too_old))
            return
        }

        val categoryIndex = binding.inputCategory.selectedItemPosition
        val categoryId = categories.getOrNull(categoryIndex)?.id

        val input = ExpenseInput(
            amount = binding.inputAmount.text.toString(),
            date = date,
            categoryId = categoryId,
            note = binding.inputNote.text.toString(),
        )

        val errors = ExpenseValidator.validate(input, LocalDate.now())
        if (errors.isNotEmpty()) {
            showError(message(errors.first()))
            return
        }

        val amount = (Money.parse(input.amount) as Money.ParseResult.Success).tiyin
        val repository = TengeApp.from(this).repository

        lifecycleScope.launch {
            if (expenseId == 0L) {
                repository.add(amount, categoryId!!, date, input.note)
            } else {
                repository.byId(expenseId)?.let { existing ->
                    repository.update(
                        existing.copy(
                            amountTiyin = amount,
                            categoryId = categoryId!!,
                            dateEpochDay = date.toEpochDay(),
                            note = input.note,
                        )
                    )
                }
            }
            Toast.makeText(
                this@AddEditExpenseActivity, R.string.expense_saved, Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    private fun showError(text: String) {
        binding.errorMessage.text = text
        binding.errorMessage.visibility = View.VISIBLE
    }

    private fun message(error: ValidationError): String = getString(
        when (error) {
            ValidationError.AMOUNT_EMPTY -> R.string.error_amount_empty
            ValidationError.AMOUNT_NOT_A_NUMBER -> R.string.error_amount_not_a_number
            ValidationError.AMOUNT_TOO_MANY_DECIMALS -> R.string.error_amount_too_many_decimals
            ValidationError.AMOUNT_NOT_POSITIVE -> R.string.error_amount_not_positive
            ValidationError.AMOUNT_TOO_LARGE -> R.string.error_amount_too_large
            ValidationError.DATE_IN_FUTURE -> R.string.error_date_in_future
            ValidationError.DATE_TOO_OLD -> R.string.error_date_too_old
            ValidationError.CATEGORY_MISSING -> R.string.error_category_missing
            ValidationError.NOTE_TOO_LONG -> R.string.error_note_too_long
        }
    )

    companion object {
        const val EXTRA_EXPENSE_ID = "expense_id"
        private const val STATE_AMOUNT = "state_amount"
        private const val STATE_DATE = "state_date"
        private const val STATE_NOTE = "state_note"
        private const val STATE_CATEGORY = "state_category"
    }
}
