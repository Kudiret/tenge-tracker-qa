package io.tenge.tracker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.tenge.tracker.data.AppDatabase
import io.tenge.tracker.defects.Defects
import io.tenge.tracker.settings.SettingsStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before

/**
 * Общая подготовка инструментальных тестов.
 *
 * Перед каждым тестом база и настройки приводятся к чистому состоянию —
 * иначе тесты начинают зависеть от порядка выполнения, что на эмуляторе
 * проявляется как «плавающие» падения.
 */
abstract class BaseUiTest {

    protected val context: Context get() = ApplicationProvider.getApplicationContext()

    protected val device: UiDevice
        get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    protected lateinit var settings: SettingsStore

    @Before
    fun resetState() {
        settings = SettingsStore(context)
        settings.clear()

        val database = AppDatabase.get(context)
        runBlocking {
            database.expenseDao().deleteAll()
            database.categoryDao().insertAll(io.tenge.tracker.data.Category.DEFAULTS)
        }

        // Набор дефектов задаётся аргументом прогона:
        // ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.defects=M03
        val requested = InstrumentationRegistry.getArguments().getString("defects").orEmpty()
        Defects.codes = Defects.parse(requested)
    }

    @After
    fun clearDefects() {
        Defects.clear()
    }

    protected fun rotateToLandscape() {
        device.setOrientationLandscape()
        device.waitForIdle()
    }

    protected fun rotateToNatural() {
        device.setOrientationNatural()
        device.waitForIdle()
    }
}
