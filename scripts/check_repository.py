"""Offline checks for tracked documentation, sensitive paths and Kotlin boundaries."""
import os
import re
import subprocess
import sys
from pathlib import Path, PurePosixPath
from urllib.parse import unquote, urlsplit

REQUIRED = {"AGENTS.md", "README.md", "README.ru.md", "ROADMAP.md", "ROADMAP.ru.md"}
GUIDES = "index architecture ui protocol storage media testing release".split()
REQUIRED.update(f"agent_docs/{name}.md" for name in GUIDES)
SENSITIVE = re.compile(
    r"(^|/)(\.env(\..*)?|local\.properties|id_(rsa|ed25519)|"
    r"[^/]+\.(jks|keystore|p12|pfx|session\.json|db|sqlite3?|apk|aab))$", re.I
)
# Existing reverse dependencies. Remove each exception with its last use.
LEGACY = {
    ("core/rust/MaxRepository.kt", "dev.maxgram.app.feature.chat.ChatScrollMemory"),
    ("core/rust/MaxRepository.kt", "dev.maxgram.app.feature.chat.ScrollAnchorPolicy"),
    ("core/rust/MessageRepository.kt", "dev.maxgram.app.feature.chat.loadRecentChatHistory"),
}


def boundaries(path, source):
    relative = path.split("/dev/maxgram/app/")[-1]
    core = relative.startswith("core/")
    for number, line in enumerate(source.splitlines(), 1):
        match = re.match(r"^\s*import\s+([\w.*]+)", line)
        if not match:
            continue
        target = match[1]
        if (relative, target) in LEGACY:
            continue
        if core and target.startswith(("dev.maxgram.app.feature.", "dev.maxgram.app.ui.",
                                       "androidx.compose.")):
            yield f"{path}:{number}: core cannot import {target}"
        if not relative.startswith("core/rust/") and target.startswith(
            "dev.maxgram.app.core.rust.uniffi."
        ) and target.split(".")[-1] in {"*", "MaxAndroidBridge", "createBridge"}:
            yield f"{path}:{number}: access the native bridge through a repository"


def links(path, source, paths):
    for raw in re.findall(r"\]\(([^)\s]+)", source):
        url = urlsplit(raw)
        if url.scheme or url.netloc:
            continue
        target = (path.parent / unquote(url.path)) if url.path else path
        try:
            name = Path(os.path.abspath(target)).relative_to(Path.cwd()).as_posix()
        except ValueError:
            yield f"{path}: link outside repository {raw}"
            continue
        if name not in paths:
            yield f"{path}: missing tracked target {raw}"
        elif url.fragment and target.suffix == ".md":
            headers = re.findall(r"^#+\s+(.+)$", target.read_text("utf-8"), re.M)
            anchors = {re.sub(r"[^\w -]", "", h.lower()).replace(" ", "-") for h in headers}
            if unquote(url.fragment) not in anchors:
                yield f"{path}: missing heading {raw}"


def check(files):
    paths = set(files)
    for name in files:
        paths.update(p.as_posix() for p in PurePosixPath(name).parents)
    for name in sorted(REQUIRED - files):
        yield f"Missing required document {name}"
    for name in sorted(files):
        path = Path(name)
        if SENSITIVE.search(name):
            yield f"Private or generated path tracked: {name}"
        if path.is_symlink() or not path.is_file():
            yield f"Expected a regular file: {name}"
        elif name.endswith(".md"):
            source = path.read_text("utf-8")
            if name in REQUIRED and not source.strip():
                yield f"Empty document {name}"
            yield from links(path, source, paths)
        elif name.startswith("app/src/") and name.endswith(".kt"):
            yield from boundaries(name, path.read_text("utf-8"))


if __name__ == "__main__":
    tracked = subprocess.check_output(["git", "ls-files", "-z"]).decode().split("\0")
    errors = list(check(set(filter(None, tracked))))
    for error in errors:
        print(error, file=sys.stderr)
    print(f"Repository checks: {len(errors)} errors")
    sys.exit(bool(errors))
