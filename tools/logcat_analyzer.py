"""Разбор Logcat: падения, ANR и ошибки приложения.

Ошибка, не проявившаяся в интерфейсе, часто видна только в системном журнале.
Скрипт читает Logcat устройства и классифицирует записи по нашему пакету.

    python tools/logcat_analyzer.py                 # разобрать текущий буфер
    python tools/logcat_analyzer.py --clear         # очистить буфер и выйти
    python tools/logcat_analyzer.py --file dump.txt # разобрать сохранённый лог

Код возврата 0 — критичных записей нет, 1 — найдены падения или ANR.
"""
import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

PACKAGE = "io.tenge.tracker"

PATTERNS = {
    "crash": (re.compile(r"FATAL EXCEPTION|AndroidRuntime:.*(Exception|Error)"), "падение приложения"),
    "anr": (re.compile(r"ANR in |Application Not Responding"), "приложение не отвечает (ANR)"),
    "strictmode": (re.compile(r"StrictMode policy violation"), "нарушение StrictMode"),
    "leak": (re.compile(r"has leaked window|Activity .* has leaked"), "утечка окна или Activity"),
    "sqlite": (re.compile(r"SQLiteException|database is locked"), "ошибка базы данных"),
}


def read_logcat(clear: bool) -> str:
    if clear:
        subprocess.run(["adb", "logcat", "-c"], capture_output=True, timeout=30)
        print("Буфер Logcat очищен")
        return ""
    result = subprocess.run(
        ["adb", "logcat", "-d", "-v", "brief"],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=60,
    )
    if result.returncode != 0:
        raise SystemExit("Не удалось прочитать Logcat. Устройство подключено? " + result.stderr)
    return result.stdout


def analyze(log: str) -> dict:
    findings = {key: [] for key in PATTERNS}
    app_errors = []

    for line in log.splitlines():
        for key, (pattern, _) in PATTERNS.items():
            if pattern.search(line):
                findings[key].append(line.strip())
        if line.startswith("E/") and PACKAGE in line:
            app_errors.append(line.strip())

    findings["app_error"] = app_errors
    return findings


def report(findings: dict) -> int:
    critical = findings["crash"] + findings["anr"]

    print("\nРазбор Logcat\n" + "-" * 70)
    for key, (_, label) in PATTERNS.items():
        entries = findings.get(key, [])
        mark = "FAIL" if (key in ("crash", "anr") and entries) else "OK  "
        print(f"  [{mark}] {label}: {len(entries)}")
        for entry in entries[:5]:
            print("         " + entry[:160])
    print(f"  [    ] ошибок уровня E от {PACKAGE}: {len(findings['app_error'])}")
    print("-" * 70)

    summary_path = os.getenv("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as handle:
            handle.write("## Разбор Logcat\n\n")
            handle.write("| Категория | Найдено |\n|-----------|---------|\n")
            for key, (_, label) in PATTERNS.items():
                handle.write(f"| {label} | {len(findings.get(key, []))} |\n")
            handle.write(f"| ошибки уровня E от приложения | {len(findings['app_error'])} |\n")

    if critical:
        print("REQ-M071 нарушено: найдены падения или ANR")
        return 1
    print("REQ-M071 выполнено: падений и ANR не обнаружено")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Разбор Logcat")
    parser.add_argument("--clear", action="store_true", help="очистить буфер и выйти")
    parser.add_argument("--file", help="разобрать сохранённый лог вместо устройства")
    args = parser.parse_args()

    if args.file:
        log = Path(args.file).read_text(encoding="utf-8", errors="replace")
    else:
        log = read_logcat(args.clear)
        if args.clear:
            return 0

    return report(analyze(log))


if __name__ == "__main__":
    sys.exit(main())
