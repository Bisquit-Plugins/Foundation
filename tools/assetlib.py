"""Shared helpers for the asset tools. Paths are relative to the repository root."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# The 1.12.2 reference sources live next to the main checkout, not inside git worktrees.
REFERENCE = Path("/Users/yolki/IdeaProjects/BisquitSpace")
# Minecraft 26.4 with NeoForge: sources, and the vanilla assets/ and data/ the mod builds against.
VANILLA = REFERENCE / "mc-sources-26.4"
MOD_ID = "foundation"
ASSETS = ROOT / "src/main/resources/assets" / MOD_ID
ASSET_MAP = ROOT / "tools/asset_map.json"

# Source namespace -> (assets directory, suffix used when two sources collide on one path).
SOURCES = {
    "galacticraftcore": (REFERENCE / "Galacticraft-Legacy/src/main/resources/assets/galacticraftcore", "core"),
    "galacticraftplanets": (REFERENCE / "Galacticraft-Legacy/src/main/resources/assets/galacticraftplanets", "planets"),
    "galaxyspace": (REFERENCE / "GalaxySpace/src/main/resources/assets/galaxyspace", "gs"),
    "asmodeuscore": (REFERENCE / "AsmodeusCore-src/assets/asmodeuscore", "ac"),
}

_asset_map = None


def asset_map():
    """Old `namespace:path/with.ext` (lowercased) -> new path under assets/foundation, as written by import_assets.py."""
    global _asset_map
    if _asset_map is None:
        _asset_map = json.loads(ASSET_MAP.read_text())
    return _asset_map


def map_texture(ref, default_namespace="minecraft"):
    """Translate a 1.12 texture reference such as `galacticraftcore:blocks/tin` to `foundation:block/tin`.
    References into `minecraft` get only the blocks/ -> block/ and items/ -> item/ rename. Unknown ones are returned unchanged."""
    if ref.startswith("#"):
        return ref
    namespace, _, path = ref.rpartition(":")
    namespace = namespace or default_namespace
    if namespace == "minecraft":
        return "minecraft:" + re.sub(r"^(block|item)s/", r"\1/", path)
    new = asset_map().get(f"{namespace}:textures/{path.lower()}.png")
    return f"{MOD_ID}:{new[len('textures/'):-len('.png')]}" if new else ref


def read_lang(path):
    """Parse a 1.12 .lang file into a dict."""
    raw = path.read_bytes()
    try:
        text = raw.decode("utf-8-sig")
    except UnicodeDecodeError:
        text = raw.decode("latin-1")
    entries = {}
    for line in text.splitlines():
        if not line.strip() or line.lstrip().startswith("#") or "=" not in line:
            continue
        key, _, value = line.partition("=")
        entries[key.strip()] = value.replace("\\n", "\n")
    return entries
