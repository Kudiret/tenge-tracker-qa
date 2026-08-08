package io.tenge.tracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** Справочник категорий расходов. */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: Long,
    val name: String,
    val emoji: String,
) {
    companion object {
        /** Категории по умолчанию — создаются при первом запуске. */
        val DEFAULTS: List<Category> = listOf(
            Category(1, "Продукты", "🛒"),
            Category(2, "Транспорт", "🚌"),
            Category(3, "Кафе", "☕"),
            Category(4, "Жильё", "🏠"),
            Category(5, "Здоровье", "💊"),
            Category(6, "Развлечения", "🎬"),
            Category(7, "Прочее", "📦"),
        )
    }
}

/**
 * Расход. Сумма хранится в тиынах целым числом, дата — днём эпохи.
 *
 * Удаление мягкое ([isDeleted]) — это нужно для отмены удаления (REQ-M030).
 */
@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        )
    ],
    indices = [Index("categoryId"), Index("dateEpochDay"), Index("isDeleted")],
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "amountTiyin") val amountTiyin: Long,
    @ColumnInfo(name = "categoryId") val categoryId: Long,
    @ColumnInfo(name = "dateEpochDay") val dateEpochDay: Long,
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "isDeleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "createdAtMillis") val createdAtMillis: Long = 0L,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(dateEpochDay)

    companion object {
        fun of(
            amountTiyin: Long,
            categoryId: Long,
            date: LocalDate,
            note: String = "",
            id: Long = 0,
            isDeleted: Boolean = false,
            createdAtMillis: Long = 0L,
        ): Expense = Expense(
            id = id,
            amountTiyin = amountTiyin,
            categoryId = categoryId,
            dateEpochDay = date.toEpochDay(),
            note = note,
            isDeleted = isDeleted,
            createdAtMillis = createdAtMillis,
        )
    }
}

/** Расход вместе с названием категории — для отображения в списке. */
data class ExpenseWithCategory(
    val id: Long,
    val amountTiyin: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryEmoji: String,
    val dateEpochDay: Long,
    val note: String,
    val isDeleted: Boolean,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(dateEpochDay)
}
