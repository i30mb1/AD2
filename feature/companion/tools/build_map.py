"""Makes the map of the second screen, ui/src/main/res/drawable-nodpi/companion_map.webp, from the minimap of the installed Dota.

Run it when a patch changes the map, Pillow is needed:

    python feature/companion/tools/build_map.py --game "N:/SteamLibrary/steamapps/common/dota 2 beta"

Look at the picture afterwards. MapPlaces.kt (runes, fountains, shops) and the river of StoryTeller.kt are kept by hand.
"""
import argparse
import re
import struct
from pathlib import Path

from PIL import Image

from build_catalog import ROOT, read_vpk_bytes

PICTURE = "materials/overviews/dota_psd.vtex_c"
PLACE = "resource/overviews/dota.txt"
OUT = ROOT / "feature/companion/ui/src/main/res/drawable-nodpi/companion_map.webp"
BGRA = 28


def decode(file: bytes) -> Image.Image:
    """A texture of Source 2 without compression: the header is in the block DATA, the pixels are at the end."""
    table, count = struct.unpack_from("<II", file, 8)
    for block in range(8 + table, 8 + table + 12 * count, 12):
        if file[block:block + 4] == b"DATA":
            header = block + 4 + struct.unpack_from("<I", file, block + 4)[0]
    width, height = struct.unpack_from("<HH", file, header + 20)
    if file[header + 26] != BGRA:
        raise SystemExit(f"the picture is in another format now: {file[header + 26]}")
    return Image.frombytes("RGBA", (width, height), file[-width * height * 4:], "raw", "BGRA").convert("RGB")


def main():
    arguments = argparse.ArgumentParser()
    arguments.add_argument("--game", type=Path, required=True)
    files = read_vpk_bytes(arguments.parse_args().game / "game/dota/pak01_dir.vpk", {PICTURE, PLACE})
    place = files[PLACE].decode("utf-8")
    picture = decode(files[PICTURE])
    # a black frame is around the map
    inside = picture.point(lambda value: 255 if value > 8 else 0).getbbox()
    picture.crop(inside).save(OUT, quality=88, method=6)
    left, scale = (float(re.search(rf"{key}\s+(-?[\d.]+)", place)[1]) for key in ("pos_x", "scale"))
    print(OUT, OUT.stat().st_size, inside, "of", picture.size)
    print("DeathMap.kt, HALF_PICTURE:", -(left + inside[0] * scale), "right", left + inside[2] * scale)


if __name__ == "__main__":
    main()
