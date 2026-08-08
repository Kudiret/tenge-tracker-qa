# Карта заложенных дефектов — Tenge Tracker

## Зачем это нужно

Зелёный прогон ничего не доказывает: тест без проверок тоже зелёный. Чтобы
показать, что набор тестов работает, в приложение встроено **8 управляемых
дефектов**. Каждый включается отдельно, и CI проверяет, что связанные тесты
**падают**.

## Как включить дефект

**В тестах на JVM** — системным свойством (Robolectric не видит переменные
окружения, поэтому используется именно свойство):

```bash
./gradlew :app:testDebugUnitTest -Pdefects=M01
```

**В инструментальных тестах** — аргументом раннера:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.defects=M03
```

**В установленном приложении** — широковещательной командой, без пересборки:

```bash
adb shell am broadcast -a io.tenge.SET_DEFECTS --es codes M01,M06
adb shell am broadcast -a io.tenge.SET_DEFECTS --es codes off
```

Активный набор виден в баннере на главном экране и в настройках. В release-сборке
приёмник немедленно выходит (REQ-M064).

## Проверка чувствительности

```bash
python tools/check_defect_detection.py          # все дефекты слоя JVM
python tools/check_defect_detection.py M01 M06  # выборочно
python tools/check_defect_detection.py --list   # карта «дефект -> тесты»
```

Скрипт для каждого дефекта пересобирает и прогоняет связанные тесты и требует,
чтобы они упали. Прогон успешен, только если пойманы все дефекты.

## Таблица связей

| ID | Что сломано | Требование | Severity | Ловящие тесты | Слой |
|----|-------------|-----------|----------|---------------|------|
| **M01** | Сумма округляется вниз до целых тенге — копейки теряются | REQ-M001 | Critical | `MoneyTest` (тег `defect_M01`) | JVM |
| **M02** | Итог за период учитывает удалённые записи | REQ-M021 | Major | `TotalsTest` (тег `defect_M02`) | JVM |
| **M03** | Состояние формы теряется при повороте экрана | REQ-M040 | Major | `AddExpenseTest`, `LifecycleTest` | Espresso, Appium |
| **M04** | Период «месяц» захватывает последний день прошлого месяца | REQ-M020 | Major | `PeriodsTest` (тег `defect_M04`), `ExpenseRepositoryTest` | JVM |
| **M05** | Предупреждение о лимите срабатывает при значении «ровно лимит» | REQ-M010 | Minor | `BudgetRulesTest` (тег `defect_M05`) | JVM |
| **M06** | Отмена удаления возвращает запись в список, но не в базу | REQ-M031 | Critical | `ExpenseRepositoryTest`, `ExpenseFlowTest` | JVM, Appium |
| **M07** | Поле суммы принимает больше двух знаков после запятой | REQ-M001 | Minor | `MoneyTest` (тег `defect_M07`) | JVM |
| **M08** | Проверка длины заметки пропущена — падение в слое данных | REQ-M004 | Major | `ValidationTest` (тег `defect_M08`), `AddExpenseTest` | JVM, Espresso |

## Результат прогона

| Слой | Дефектов | Поймано |
|------|----------|---------|
| JVM (`check_defect_detection.py`) | 7 | **7 из 7** |
| Espresso (джоба `defect-detection-ui`) | 1 (M03) | проверяется в CI |

Точное число падающих тестов на дефект может отличаться между прогонами:
часть проверок параметризована, а часть зависит от накопленных данных.
Критерий приёмки — «упал хотя бы один связанный тест», а не конкретное число.

## Где искать реализацию

- `app/src/main/java/io/tenge/tracker/defects/Defects.kt` — каталог и переключатель;
- `DefectsReceiver.kt` — приём широковещательной команды (только debug);
- места включения помечены комментарием «Дефект Mxx»:
  `domain/Money.kt`, `domain/Validation.kt`, `domain/Budget.kt`,
  `domain/Periods.kt`, `domain/Totals.kt`, `data/ExpenseRepository.kt`,
  `ui/AddEditExpenseActivity.kt`;
- `tools/check_defect_detection.py` — проверка чувствительности.

## Почему приоритет у runtime-переключателя

`TengeApp.onCreate` восстанавливает набор дефектов из настроек, чтобы он
переживал перезапуск процесса в мобильных тестах. Но значение, заданное на
время прогона, имеет приоритет: иначе создание Application в Robolectric
затирало бы дефект, включённый тестовым прогоном, — и проверка чувствительности
молча показывала бы «дефект не пойман». Этот случай был найден при отладке и
зафиксирован в `Defects.loadFrom`.
