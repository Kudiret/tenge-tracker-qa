package io.tenge.tracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.tenge.tracker.defects.Defects
import io.tenge.tracker.domain.Period
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * REQ-M021, REQ-M030, REQ-M031 — поведение слоя данных целиком:
 * итоги, удаление и отмена удаления.
 * Тест-кейсы TC-M047, TC-M050…TC-M055.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpenseRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: ExpenseRepository

    private val today: LocalDate = LocalDate.of(2026, 8, 8)

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ExpenseRepository(database.expenseDao(), database.categoryDao())
        repository.ensureCategories()
    }

    @After
    fun tearDown() {
        database.close()
        Defects.reset()
    }

    @Test
    fun `TC-M083 категории создаются один раз`() = runBlocking {
        repository.ensureCategories()
        repository.ensureCategories()

        assertEquals(7, repository.categories().size)
    }

    @Test
    fun `TC-M046 итог за период считается по данным базы`() = runBlocking {
        repository.add(10_000, 1L, today)
        repository.add(20_000, 2L, today)

        assertEquals(30_000L, repository.totalFor(Period.TODAY, today))
    }

    @Test
    fun `TC-M047 удалённый расход исчезает из списка и из итога`() = runBlocking {
        val kept = repository.add(10_000, 1L, today)
        val removed = repository.add(25_000, 1L, today)

        repository.delete(removed)

        val list = repository.listFor(Period.TODAY, today)
        assertEquals(listOf(kept), list.map { it.id })
        assertEquals(10_000L, repository.totalFor(Period.TODAY, today))
    }

    @Test
    fun `TC-M053 отмена удаления возвращает запись в базу`() = runBlocking {
        val id = repository.add(15_000, 1L, today)
        repository.delete(id)
        assertEquals(0, repository.activeCount())

        repository.undoDelete(id)

        assertFalse(
            "После отмены запись должна быть активна именно в базе, " +
                "иначе она исчезнет при следующем запуске приложения",
            repository.byId(id)!!.isDeleted
        )
        assertEquals(1, repository.activeCount())
    }

    @Test
    fun `TC-M055 итог после отмены удаления возвращается к прежнему значению`() = runBlocking {
        repository.add(10_000, 1L, today)
        val removed = repository.add(5_000, 1L, today)
        val before = repository.totalFor(Period.TODAY, today)

        repository.delete(removed)
        repository.undoDelete(removed)

        assertEquals(before, repository.totalFor(Period.TODAY, today))
    }

    @Test
    fun `TC-M054 отменённое удаление переживает пересоздание репозитория`() = runBlocking {
        val id = repository.add(9_000, 1L, today)
        repository.delete(id)
        repository.undoDelete(id)

        // имитация перезапуска приложения: новый репозиторий поверх той же базы
        val restarted = ExpenseRepository(database.expenseDao(), database.categoryDao())

        assertEquals(1, restarted.activeCount())
        assertEquals(9_000L, restarted.totalFor(Period.TODAY, today))
    }

    @Test
    fun `TC-M044 итог месяца не включает последний день предыдущего месяца`() = runBlocking {
        repository.add(99_000, 1L, LocalDate.of(2026, 7, 31))
        repository.add(1_000, 1L, LocalDate.of(2026, 8, 1))

        assertEquals(1_000L, repository.totalFor(Period.MONTH, today))
    }

    @Test
    fun `TC-M036 лимит считается по календарному месяцу`() = runBlocking {
        repository.add(50_000, 1L, LocalDate.of(2026, 7, 15))
        repository.add(30_000, 1L, LocalDate.of(2026, 8, 3))

        assertEquals(30_000L, repository.spentInMonthOf(today))
        assertEquals(50_000L, repository.spentInMonthOf(LocalDate.of(2026, 7, 20)))
    }

    @Test
    fun `TC-M021 слишком длинная заметка отвергается слоем данных`() = runBlocking {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.add(1_000, 1L, today, note = "x".repeat(201)) }
        }
        Unit
    }

    @Test
    fun `TC-M084 удаление всех данных очищает базу`() = runBlocking {
        repository.add(1_000, 1L, today)
        repository.add(2_000, 1L, today)

        repository.deleteAll()

        assertEquals(0, repository.activeCount())
        assertTrue(repository.listFor(Period.ALL, today).isEmpty())
    }

    @Test
    fun `TC-M048 пустой период даёт пустой список и нулевой итог`() = runBlocking {
        assertTrue(repository.listFor(Period.TODAY, today).isEmpty())
        assertEquals(0L, repository.totalFor(Period.TODAY, today))
    }
}
