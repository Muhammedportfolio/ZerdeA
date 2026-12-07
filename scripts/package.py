#!/usr/bin/env python3
# Учебное описание ZerdeAI (RU).
# Упаковывает проект, исключая рабочие данные и локальные секреты, проверяет состав и CRC архива.
# Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
"""Package the complete project, compare it to an original ZIP, and verify CRC.

Usage: python scripts/package.py --original ORIGINAL.zip --output /outside/project
Does not build, run the app, or read a user data directory.
"""
from pathlib import Path, PurePosixPath
import argparse
import hashlib
import json
import shutil
import zipfile

ROOT = Path(__file__).resolve().parent.parent
GENERATED = {"CHANGED_FILES_RU.md", "verification/changed-files.json", "verification/SHA256SUMS.txt"}


def excluded(name):
    path = PurePosixPath(name)
    if any(part in {".git", "build", "node_modules", "__pycache__", "data", "private-ai", "outputs", "output"} for part in path.parts):
        return True
    if any(part.startswith("generated-") for part in path.parts):
        return True
    return (path.name == "FIRST_LOGIN.txt" or path.name.startswith(".env")
            or name.endswith((".mv.db", ".trace.db", ".key", ".enc", ".pyc", ".next.jar")))


def digest(path):
    value = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(chunk)
    return value.hexdigest()


def files():
    result = {}
    for path in sorted(ROOT.rglob("*")):
        relative = path.relative_to(ROOT).as_posix()
        if path.is_symlink():
            raise RuntimeError("Refusing to follow a symlink in the package: " + relative)
        if path.is_file() and not excluded(relative):
            result[relative] = path
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--original", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    output = args.output.resolve()
    if output == ROOT or ROOT in output.parents:
        raise SystemExit("Output must be outside the source project.")
    output.mkdir(parents=True, exist_ok=True)
    original = args.original.resolve()
    old = {}
    with zipfile.ZipFile(original) as archive:
        for entry in archive.infolist():
            if entry.is_dir() or not entry.filename.startswith("ZerdeAI_Project/"):
                continue
            name = entry.filename[len("ZerdeAI_Project/"):]
            if excluded(name):
                continue
            old[name] = hashlib.sha256(archive.read(entry)).hexdigest()

    current = files()
    names = set(current) | GENERATED
    entries = []
    for name in sorted(names | set(old)):
        if name in GENERATED:
            entries.append({"path": name, "status": "modified" if name in old else "added",
                            "sha256": None, "note": "Generated manifest; omitted from its own content hash graph."})
            continue
        after = digest(current[name]) if name in current else None
        before = old.get(name)
        if before != after:
            entries.append({"path": name, "status": "added" if before is None else "removed" if after is None else "modified",
                            "original_sha256": before, "sha256": after})
    counts = {status: sum(item["status"] == status for item in entries) for status in ("added", "modified", "removed")}
    manifest = {"version": "2.5.0-review.1", "date": "2026-12-01", "original_archive": original.name,
                "original_archive_sha256": digest(original), "comparison": "SHA-256 content, excluding build/cache/user-data paths",
                "counts": counts, "entries": entries}
    (ROOT / "verification/changed-files.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    lines = ["# Изменённые файлы ZerdeAI 2.5.0-review.1", "", "Сравнение по SHA-256 с предоставленным `ZerdeAI_Project.zip`. Дата: 01.12.2026.", "",
             "Изменено: **%d**. Добавлено: **%d**. Удалено из поставляемой части проекта: **%d**." % (counts["modified"], counts["added"], counts["removed"]), "",
             "Временные каталоги сборки, кэши и пользовательские данные исключены. В архив включены исходники, пересобранный JAR, прежние runtime/библиотеки, документы и результаты проверок.", "",
             "Подробные прежние/новые хеши: `verification/changed-files.json`. Полный контрольный список файлов поставки: `verification/SHA256SUMS.txt`. Сам файл SHA256SUMS не может включать собственный хеш.", ""]
    for status, title in (("modified", "Изменены"), ("added", "Добавлены"), ("removed", "Удалены")):
        subset = [item for item in entries if item["status"] == status]
        lines.extend(["## " + title, ""])
        lines.extend(["- `" + item["path"] + "`" for item in subset] or ["Нет."])
        lines.append("")
    (ROOT / "CHANGED_FILES_RU.md").write_text("\n".join(lines), encoding="utf-8")
    current = files()
    checksums = "".join(digest(path) + "  " + name + "\n" for name, path in current.items() if name != "verification/SHA256SUMS.txt")
    (ROOT / "verification/SHA256SUMS.txt").write_text(checksums, encoding="utf-8")
    current = files()

    # Verify that the binary really contains the final browser resources.
    with zipfile.ZipFile(ROOT / "EduTestSuite.jar") as jar:
        for name, path in current.items():
            if name.startswith("web/") or name == "assets/fonts/DejaVuSans.ttf":
                if jar.read(name) != path.read_bytes():
                    raise RuntimeError("Rebuild the JAR before packaging: " + name)
        majors = sorted({int.from_bytes(jar.read(name)[6:8], "big") for name in jar.namelist() if name.endswith(".class")})
        if majors != [61]:
            raise RuntimeError("Unexpected application bytecode version: " + str(majors))

    target = output / "ZerdeAI_Improved.zip"
    print("Packaging %d files into %s" % (len(current), target), flush=True)
    with zipfile.ZipFile(target, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
        for name, path in current.items():
            archive.write(path, "ZerdeAI_Project/" + name)
    print("Checking complete ZIP CRC...", flush=True)
    with zipfile.ZipFile(target) as archive:
        bad = archive.testzip()
        if bad is not None:
            raise RuntimeError("ZIP CRC failed: " + bad)
        if len(archive.infolist()) != len(current):
            raise RuntimeError("Archive file count mismatch.")
        if hashlib.sha256(archive.read("ZerdeAI_Project/EduTestSuite.jar")).hexdigest() != digest(ROOT / "EduTestSuite.jar"):
            raise RuntimeError("Packaged application JAR mismatch.")
    archive_hash = digest(target)
    (output / "ZerdeAI_Improved.zip.sha256").write_text(archive_hash + "  ZerdeAI_Improved.zip\n", encoding="utf-8")
    copies = {
        "docs/MODERNIZATION_REPORT_RU.md": "ZerdeAI_Implementation_Report_RU.md",
        "INSTALL_AND_UPDATE_RU.md": "ZerdeAI_Install_and_Update_RU.md",
        "CHANGED_FILES_RU.md": "ZerdeAI_Changed_Files_RU.md",
        "verification/TEST_RESULTS_RU.md": "ZerdeAI_Test_Results_RU.md",
        "migrations/003_learning_records.md": "ZerdeAI_Data_Migration_RU.md",
        "docs/screenshots/modern/profile-light-desktop.png": "ZerdeAI_Analytics_Preview.png",
    }
    for source, destination in copies.items():
        shutil.copyfile(ROOT / source, output / destination)
    report = {"archive": target.name, "bytes": target.stat().st_size, "sha256": archive_hash,
              "files": len(current), "uncompressed_bytes": sum(path.stat().st_size for path in current.values()),
              "zip_crc": "passed", "packaged_jar_matches": True, "web_assets_match_jar": True,
              "application_class_major_versions": majors, "changes": counts,
              "scope": "Local package integrity checks; not a deployment or Windows test."}
    (output / "ZerdeAI_Delivery_Checks.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()
