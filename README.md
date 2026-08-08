# Tenge Tracker QA — нативное Android-приложение и мобильная автоматизация

[![CI](https://github.com/Kudiret/tenge-tracker-qa/actions/workflows/ci.yml/badge.svg)](https://github.com/Kudiret/tenge-tracker-qa/actions/workflows/ci.yml)
![Tests](https://img.shields.io/badge/автотестов-136-2EAD33)
![Defects](https://img.shields.io/badge/заложено%20дефектов-8-orange)
![Android](https://img.shields.io/badge/Android-9%20%2F%2012%20%2F%2014-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF)

**Мобильное тестирование целиком: собственное Android-приложение и весь набор
проверок вокруг него** — от модульных тестов бизнес-правил до стресс-теста
на эмуляторе и аудита собранного APK.

Второй проект портфолио. Первый — [BookNest QA Platform](https://github.com/Kudiret/booknest-qa-platform)
— закрывает веб: API, UI, БД, безопасность, нагрузку. Этот закрывает то, чего
в вебе нет: **жизненный цикл Android-приложения, прерывания, локальная база
через adb, Logcat, разрешения и содержимое сборки**.

---

## Приложение под тестирование: Tenge Tracker

Учёт личных расходов. Kotlin, Room (SQLite), полностью офлайн, без единого
разрешения.

Два решения приняты ради тестируемости и объяснены в коде:

- **классические XML-вёрстки вместо Compose** — у View есть `resource-id`, что
  даёт Appium стабильные локаторы; Compose их не отдаёт;
- **деньги в тиынах целым числом** — `0.1 + 0.2 != 0.3`, поэтому целый класс
  дефектов округления снят на этапе проектирования.

## Пирамида тестов

| Слой | Инструменты | Тестов | Где выполняется |
|------|-------------|--------|-----------------|
| Бизнес-правила | JUnit 5 + параметризация | 80 | локально и в CI (JVM) |
| База данных Room | Robolectric + Room in-memory | 26 | локально и в CI (JVM) |
| Экраны приложения | Espresso + UiAutomator | 17 | эмуляторы Android 9 / 12 / 14 в CI |
| Чёрный ящик | Appium + JUnit 5 + Page Object | 13 | эмулятор в CI, реальное устройство локально |
| Стабильность | `adb monkey` 10 000 событий + разбор Logcat | 1 сценарий | CI по расписанию |
| Сборка | аудит APK через `aapt2` | 7 проверок | локально и в CI |

**Итого 136 автотестов** плюс стресс-сценарий и аудит сборки.

## Главное: доказательство того, что тесты работают

В приложение встроено **8 управляемых дефектов**. Они включаются без пересборки:

```bash
adb shell am broadcast -a io.tenge.SET_DEFECTS --es codes M01,M06
```

Скрипт проверки собирает приложение с каждым дефектом и требует, чтобы
связанные тесты **упали**:

```bash
python tools/check_defect_detection.py
```

```
  M01 — сборка с дефектом, прогон связанных тестов ...
        ПОЙМАН | упало 6 из 6
  ...
Итог: поймано 7 из 7
```

Восьмой дефект (M03 — потеря состояния формы при повороте экрана) виден только
в интерфейсе и проверяется джобой `defect-detection-ui` на эмуляторе.

Карта «дефект → баг-репорт → тест» — [docs/seeded-defects.md](docs/seeded-defects.md).

## Что специфично для мобильного тестирования

Ровно то, чего нельзя показать на веб-проекте:

| Проверка | Как выполняется |
|----------|-----------------|
| Поворот экрана | пересоздание Activity, `ActivityScenario.recreate()` и `driver.rotate()` |
| Уход в фон и возврат | `adb shell input keyevent HOME` |
| Убийство процесса | `adb shell am kill` — данные обязаны сохраниться |
| Очистка данных | `adb shell pm clear` — справочник категорий пересоздаётся |
| Режим полёта | `adb shell cmd connectivity airplane-mode enable` |
| Аппаратная кнопка «Назад» | форма закрывается без сохранения |
| Матрица версий ОС | Espresso на Android 9, 12 и 14 |
| Стресс-тест | `adb monkey`, 10 000 событий, разбор Logcat на `FATAL` и ANR |
| Аудит сборки | разрешения, `debuggable`, `allowBackup`, minSdk/targetSdk, размер, секреты |

## Документация

| Документ | О чём |
|----------|-------|
| [requirements.md](docs/requirements.md) | требования REQ-M001…REQ-M071 с приоритетами |
| [test-design-techniques.md](docs/test-design-techniques.md) | границы сумм и дат, таблица решений по лимиту, диаграмма состояний удаления, pairwise |
| [test-cases.md](docs/test-cases.md) | тест-кейсы по слоям выполнения |
| [device-matrix.md](docs/device-matrix.md) | какие версии Android выбраны и почему; что осознанно не покрывается |
| [mobile-checklists.md](docs/mobile-checklists.md) | прерывания, клавиатура, питание, доступность, безопасность |
| [seeded-defects.md](docs/seeded-defects.md) | карта заложенных дефектов и способ их включения |
| [bug-reports.md](docs/bug-reports.md) | 8 баг-репортов по единому шаблону |

## Запуск

**Локально, без эмулятора** (гипервизор на рабочей машине отключён — эмулятор
недоступен, поэтому всё, что можно, вынесено на JVM):

```bash
./gradlew test                            # 106 тестов: бизнес-правила и Room
./gradlew assembleDebug assembleRelease    # сборка APK
./gradlew lint                             # статический анализ
python tools/apk_audit.py                  # аудит собранного APK
python tools/check_defect_detection.py     # чувствительность тестов
```

**На реальном устройстве** (телефон по USB, отладка включена):

```bash
./gradlew connectedDebugAndroidTest        # Espresso
appium & ./gradlew :appium-tests:test      # Appium
python tools/monkey_run.py --events 10000  # стресс-тест
python tools/logcat_analyzer.py            # разбор Logcat
```

**В CI** эмуляторы предоставляет GitHub Actions (там доступен KVM) — именно
поэтому мобильные тесты, невыполнимые локально, всё равно гоняются на каждый push.

## CI/CD

| Workflow | Содержание |
|----------|------------|
| **CI** | lint → тесты на JVM → сборка и аудит APK → Espresso на матрице Android 9/12/14 → проверка чувствительности (JVM и UI) |
| **Стабильность** | по расписанию: monkey 10 000 событий и разбор Logcat |
| **Appium** | по расписанию и вручную: чёрный ящик на эмуляторе |

## Навыки, показанные в проекте

| Навык | Где смотреть |
|-------|--------------|
| Mobile QA (Android) | `app/src/androidTest/`, `appium-tests/`, `docs/mobile-checklists.md` |
| Appium и Page Object | `appium-tests/src/test/java/io/tenge/qa/` |
| Espresso и UiAutomator | `app/src/androidTest/` |
| ADB, Logcat, monkey | `tools/monkey_run.py`, `tools/logcat_analyzer.py` |
| SQLite и целостность данных | `app/src/test/java/io/tenge/tracker/data/` |
| Тест-дизайн | `docs/test-design-techniques.md` |
| Матрица устройств | `docs/device-matrix.md` |
| Kotlin и Android-разработка | `app/src/main/` |
| CI/CD с эмуляторами | `.github/workflows/` |
| Безопасность сборки | `tools/apk_audit.py` |

---

**Автор:** Кудирет Есжанов, QA Engineer ·
[GitHub](https://github.com/Kudiret) ·
[Telegram](https://t.me/Qudiret)
