package io.tenge.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<Category>)

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun all(): List<Category>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface ExpenseDao {

    @Insert
    suspend fun insert(expense: Expense): Long

    @Update
    suspend fun update(expense: Expense)

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun byId(id: Long): Expense?

    /** Активные расходы за период, новые сверху. */
    @Query(
        """
        SELECT * FROM expenses
        WHERE isDeleted = 0
          AND dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY dateEpochDay DESC, id DESC
        """
    )
    suspend fun inRange(fromEpochDay: Long, toEpochDay: Long): List<Expense>

    /** Все записи периода, включая удалённые — используется в проверках целостности. */
    @Query(
        """
        SELECT * FROM expenses
        WHERE dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY dateEpochDay DESC, id DESC
        """
    )
    suspend fun inRangeIncludingDeleted(fromEpochDay: Long, toEpochDay: Long): List<Expense>

    @Query(
        """
        SELECT e.id AS id, e.amountTiyin AS amountTiyin, e.categoryId AS categoryId,
               c.name AS categoryName, c.emoji AS categoryEmoji,
               e.dateEpochDay AS dateEpochDay, e.note AS note, e.isDeleted AS isDeleted
        FROM expenses e
        JOIN categories c ON c.id = e.categoryId
        WHERE e.isDeleted = 0
          AND e.dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
          AND (:categoryId IS NULL OR e.categoryId = :categoryId)
        ORDER BY e.dateEpochDay DESC, e.id DESC
        """
    )
    suspend fun withCategory(
        fromEpochDay: Long,
        toEpochDay: Long,
        categoryId: Long?,
    ): List<ExpenseWithCategory>

    /** Сумма активных расходов за период; NULL превращается в 0. */
    @Query(
        """
        SELECT COALESCE(SUM(amountTiyin), 0) FROM expenses
        WHERE isDeleted = 0 AND dateEpochDay BETWEEN :fromEpochDay AND :toEpochDay
        """
    )
    suspend fun sumInRange(fromEpochDay: Long, toEpochDay: Long): Long

    @Query("UPDATE expenses SET isDeleted = 1 WHERE id = :id")
    suspend fun softDelete(id: Long)

    @Query("UPDATE expenses SET isDeleted = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM expenses WHERE isDeleted = 0")
    suspend fun activeCount(): Int
}
