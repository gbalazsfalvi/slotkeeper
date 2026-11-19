#!/usr/bin/env python3
"""Validate the exact private bootstrap inventory without printing its file contents."""
from pathlib import Path
import hashlib
import re
import sys

REQUIRED = {
    "issuer/identity.p12", "issuer/trust.p12", "issuer/signing.key",
    "receiver1/identity.p12", "receiver1/trust.p12", "receiver1/signing.pub",
    "receiver2/identity.p12", "receiver2/trust.p12", "receiver2/signing.pub",
    "health/identity.p12", "health/trust.p12",
}


def validate(directory: Path) -> None:
    """Reject missing, partial, changed, escaping or symlinked material before Docker starts."""
    if directory.is_symlink():
        raise ValueError("Private material must use an owned directory.")
    root = directory.resolve(strict=True)
    marker = root / "complete.sha256"
    if marker.is_symlink() or marker.stat().st_size > 4096:
        raise ValueError("Private inventory must be a regular owned file.")
    seen: set[str] = set()
    for line in marker.read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([0-9a-f]{64})  ([a-z0-9/.-]+)", line)
        if not match or match[2] not in REQUIRED or match[2] in seen:
            raise ValueError("Unknown, duplicate or invalid private inventory entry.")
        digest, name = match.groups()
        file = root / name
        if file.is_symlink() or file.parent.is_symlink() or not file.is_file():
            raise ValueError("Private material must use regular owned files.")
        if not file.resolve().is_relative_to(root) or hashlib.sha256(file.read_bytes()).hexdigest() != digest:
            raise ValueError("Private material inventory mismatch.")
        seen.add(name)
    if seen != REQUIRED:
        raise ValueError("Private material inventory is incomplete.")


if __name__ == "__main__":
    try:
        if len(sys.argv) != 2:
            raise ValueError("Expected a private material directory.")
        validate(Path(sys.argv[1]))
    except (ValueError, OSError):
        sys.exit("Private material admission failed; inspect the owned runtime locally.")
