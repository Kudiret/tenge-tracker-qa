package io.tenge.tracker.domain

import io.tenge.tracker.defects.Defects

/** Состояние месячного бюджета. Требование REQ-M010. */
enum class BudgetStatus {
    /** Лимит не задан (значение 0). */
    NO_LIMIT,

    /** Расходы в пределах лимита. */
    WITHIN,

    /** Лимит превышен — показываем предупреждение. */
    EXCEEDED,
}

object BudgetRules {

    /**
     * Таблица решений по лимиту (REQ-M010):
     *
     * | Лимит | Потрачено | Результат   |
     * |-------|-----------|-------------|
     * | 0     | любое     | NO_LIMIT    |
     * | > 0   | < лимита  | WITHIN      |
     * | > 0   | = лимиту  | WITHIN      | ← граница входит в норму
     * | > 0   | > лимита  | EXCEEDED    |
     *
     * Дефект M05: граничное значение «ровно лимит» ошибочно считается превышением.
     */
    fun status(spentTiyin: Long, limitTiyin: Long): BudgetStatus {
        if (limitTiyin <= 0L) return BudgetStatus.NO_LIMIT
        val exceeded = if (Defects.active("M05")) {
            spentTiyin >= limitTiyin
        } else {
            spentTiyin > limitTiyin
        }
        return if (exceeded) BudgetStatus.EXCEEDED else BudgetStatus.WITHIN
    }

    /** Доля израсходованного лимита в процентах, ограниченная сверху 999 %. */
    fun usagePercent(spentTiyin: Long, limitTiyin: Long): Int {
        if (limitTiyin <= 0L) return 0
        val percent = (spentTiyin * 100.0 / limitTiyin).toInt()
        return percent.coerceIn(0, 999)
    }

    fun remaining(spentTiyin: Long, limitTiyin: Long): Long {
        if (limitTiyin <= 0L) return 0
        return limitTiyin - spentTiyin
    }
}
