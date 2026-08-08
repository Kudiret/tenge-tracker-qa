"""Проверка чувствительности автотестов к заложенным дефектам.

Зелёный прогон сам по себе ничего не доказывает: тест без проверок тоже
зелёный. Скрипт для каждого дефекта собирает приложение с ним включённым и
убеждается, что связанные тесты **падают**.

    python tools/check_defect_detection.py              # все дефекты слоя JVM
    python tools/check_defect_detection.py M01 M06      # выборочно
    python tools/check_defect_detection.py --list       # карта дефект -> тесты

Дефекты, которые проявляются только в интерфейсе (M03), проверяются
инструментальными тестами на эмуляторе — джобой defect-detection в CI.

Код возврата 0 — пойманы все дефекты, 1 — есть непойманные.
"""
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Дефект -> как отобрать связанные тесты.
#   tags  — маркеры JUnit 5 (@Tag)
#   tests — шаблоны --tests для классов на JUnit 4 (Robolectric),
#           у которых маркеры не поддерживаются
JVM_DEFECTS = {
    "M01": {"tags": "defect_M01"},
    "M02": {"tags": "defect_M02"},
    "M04": {"tags": "defect_M04"},
    "M05": {"tags": "defect_M05"},
    "M06": {"tests": ["io.tenge.tracker.data.ExpenseRepositoryTest"]},
    "M07": {"tags": "defect_M07"},
    "M08": {"tags": "defect_M08"},
}

INSTRUMENTED_ONLY = {
    "M03": "проявляется только при повороте экрана — проверяется Espresso в CI",
}

DESCRIPTIONS = {
    "M01": "Сумма округляется вниз — копейки теряются",
    "M02": "Итог учитывает удалённые записи",
    "M03": "Состояние формы теряется при повороте экрана",
    "M04": "Фильтр «месяц» захватывает день прошлого месяца",
    "M05": "Предупреждение о лимите при значении «ровно лимит»",
    "M06": "Отмена удаления не доходит до базы данных",
    "M07": "Принимается больше двух знаков после запятой",
    "M08": "Проверка длины заметки пропущена",
}


def java_home() -> str:
    if os.getenv("JAVA_HOME"):
        return os.environ["JAVA_HOME"]
    jbr = Path("C:/Program Files/Android/Android Studio/jbr")
    return str(jbr) if jbr.exists() else ""


def run_defect(code: str, spec: dict) -> dict:
    env = dict(os.environ)
    home = java_home()
    if home:
        env["JAVA_HOME"] = home

    command = [
        str(ROOT / "gradlew.bat" if os.name == "nt" else ROOT / "gradlew"),
        ":app:testDebugUnitTest",
        "--rerun-tasks",
        "--console=plain",
        "-Pdefects=" + code,
    ]
    if spec.get("tags"):
        command.append("-PincludeTags=" + spec["tags"])
    for pattern in spec.get("tests", []):
        command += ["--tests", pattern]

    result = subprocess.run(
        command, cwd=str(ROOT), env=env,
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    output = (result.stdout or "") + (result.stderr or "")

    counts = re.search(r"(\d+) tests completed, (\d+) failed", output)
    if counts:
        summary = "упало " + counts.group(2) + " из " + counts.group(1)
        failed = int(counts.group(2))
    else:
        summary = "тесты не падали"
        failed = 0

    no_tests = "No tests found" in output or "no tests" in output.lower()

    return {
        "code": code,
        "description": DESCRIPTIONS.get(code, ""),
        "detected": result.returncode != 0 and failed > 0,
        "no_tests": no_tests,
        "failed": failed,
        "summary": summary,
        "output": output,
    }


def print_map() -> None:
    print("Карта «дефект -> отбор тестов»\n")
    for code, spec in JVM_DEFECTS.items():
        selector = spec.get("tags") or ", ".join(spec.get("tests", []))
        print("  " + code + "  " + DESCRIPTIONS[code])
        print("        отбор: " + selector)
    for code, reason in INSTRUMENTED_ONLY.items():
        print("  " + code + "  " + DESCRIPTIONS[code])
        print("        " + reason)


def write_github_summary(results: list) -> None:
    path = os.getenv("GITHUB_STEP_SUMMARY")
    if not path:
        return

    lines = [
        "## Чувствительность тестов к заложенным дефектам",
        "",
        "Каждый дефект включается по отдельности; связанные тесты обязаны упасть.",
        "",
        "| Дефект | Описание | Результат | Тесты |",
        "|--------|----------|-----------|-------|",
    ]
    for item in results:
        status = "✅ пойман" if item["detected"] else "❌ НЕ пойман"
        lines.append(
            "| `" + item["code"] + "` | " + item["description"] + " | "
            + status + " | " + item["summary"] + " |"
        )
    caught = sum(1 for item in results if item["detected"])
    lines += ["", "**Итог: " + str(caught) + " из " + str(len(results)) + "**"]

    with open(path, "a", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")


def main(argv: list) -> int:
    if "--list" in argv:
        print_map()
        return 0

    codes = [c.upper() for c in argv[1:] if not c.startswith("-")] or list(JVM_DEFECTS)
    results = []

    print("Проверка чувствительности тестов к заложенным дефектам\n")
    for code in codes:
        if code in INSTRUMENTED_ONLY:
            print("  " + code + " — пропуск: " + INSTRUMENTED_ONLY[code])
            continue
        spec = JVM_DEFECTS.get(code)
        if spec is None:
            print("  " + code + " — неизвестный дефект")
            return 1

        print("  " + code + " — сборка с дефектом, прогон связанных тестов ...", flush=True)
        item = run_defect(code, spec)
        results.append(item)
        status = "ПОЙМАН" if item["detected"] else (
            "НЕТ ТЕСТОВ" if item["no_tests"] else "НЕ ПОЙМАН")
        print("        " + status + " | " + item["summary"])

    caught = [item for item in results if item["detected"]]
    print("\nИтог: поймано " + str(len(caught)) + " из " + str(len(results)))

    for item in results:
        if not item["detected"]:
            print("\n--- Вывод для " + item["code"] + " ---")
            print(item["output"][-3000:])

    write_github_summary(results)
    return 0 if len(caught) == len(results) else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
