"""Стресс-тест приложения через adb monkey.

Monkey подаёт случайную последовательность касаний, свайпов и системных
событий. Это дешёвый способ найти падения на путях, которые не покрыты
сценарными тестами — REQ-M070.

    python tools/monkey_run.py --events 10000
    python tools/monkey_run.py --events 2000 --seed 42   # воспроизводимый прогон

Код возврата 0 — приложение выдержало прогон, 1 — найдены падения или ANR.
"""
import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

PACKAGE = "io.tenge.tracker.debug"
ROOT = Path(__file__).resolve().parent.parent


def adb(*args, timeout: int = 600) -> subprocess.CompletedProcess:
    return subprocess.run(
        ["adb", *args],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=timeout,
    )


def main() -> int:
    parser = argparse.ArgumentParser(description="Стресс-тест monkey")
    parser.add_argument("--events", type=int, default=10000, help="число событий")
    parser.add_argument("--seed", type=int, default=1, help="зерно генератора для воспроизводимости")
    parser.add_argument("--package", default=PACKAGE)
    args = parser.parse_args()

    if not adb("get-state").stdout.strip().startswith("device"):
        print("Устройство или эмулятор не подключены (adb devices)")
        return 1

    print(f"Очистка Logcat и запуск monkey: {args.events} событий, seed={args.seed}")
    adb("logcat", "-c")

    result = adb(
        "shell", "monkey",
        "-p", args.package,
        "-s", str(args.seed),
        "--throttle", "50",
        "--pct-syskeys", "5",
        "--ignore-timeouts",
        "--monitor-native-crashes",
        "-v", "-v",
        str(args.events),
    )
    output = result.stdout + result.stderr

    report_path = ROOT / "monkey-output.txt"
    report_path.write_text(output, encoding="utf-8")

    crashed = bool(re.search(r"// CRASH|// NOT RESPONDING", output))
    completed = re.search(r"Events injected: (\d+)", output)
    injected = int(completed.group(1)) if completed else 0

    print("-" * 70)
    print(f"Событий подано: {injected} из {args.events}")
    print("Падения или ANR: " + ("НАЙДЕНЫ" if crashed else "не обнаружены"))
    print("Полный вывод: " + str(report_path))
    print("-" * 70)

    summary_path = os.getenv("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as handle:
            handle.write("## Стресс-тест monkey\n\n")
            handle.write("| Показатель | Значение |\n|------------|----------|\n")
            handle.write(f"| Запрошено событий | {args.events} |\n")
            handle.write(f"| Подано событий | {injected} |\n")
            handle.write(f"| Зерно генератора | {args.seed} |\n")
            handle.write("| Падения и ANR | "
                         + ("❌ найдены" if crashed else "✅ не обнаружены") + " |\n")

    if crashed:
        print("REQ-M070 нарушено: monkey уронил приложение")
        excerpt = "\n".join(
            line for line in output.splitlines()
            if "CRASH" in line or "NOT RESPONDING" in line or "Exception" in line
        )
        print(excerpt[:2000])
        return 1

    print("REQ-M070 выполнено")
    return 0


if __name__ == "__main__":
    sys.exit(main())
