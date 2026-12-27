"""Writes keystore/ from environment variables (CI only). Never prints a value."""
import base64
import os
from pathlib import Path


def escape(value: str) -> str:
    """Escapes a value for java.util.Properties, which reads the file as Latin-1."""
    out = []
    for ch in value:
        if ch in "\\ :=#!":
            out.append("\\" + ch)
        elif 0x20 < ord(ch) < 0x7F:
            out.append(ch)
        else:
            units = ch.encode("utf-16-be")
            out += [f"\\u{units[i]:02x}{units[i + 1]:02x}" for i in range(0, len(units), 2)]
    return "".join(out)


def secret(name: str) -> str:
    value = os.environ.get(name, "").strip("\r\n")
    if not value:
        raise SystemExit(f"Secret {name} is empty or missing")
    return value


folder = Path("keystore")
folder.mkdir(mode=0o700, exist_ok=True)
(folder / "release.jks").write_bytes(base64.b64decode("".join(secret("KEYSTORE_BASE64").split())))
(folder / "keystore.properties").write_text(
    "storeFile=keystore/release.jks\n"
    f"storePassword={escape(secret('KEYSTORE_PASSWORD'))}\n"
    f"keyAlias={escape(secret('KEY_ALIAS'))}\n"
    f"keyPassword={escape(secret('KEY_PASSWORD'))}\n",
    encoding="ascii",
)
