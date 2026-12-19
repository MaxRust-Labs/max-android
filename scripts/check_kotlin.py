"""Run Detekt with ktlint rules against the base tree and the working tree."""
import argparse
import hashlib
import subprocess
import tempfile
import urllib.request
import xml.etree.ElementTree as ET
import zipfile
from collections import Counter
from pathlib import Path

MAVEN = "https://repo.maven.apache.org/maven2/io/gitlab/arturbosch/detekt"
TOOLS = {
    "detekt-cli": ("-all", "3afe89a11120303c73c9bdda3d8fe558dd9070a6937d27819ddc04b275381245"),
    "detekt-formatting": ("", "a18a3f680d232ad746ccec3d5a251776ce39131b395c455b92e1bb0a9e8fb6ba"),
}


def install(directory):
    directory.mkdir(parents=True, exist_ok=True)
    for tool, (suffix, digest) in TOOLS.items():
        jar = directory / f"{tool}.jar"
        if not jar.exists():
            url = f"{MAVEN}/{tool}/1.23.8/{tool}-1.23.8{suffix}.jar"
            urllib.request.urlretrieve(url, jar)
        if hashlib.sha256(jar.read_bytes()).hexdigest() != digest:
            raise RuntimeError(f"Unexpected checksum for {jar}")


def findings(root, tools, report, config=None):
    command = [
        "java", "-jar", str(tools / "detekt-cli.jar"),
        "--plugins", str(tools / "detekt-formatting.jar"),
        "--input", "app/src,app/build.gradle.kts,build.gradle.kts,settings.gradle.kts",
        "--build-upon-default-config", "--base-path", ".", "--report", f"xml:{report}",
    ]
    if config is not None and config.exists():
        command.extend(["--config", str(config)])
    result = subprocess.run(command, cwd=root, stdout=subprocess.DEVNULL)
    # Detekt exits 2 on findings, other nonzero codes indicate a tool failure.
    if result.returncode not in (0, 2):
        result.check_returncode()
    problems, locations = parse_report(root, report)
    if result.returncode and not problems:
        result.check_returncode()
    return problems, locations


def parse_report(root, report):
    problems = Counter()
    locations = {}
    for file in ET.parse(report).findall("file"):
        name = Path(file.attrib["name"]).as_posix()
        lines = (root / name).read_text("utf-8").split("\n")
        for error in file.findall("error"):
            info = error.attrib
            number = int(info["line"])
            # Some ktlint diagnostics point to EOF or the file as a whole.
            line = lines[number - 1] if 1 <= number <= len(lines) else None
            key = (name, info["source"], info["message"], line)
            problems[key] += 1
            locations[key] = number
    return problems, locations


def main(base):
    tools = Path("build/tools").resolve()
    config = Path("config/detekt/detekt.yml").resolve()
    install(tools)
    with tempfile.TemporaryDirectory() as tmp:
        folder = Path(tmp)
        archive = folder / "base.zip"
        subprocess.run(["git", "archive", "--format=zip", "-o", str(archive), base,
                        "--", "."],
                       check=True)
        with zipfile.ZipFile(archive) as source:
            source.extractall(folder / "base")
        old, _ = findings(folder / "base", tools, folder / "old.xml", config)
        current, locations = findings(Path.cwd(), tools, folder / "current.xml", config)
        added = current - old
        for key in added:
            path, rule, message, _ = key
            print(f"{path}:{locations[key]} {rule}: {message}")
        print(f"Detekt + formatting: {old.total()} base, {current.total()} current, "
              f"{added.total()} new")
        return bool(added)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("base", nargs="?", default="origin/main")
    raise SystemExit(main(parser.parse_args().base))
