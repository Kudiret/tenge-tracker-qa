package io.tenge.tracker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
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

    /**
     * Нажимает «Вернуть» в Snackbar.
     *
     * Snackbar показывается после завершения корутины, а Espresso о корутинах
     * не знает и не повторяет поиск элемента. UiAutomator умеет ждать появления,
     * поэтому именно он и используется — иначе тест «плавает» между версиями ОС.
     */
    protected fun tapUndoInSnackbar(timeoutMillis: Long = 5_000) {
        val undo = device.wait(Until.findObject(By.text("Вернуть")), timeoutMillis)
        requireNotNull(undo) { "Snackbar с кнопкой «Вернуть» не появился за $timeoutMillis мс" }
        undo.click()
        device.waitForIdle()
    }

    /**
     * Ждёт появления текста на экране.
     *
     * Список и итог перечитываются из базы в корутине; Espresso повторных
     * попыток не делает и проверяет значение слишком рано на медленных
     * эмуляторах. UiAutomator умеет ждать — это и убирает «плавающие» падения.
     */
    protected fun waitForText(text: String, timeoutMillis: Long = 5_000) {
        val appeared = device.wait(Until.hasObject(By.textContains(text)), timeoutMillis)
        check(appeared) { "Не дождались текста «$text» за $timeoutMillis мс" }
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
