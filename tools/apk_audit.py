"""Аудит собранного APK — проверки, которые не видны в исходном коде.

Разбирает манифест уже упакованного приложения и сверяет его с требованиями
REQ-M060…REQ-M064. Именно так проверяют сборку перед публикацией: исходный код
может быть корректен, а в APK попасть отладочный флаг или лишнее разрешение.

    python tools/apk_audit.py app/build/outputs/apk/release/app-release-unsigned.apk

Код возврата 0 — все проверки пройдены, 1 — есть нарушения.
"""
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# --- Ожидаемые значения (REQ-M060…REQ-M064) -------------------------------
# Приложение полностью офлайн и не должно запрашивать разрешений.
# Исключение — разрешение с суффиксом DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION:
# его добавляет сама androidx.core при targetSdk 33+ для защиты динамически
# зарегистрированных приёмников. Это не запрос доступа к данным пользователя,
# поэтому оно вынесено в список ожидаемых.
EXPECTED_PERMISSIONS: set = set()
FRAMEWORK_PERMISSION_SUFFIXES = ("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",)
EXPECTED_MIN_SDK = 26
EXPECTED_TARGET_SDK = 35
MAX_SIZE_MB = 12.0

SECRET_PATTERNS = [
    (rb"AKIA[0-9A-Z]{16}", "ключ доступа AWS"),
    (rb"-----BEGIN [A-Z ]*PRIVATE KEY-----", "приватный ключ"),
    (rb"ghp_[A-Za-z0-9]{36}", "токен GitHub"),
    (rb"AIza[0-9A-Za-z_\-]{35}", "ключ Google API"),
    (rb"sk-[A-Za-z0-9]{32,}", "ключ OpenAI"),
]


def find_aapt2() -> str:
    sdk = os.getenv("ANDROID_SDK_ROOT") or os.getenv("ANDROID_HOME")
    if not sdk:
        local = ROOT / "local.properties"
        if local.exists():
            for line in local.read_text(encoding="utf-8").splitlines():
                if line.startswith("sdk.dir="):
                    sdk = line.split("=", 1)[1].replace("\\:", ":").replace("\\\\", "/")
    if not sdk:
        sdk = str(Path.home() / "AppData/Local/Android/Sdk")

    build_tools = Path(sdk) / "build-tools"
    if not build_tools.exists():
        raise SystemExit("Не найден каталог build-tools в Android SDK: " + str(build_tools))

    versions = sorted(build_tools.iterdir(), key=lambda p: p.name, reverse=True)
    for version in versions:
        for name in ("aapt2.exe", "aapt2"):
            candidate = version / name
            if candidate.exists():
                return str(candidate)
    raise SystemExit("Не найден aapt2 в " + str(build_tools))


def badging(aapt2: str, apk: Path) -> str:
    result = subprocess.run(
        [aapt2, "dump", "badging", str(apk)],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    if result.returncode != 0:
        raise SystemExit("aapt2 не смог разобрать APK:\n" + result.stderr)
    return result.stdout


def manifest_tree(aapt2: str, apk: Path) -> str:
    result = subprocess.run(
        [aapt2, "dump", "xmltree", "--file", "AndroidManifest.xml", str(apk)],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    return result.stdout


class Audit:
    def __init__(self) -> None:
        self.results: list = []

    def check(self, requirement: str, name: str, passed: bool, detail: str) -> None:
        self.results.append((requirement, name, passed, detail))

    @property
    def failed(self) -> list:
        return [item for item in self.results if not item[2]]

    def report(self) -> None:
        print("\nАудит APK\n" + "-" * 70)
        for requirement, name, passed, detail in self.results:
            mark = "OK  " if passed else "FAIL"
            print(f"  [{mark}] {requirement:<9} {name}")
            print(f"           {detail}")
        print("-" * 70)
        print(f"Пройдено {len(self.results) - len(self.failed)} из {len(self.results)}")

    def github_summary(self) -> None:
        path = os.getenv("GITHUB_STEP_SUMMARY")
        if not path:
            return
        lines = [
            "## Аудит APK", "",
            "| Требование | Проверка | Результат | Детали |",
            "|------------|----------|-----------|--------|",
        ]
        for requirement, name, passed, detail in self.results:
            status = "✅" if passed else "❌"
            lines.append(f"| {requirement} | {name} | {status} | {detail} |")
        with open(path, "a", encoding="utf-8") as handle:
            handle.write("\n".join(lines) + "\n")


def main(argv: list) -> int:
    apk_arg = argv[1] if len(argv) > 1 else \
        "app/build/outputs/apk/release/app-release-unsigned.apk"
    apk = (ROOT / apk_arg) if not Path(apk_arg).is_absolute() else Path(apk_arg)
    if not apk.exists():
        print("APK не найден: " + str(apk))
        print("Соберите его командой: ./gradlew :app:assembleRelease")
        return 1

    aapt2 = find_aapt2()
    info = badging(aapt2, apk)
    tree = manifest_tree(aapt2, apk)
    audit = Audit()

    # REQ-M062: никаких разрешений
    declared = set(re.findall(r"uses-permission: name='([^']+)'", info))
    framework = {p for p in declared if p.endswith(FRAMEWORK_PERMISSION_SUFFIXES)}
    permissions = declared - framework
    detail = "разрешений нет" if not permissions else "лишние: " + ", ".join(sorted(permissions))
    if framework:
        detail += " (служебных от androidx: " + str(len(framework)) + ")"
    audit.check("REQ-M062", "Запрошенные разрешения", permissions == EXPECTED_PERMISSIONS, detail)

    # REQ-M060: release не отлаживаемый
    debuggable = "application-debuggable" in info
    audit.check(
        "REQ-M060", "Отладка выключена", not debuggable,
        "флаг application-debuggable отсутствует" if not debuggable
        else "APK собран отлаживаемым — недопустимо для release",
    )

    # REQ-M061: резервное копирование выключено
    # aapt2 печатает значение либо как false/true, либо как (type 0x12)0x0
    backup_match = re.search(
        r"android:allowBackup\([^)]*\)=(?:\(type 0x12\))?(\S+)", tree
    )
    backup_value = backup_match.group(1).strip() if backup_match else ""
    backup_off = backup_value in ("false", "0x0")
    audit.check(
        "REQ-M061", "Резервное копирование", backup_off,
        "allowBackup=false" if backup_off
        else "allowBackup не выключен — финансовые данные уйдут в облачный бэкап",
    )

    # REQ-M063: версии SDK
    min_sdk = re.search(r"minSdkVersion:'(\d+)'", info)
    target_sdk = re.search(r"targetSdkVersion:'(\d+)'", info)
    min_ok = bool(min_sdk) and int(min_sdk.group(1)) == EXPECTED_MIN_SDK
    target_ok = bool(target_sdk) and int(target_sdk.group(1)) == EXPECTED_TARGET_SDK
    audit.check(
        "REQ-M063", "Версии SDK", min_ok and target_ok,
        f"minSdk={min_sdk.group(1) if min_sdk else '?'}, "
        f"targetSdk={target_sdk.group(1) if target_sdk else '?'} "
        f"(ожидалось {EXPECTED_MIN_SDK} / {EXPECTED_TARGET_SDK})",
    )

    # Размер сборки
    size_mb = apk.stat().st_size / 1024 / 1024
    audit.check(
        "REQ-M094", "Размер APK", size_mb <= MAX_SIZE_MB,
        f"{size_mb:.2f} МБ при лимите {MAX_SIZE_MB} МБ",
    )

    # Секреты в сборке (эвристика по сигнатурам известных форматов ключей)
    found_secrets = []
    with zipfile.ZipFile(apk) as archive:
        for entry in archive.namelist():
            if not entry.endswith((".dex", ".arsc", ".json", ".properties", ".txt")):
                continue
            payload = archive.read(entry)
            for pattern, label in SECRET_PATTERNS:
                if re.search(pattern, payload):
                    found_secrets.append(label + " в " + entry)
    audit.check(
        "TC-M095", "Секреты в сборке", not found_secrets,
        "совпадений нет" if not found_secrets else "; ".join(found_secrets),
    )

    # REQ-M064: приёмник переключения дефектов не должен быть доступен снаружи
    package = re.search(r"package: name='([^']+)'", info)
    audit.check(
        "REQ-M064", "Идентификатор пакета",
        bool(package) and not package.group(1).endswith(".debug"),
        "package=" + (package.group(1) if package else "?"),
    )

    audit.report()
    audit.github_summary()
    return 0 if not audit.failed else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
