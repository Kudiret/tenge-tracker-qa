package io.tenge.tracker.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.tenge.tracker.R
import io.tenge.tracker.TengeApp
import io.tenge.tracker.databinding.ActivitySettingsBinding
import io.tenge.tracker.defects.Defects
import io.tenge.tracker.domain.Money
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val app = TengeApp.from(this)

        val limit = app.settings.monthlyLimitTiyin
        binding.inputLimit.setText(if (limit == 0L) "0" else Money.format(limit))
        binding.settingsDefects.text = "Активные дефекты: " + Defects.describe()

        binding.btnSaveLimit.setOnClickListener {
            val raw = binding.inputLimit.text.toString().trim()
            if (raw == "0" || raw.isEmpty()) {
                app.settings.monthlyLimitTiyin = 0L
                Toast.makeText(this, R.string.budget_no_limit, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            when (val parsed = Money.parse(raw)) {
                is Money.ParseResult.Success -> {
                    app.settings.monthlyLimitTiyin = parsed.tiyin
                    Toast.makeText(this, R.string.expense_saved, Toast.LENGTH_SHORT).show()
                    finish()
                }
                is Money.ParseResult.Failure -> Toast.makeText(
                    this, R.string.error_amount_not_a_number, Toast.LENGTH_SHORT
                ).show()
            }
        }

        binding.btnResetData.setOnClickListener {
            lifecycleScope.launch {
                app.repository.deleteAll()
                app.settings.monthlyLimitTiyin = 0L
                binding.inputLimit.setText("0")
                Toast.makeText(
                    this@SettingsActivity, R.string.data_reset, Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
