#!/usr/bin/env python3
# Учебное описание ZerdeAI (RU).
# Альтернативный последовательный запуск тестовых программ после сборки.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
"""Run isolated regression programs; never inherit live PostgreSQL credentials."""
from pathlib import Path
import os
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
TESTS = ["SuiteTest", "HttpTest", "PersistenceTest", "GoogleLinkTest", "TunnelTest", "LaunchTest", "SupabaseMigrationTest", "SecurityTest", "AnalyticsTest", "LearningTest", "OriginAndDocumentTest"]


def main():
    os.chdir(ROOT)
    env = dict(os.environ)
    for key in ("ZERDEAI_DB_URL", "ZERDEAI_DB_USER", "ZERDEAI_DB_PASSWORD"):
        env.pop(key, None)
    if "--no-build" not in sys.argv:
        subprocess.run([sys.executable, str(ROOT / "scripts/build.py")], env=env, check=True)
    java = str(Path(env["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")) if env.get("JAVA_HOME") else shutil.which("java")
    logdir = ROOT / "verification/modernization"
    logdir.mkdir(parents=True, exist_ok=True)
    failed = []
    for test in TESTS:
        print("Running " + test, flush=True)
        result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", "EduTestSuite.jar" + os.pathsep + "lib/*", test], env=env, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=240)
        (logdir / (test + ".log")).write_text(result.stdout, encoding="utf-8")
        print(result.stdout, flush=True)
        if result.returncode:
            failed.append(test)
    if failed:
        raise SystemExit("Failed: " + ", ".join(failed))
    print("All " + str(len(TESTS)) + " regression programs passed.")


if __name__ == "__main__":
    main()
