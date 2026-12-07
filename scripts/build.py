#!/usr/bin/env python3
# Учебное описание ZerdeAI (RU).
# Альтернативная сборка Python-оболочкой с установленным полным JDK и сохранением Java 17 API.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
"""Offline portable build. Windows users may keep using BUILD_PROJECT.cmd.

Requires Java compiler/jar modules or a full JDK. The fallback compiler uses
the supplied Java 17 system image, so Java 21-only APIs cannot enter the build.
"""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parent.parent


def main():
    os.chdir(ROOT)
    java_home = os.environ.get("JAVA_HOME", "")
    java = str(Path(java_home) / "bin" / ("java.exe" if os.name == "nt" else "java")) if java_home else shutil.which("java")
    if not java or not Path(java).is_file():
        raise SystemExit("Install a full JDK 17 or set JAVA_HOME. No download is performed by this script.")
    build = ROOT / "build"
    if build.exists():
        shutil.rmtree(build)
    build.mkdir()
    deps = sorted((ROOT / "lib").glob("*.jar")) + sorted((ROOT / "windows-lib").glob("*.jar"))
    sources = sorted((ROOT / "src").glob("*.java"))
    compiler = [java, "-m", "jdk.compiler/com.sun.tools.javac.Main"]
    help_result = subprocess.run(compiler + ["--help"], capture_output=True, text=True)
    if help_result.returncode:
        raise SystemExit("A full JDK with jdk.compiler is required; the application runtime is not a compiler.")
    # Some hosted runtimes omit ct.sym; use the bundled Java 17 API image in that case.
    release_section = help_result.stdout.split("--release", 1)[-1].split("\n  -", 1)[0]
    if "17" in release_section:
        target = ["--release", "17"]
    elif (ROOT / "runtime/lib/modules").exists() and 'JAVA_VERSION="17' in (ROOT / "runtime/release").read_text():
        target = ["-source", "17", "-target", "17", "--system", str(ROOT / "runtime")]
    else:
        raise SystemExit("Java 17 API symbols were not found. Install a full JDK 17.")
    print("Building all sources for Java 17:", " ".join(target), flush=True)
    subprocess.run(compiler + target + ["-encoding", "UTF-8", "-cp", os.pathsep.join(map(str, deps)), "-d", str(build)] + list(map(str, sources)), check=True)
    candidate = ROOT / "EduTestSuite.next.jar"
    subprocess.run([java, "-m", "jdk.jartool/sun.tools.jar.Main", "--create", "--file", str(candidate), "--main-class", "SafeLaunch", "-C", str(build), ".", "-C", str(ROOT), "web", "-C", str(ROOT), "assets"], check=True)
    with zipfile.ZipFile(candidate) as archive:
        for name in archive.namelist():
            if name.endswith(".class") and int.from_bytes(archive.read(name)[6:8], "big") != 61:
                raise SystemExit("Unexpected bytecode version: " + name)
    candidate.replace(ROOT / "EduTestSuite.jar")
    print("Build OK. All application classes use Java 17 bytecode (61).")


if __name__ == "__main__":
    main()
