"""Compare the current packet constants with a local Mojang bedrock-protocol-docs tag."""
import json
from pathlib import Path
import re
import sys

source = Path(__file__).resolve().parents[1] / "src/main/java/com/jaiden/steorra/core/network/bedrock/BedrockProtocol.java"
code = source.read_text()
version = int(re.search(r"PROTOCOL_VERSION = (\d+)", code)[1])
schemas = {}
for path in (Path(sys.argv[1]) / "json").glob("*Packet.json"):
    schema = json.loads(path.read_text(encoding="utf8"))
    value = schema.get("$metaProperties", {}).get("[cereal:packet]")
    if value is not None:
        schemas[path.stem.lower()] = (schema["x-protocol-version"], value)

checked = 0
for name, raw in re.findall(r"int (\w+_PACKET) = (0x\w+);", code):
    if name.startswith("LEGACY_"):
        continue
    key = name.replace("_", "").lower().replace("availableentity", "availableactor")
    expected = (version, int(raw, 16))
    if schemas.get(key) != expected:
        raise SystemExit(f"{name} declares {expected}, schema has {schemas.get(key)}")
    checked += 1
if not checked:
    raise SystemExit("No packet constants found")
print(f"Verified {checked} packet IDs for protocol {version}")
