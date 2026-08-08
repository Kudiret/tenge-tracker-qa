package io.tenge.tracker

import android.app.Application
import io.tenge.tracker.data.AppDatabase
import io.tenge.tracker.data.ExpenseRepository
import io.tenge.tracker.defects.Defects
import io.tenge.tracker.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TengeApp : Application() {

    lateinit var repository: ExpenseRepository
        private set

    lateinit var settings: SettingsStore
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        settings = SettingsStore(this)
        // Набор дефектов переживает перезапуск приложения — иначе его пришлось бы
        // выставлять заново после каждого убийства процесса в тестах.
        Defects.codes = Defects.parse(settings.defectCodes)

        val database = AppDatabase.get(this)
        repository = ExpenseRepository(database.expenseDao(), database.categoryDao())

        scope.launch { repository.ensureCategories() }
    }

    companion object {
        fun from(context: android.content.Context): TengeApp =
            context.applicationContext as TengeApp
    }
}
