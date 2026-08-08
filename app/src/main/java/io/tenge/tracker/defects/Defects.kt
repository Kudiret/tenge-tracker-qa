package io.tenge.tracker.defects

/**
 * Намеренно заложенные дефекты.
 *
 * Приложение по умолчанию работает корректно. Дефекты включаются:
 *  * в модульных тестах — переменной окружения `TENGE_DEFECTS` либо напрямую
 *    через [codes];
 *  * в собранном приложении — широковещательной командой
 *    `adb shell am broadcast -a io.tenge.SET_DEFECTS --es codes M01,M06`.
 *
 * Каждому дефекту соответствует баг-репорт в docs/bug-reports.md и автотесты,
 * помеченные тегом `defect_Mxx`. CI-джоба defect-detection доказывает, что
 * тесты действительно их ловят.
 */
object Defects {

    val CATALOG: Map<String, String> = linkedMapOf(
        "M01" to "Сумма округляется вниз при сохранении — копейки теряются",
        "M02" to "Итог за период учитывает удалённые записи",
        "M03" to "Состояние формы теряется при повороте экрана",
        "M04" to "Фильтр «месяц» захватывает последний день прошлого месяца",
        "M05" to "Предупреждение о лимите срабатывает при значении «ровно лимит»",
        "M06" to "Отмена удаления возвращает запись в список, но не в базу",
        "M07" to "Поле суммы принимает больше двух знаков после запятой",
        "M08" to "Проверка длины заметки пропущена — приложение падает в слое данных",
    )

    /** Активные в текущем запуске дефекты. */
    @Volatile
    var codes: Set<String> = parse(System.getenv("TENGE_DEFECTS"))

    fun active(code: String): Boolean = code in codes

    fun enable(vararg values: String) {
        codes = codes + values.map { it.uppercase() }
    }

    fun clear() {
        codes = emptySet()
    }

    fun parse(raw: String?): Set<String> {
        val value = raw?.trim()?.lowercase().orEmpty()
        if (value.isEmpty() || value in setOf("off", "none", "0", "false")) return emptySet()
        if (value == "all") return CATALOG.keys.toSet()
        return raw!!.split(',')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    /** Строка для отладочного баннера и служебных эндпоинтов. */
    fun describe(): String =
        if (codes.isEmpty()) "clean" else codes.sorted().joinToString(",")
}
