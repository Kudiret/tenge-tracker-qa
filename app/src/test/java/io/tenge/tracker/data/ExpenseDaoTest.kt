package io.tenge.tracker.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.tenge.tracker.defects.Defects
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * REQ-M050…REQ-M053 — целостность данных в SQLite.
 * Тест-кейсы TC-M049, TC-M081…TC-M085.
 *
 * Robolectric поднимает настоящую SQLite в памяти на JVM, поэтому проверки
 * работают локально без эмулятора.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpenseDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var expenseDao: ExpenseDao
    private lateinit var categoryDao: CategoryDao

    private val today: LocalDate = LocalDate.of(2026, 8, 8)

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        expenseDao = database.expenseDao()
        categoryDao = database.categoryDao()
        categoryDao.insertAll(Category.DEFAULTS)
    }

    @After
    fun tearDown() {
        database.close()
        Defects.reset()
    }

    private suspend fun add(
        amount: Long,
        date: LocalDate = today,
        categoryId: Long = 1L,
        note: String = "",
    ): Long = expenseDao.insert(
        Expense.of(amountTiyin = amount, categoryId = categoryId, date = date, note = note)
    )

    @Test
    fun `TC-M083 справочник категорий содержит семь записей`() = runBlocking {
        assertEquals(7, categoryDao.count())
        assertEquals(7, categoryDao.all().size)
    }

    @Test
    fun `TC-M085 сумма пустого периода равна нулю а не NULL`() = runBlocking {
        val sum = expenseDao.sumInRange(today.toEpochDay(), today.toEpochDay())
        assertEquals(0L, sum)
    }

    @Test
    fun `TC-M081 сумма за период совпадает с суммой добавленных расходов`() = runBlocking {
        add(10_000)
        add(25_050)
        add(1)

        val sum = expenseDao.sumInRange(today.toEpochDay(), today.toEpochDay())

        assertEquals(35_051L, sum)
    }

    @Test
    fun `TC-M080 копейки сохраняются в базе без потерь`() = runBlocking {
        add(10)
        add(20)

        assertEquals(30L, expenseDao.sumInRange(today.toEpochDay(), today.toEpochDay()))
    }

    @Test
    fun `TC-M044 расход прошлого месяца не попадает в диапазон текущего`() = runBlocking {
        val lastDayOfJuly = LocalDate.of(2026, 7, 31)
        add(99_000, date = lastDayOfJuly)
        add(1_000, date = LocalDate.of(2026, 8, 1))

        val august = expenseDao.sumInRange(
            LocalDate.of(2026, 8, 1).toEpochDay(),
            LocalDate.of(2026, 8, 31).toEpochDay(),
        )

        assertEquals("Июльский расход не должен попадать в август", 1_000L, august)
    }

    @Test
    fun `TC-M051 удаление мягкое запись остаётся в базе`() = runBlocking {
        val id = add(5_000)

        expenseDao.softDelete(id)

        val stored = expenseDao.byId(id)
        assertNotNull("Запись не должна физически удаляться", stored)
        assertTrue("Запись должна быть помечена удалённой", stored!!.isDeleted)
        assertEquals(0, expenseDao.activeCount())
    }

    @Test
    fun `TC-M047 удалённый расход не входит в сумму периода`() = runBlocking {
        add(10_000)
        val deleted = add(25_000)
        add(5_000)

        expenseDao.softDelete(deleted)

        assertEquals(15_000L, expenseDao.sumInRange(today.toEpochDay(), today.toEpochDay()))
    }

    @Test
    fun `TC-M053 восстановление возвращает запись в активные`() = runBlocking {
        val id = add(7_000)
        expenseDao.softDelete(id)

        expenseDao.restore(id)

        assertEquals(false, expenseDao.byId(id)!!.isDeleted)
        assertEquals(1, expenseDao.activeCount())
        assertEquals(7_000L, expenseDao.sumInRange(today.toEpochDay(), today.toEpochDay()))
    }

    @Test
    fun `TC-M049 список отсортирован по дате и id по убыванию`() = runBlocking {
        add(100, date = today.minusDays(2))
        val sameDayFirst = add(200, date = today)
        val sameDaySecond = add(300, date = today)
        add(400, date = today.minusDays(1))

        val items = expenseDao.inRange(today.minusDays(10).toEpochDay(), today.toEpochDay())

        assertEquals(listOf(sameDaySecond, sameDayFirst), items.take(2).map { it.id })
        val dates = items.map { it.dateEpochDay }
        assertEquals(dates.sortedDescending(), dates)
    }

    @Test
    fun `TC-M082 расход не может ссылаться на несуществующую категорию`() = runBlocking {
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { add(1_000, categoryId = 999L) }
        }
        Unit
    }

    @Test
    fun `TC-M022 кириллица и эмодзи в заметке сохраняются без искажений`() = runBlocking {
        val note = "Кофе ☕ у дома, сдача 50 ₸"
        val id = add(1_500, note = note)

        assertEquals(note, expenseDao.byId(id)!!.note)
    }

    @Test
    fun `TC-M020 заметка длиной ровно 200 символов сохраняется целиком`() = runBlocking {
        val note = "я".repeat(200)
        val id = add(1_000, note = note)

        assertEquals(200, expenseDao.byId(id)!!.note.length)
    }

    @Test
    fun `объединение с категориями возвращает название и эмодзи`() = runBlocking {
        add(1_000, categoryId = 3L)

        val items = expenseDao.withCategory(
            today.toEpochDay(), today.toEpochDay(), categoryId = null
        )

        assertEquals(1, items.size)
        assertEquals("Кафе", items[0].categoryName)
        assertEquals("☕", items[0].categoryEmoji)
    }

    @Test
    fun `фильтр по категории оставляет только её расходы`() = runBlocking {
        add(1_000, categoryId = 1L)
        add(2_000, categoryId = 2L)

        val items = expenseDao.withCategory(today.toEpochDay(), today.toEpochDay(), categoryId = 2L)

        assertEquals(1, items.size)
        assertEquals(2_000L, items[0].amountTiyin)
    }

    @Test
    fun `TC-M084 удаление всех данных очищает таблицу расходов`() = runBlocking {
        add(1_000)
        add(2_000)

        expenseDao.deleteAll()

        assertEquals(0, expenseDao.activeCount())
        assertEquals(0L, expenseDao.sumInRange(today.minusDays(30).toEpochDay(), today.toEpochDay()))
    }
}
