"""Makes the map of the second screen and the gravestone on it, screen/src/commonMain/composeResources/drawable-ldpi/companion_map.webp and companion_grave.webp,
from the pictures of the installed Dota.

Run it when a patch changes the map, Pillow is needed:

    python feature/companion/tools/build_map.py --game "N:/SteamLibrary/steamapps/common/dota 2 beta"

Look at the picture afterwards. MapPlaces.kt (runes, fountains, shops) and the river of StoryTeller.kt and WardMap.kt are kept by hand.
"""
import argparse
import re
import struct
from pathlib import Path

from PIL import Image, ImageFilter

from build_catalog import ROOT, read_vpk_bytes

PICTURE = "materials/overviews/dota_psd.vtex_c"
PLACE = "resource/overviews/dota.txt"
GRAVE = "panorama/images/compendium/international2018/underhollow_tombstone_psd.vtex_c"
PICTURES = ROOT / "feature/companion/screen/src/commonMain/composeResources/drawable-ldpi"
OUT = PICTURES / "companion_map.webp"
BGRA = 28

# the light edge of the gravestone, pixels, and its color, Palette.ink
EDGE = 5
INK = (247, 239, 228)


def decode(file: bytes) -> Image.Image:
    """A texture of Source 2 without compression: the header is in the block DATA, the pixels are at the end."""
    table, count = struct.unpack_from("<II", file, 8)
    for block in range(8 + table, 8 + table + 12 * count, 12):
        if file[block:block + 4] == b"DATA":
            header = block + 4 + struct.unpack_from("<I", file, block + 4)[0]
    width, height = struct.unpack_from("<HH", file, header + 20)
    if file[header + 26] != BGRA:
        raise SystemExit(f"the picture is in another format now: {file[header + 26]}")
    return Image.frombytes("RGBA", (width, height), file[-width * height * 4:], "raw", "BGRA")


def outlined(stone: Image.Image) -> Image.Image:
    """The stone is dark and so is the map: brighter and with a light edge it is seen when it is small."""
    picture = Image.new("RGBA", (stone.width + 4 * EDGE, stone.height + 4 * EDGE))
    picture.paste(stone, (2 * EDGE, 2 * EDGE))
    shape = picture.getchannel("A")
    bright = Image.merge("RGB", picture.split()[:3]).point(lambda value: min(255, round(value * 1.45 + 12)))
    edge = Image.new("RGB", picture.size, INK)
    edge.paste(bright, mask=shape)
    edge.putalpha(shape.filter(ImageFilter.MaxFilter(2 * EDGE + 1)).filter(ImageFilter.GaussianBlur(1)))
    return edge.crop(edge.getbbox())


def main():
    arguments = argparse.ArgumentParser()
    arguments.add_argument("--game", type=Path, required=True)
    files = read_vpk_bytes(arguments.parse_args().game / "game/dota/pak01_dir.vpk", {PICTURE, PLACE, GRAVE})
    place = files[PLACE].decode("utf-8")
    picture = decode(files[PICTURE]).convert("RGB")
    # a black frame is around the map
    inside = picture.point(lambda value: 255 if value > 8 else 0).getbbox()
    picture.crop(inside).save(OUT, quality=88, method=6)
    left, scale = (float(re.search(rf"{key}\s+(-?[\d.]+)", place)[1]) for key in ("pos_x", "scale"))
    print(OUT, OUT.stat().st_size, inside, "of", picture.size)
    outlined(decode(files[GRAVE])).save(PICTURES / "companion_grave.webp", lossless=True, method=6)
    print("MatchMap.kt, HALF_PICTURE:", -(left + inside[0] * scale), "right", left + inside[2] * scale)


if __name__ == "__main__":
    main()
