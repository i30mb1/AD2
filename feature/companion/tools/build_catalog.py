"""Makes the catalog of the second screen: engine/src/commonMain/resources/companion/{items,heroes,neutrals}.json.

Run it again after every patch, standard library only:

    python feature/companion/tools/build_catalog.py --game "N:/SteamLibrary/steamapps/common/dota 2 beta"

--game is the folder of the installed and updated Dota: the prices, the shop and the names are read from its pak01_dir.vpk
(shops.txt is nowhere else, the GitHub trackers do not keep it). The folder names and the ultimates
come from the assets of the app, the numbers of the heroes from its patches/names.json (made by PatchNames.kt of core/parser), the faces from hero_art.json next to this file. That file is kept by hand: a new hero has to be added to
it, the script says which one is missing. Read what it prints, then run the tests of :feature:companion:engine.

The numbers of hero_art.json are for the render of Valve fitted into the middle of a square (all but Broodmother, Jakiro,
Primal Beast and Ringmaster are square already):
https://cdn.cloudflare.steamstatic.com/apps/dota2/videos/dota_react/heroes/renders/<hero without npc_dota_hero_>.png
"""
import argparse
import json
import re
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "core/database/src/main/assets"
OUT = ROOT / "feature/companion/engine/src/commonMain/resources/companion"
HERO_ART = Path(__file__).with_name("hero_art.json")

# The sections of shops.txt that are on the screen of a normal match. The others are side shops that the map has no more,
# copies for the time before the horn and events.
SHOP = (
    "consumables", "attributes", "weapons_armor", "misc",
    "basics", "support", "magics", "defense", "weapons", "artifacts",
)
SECRET_SHOP = "secretshop"

# Seconds.
LONG = 40

# Not on the shelves, but made by buying the same recipe once more: Dota sends these names when the hero has them.
NEXT_LEVELS = ("dagon_2", "dagon_3", "dagon_4", "dagon_5", "travel_boots_2")


def read_vpk(directory: Path, names):
    """The texts of a Valve archive, by name."""
    return {name: data.decode("utf-8-sig") for name, data in read_vpk_bytes(directory, names).items()}


def read_vpk_bytes(directory: Path, names):
    """The files of a Valve archive, by name. The table is in *_dir.vpk, the bytes are in the numbered neighbours."""
    with directory.open("rb") as file:
        signature, version, size = struct.unpack("<III", file.read(12))
        if signature != 0x55AA1234 or version not in (1, 2):
            raise SystemExit(f"{directory} is not a vpk archive that this script can read")
        file.seek(28 if version == 2 else 12)
        table = file.read(size)
    place = 0

    def text():
        nonlocal place
        end = table.index(0, place)
        value = table[place:end].decode("utf-8", "replace")
        place = end + 1
        return value

    found = {}
    while extension := text():
        while folder := text():
            while name := text():
                _, preload, archive, offset, length, _ = struct.unpack_from("<IHHIIH", table, place)
                place += 18
                path = f"{folder}/{name}.{extension}"
                if path in names:
                    with directory.with_name(directory.name.replace("_dir", f"_{archive:03}")).open("rb") as file:
                        file.seek(offset)
                        found[path] = table[place:place + preload] + file.read(length)
                place += preload
    if missing := set(names) - set(found):
        raise SystemExit(f"not in the game: {sorted(missing)}")
    return found


def parse(text: str):
    """Valve KeyValues as lists of (key, value): a key can be there many times."""
    tokens = iter(re.findall(r'"(?:[^"\\]|\\.)*"|//[^\n]*|[{}]|[^\s{}"]+', text))

    def block():
        pairs, key = [], None
        for token in tokens:
            if token.startswith("//") or token.startswith("["):
                continue
            if token == "}":
                return pairs
            if token == "{":
                pairs.append((key, block()))
                key = None
            elif key is None:
                key = token.strip('"')
            else:
                pairs.append((key, token.strip('"')))
                key = None
        return pairs

    return block()


def short(valve: str) -> str:
    return valve.strip().rstrip("*").removeprefix("item_")


def read_names(text: str):
    names = {}
    for name, value in re.findall(r'"DOTA_Tooltip_Ability_item_(\w+)(?::n)?"\s+"([^"]*)"', text, re.IGNORECASE):
        names.setdefault(name.lower(), value.strip())
    return names


def read_recipes(blocks):
    """Item -> its parts and the cost of the recipe, 0 when the parts join without one."""
    recipes = {}
    for valve, block in blocks.items():
        if block.get("ItemRecipe") != "1":
            continue
        # Several lines are different ways to make the same thing (Power Treads, Kaya and Sange): the first one is enough.
        ways = [value for _, value in block.get("ItemRequirements", []) if value]
        if not ways:
            continue
        parts = [short(part) for part in ways[0].split(";") if part.strip()]
        # The next level (Dagon 2, Boots of Travel 2) is made with the recipe of the first one, named among the parts.
        result = short(block["ItemResult"])
        name = next((part for part in parts if part.startswith("recipe_")), f"recipe_{result}")
        cost = int(blocks.get(f"item_{name}", block)["ItemCost"])
        recipes[result] = ([part for part in parts if not part.startswith("recipe_")], cost, name)
    return recipes


def build_items(files):
    blocks = {key: dict(value) for key, value in parse(files["scripts/npc/items.txt"])[0][1] if isinstance(value, list)}
    shelves = dict(parse(files["scripts/shops.txt"])[0][1])
    names = read_names(files["resource/localization/abilities_english.txt"])
    recipes = read_recipes(blocks)
    secret = {short(value) for _, value in shelves[SECRET_SHOP]}
    open_shop = {short(value) for section in SHOP for _, value in shelves[section]}
    folders = {path.parent.name for path in (ASSETS / "items").glob("*/full.webp")}

    items, not_sold = [], []
    for valve in sorted(open_shop | secret | set(NEXT_LEVELS)):
        block = blocks.get(f"item_{valve}", {})
        if not block or block.get("IsObsolete") == "1" or block.get("ItemPurchasable") == "0":
            not_sold.append(valve)
            continue
        name = names[valve]
        key = name.lower().replace(" ", "_")
        parts, recipe, recipe_name = recipes.get(valve, ([], 0, f"recipe_{valve}"))
        items.append({
            "valve": valve,
            "key": key if key in folders else None,
            "name": name,
            "cost": int(block["ItemCost"]),
            "parts": parts,
            "recipeCost": recipe,
            "isSecretShop": valve in secret - open_shop,
            **({"recipe": recipe_name} if recipe_name != f"recipe_{valve}" else {}),
        })
    report("on the shelves, but not sold", not_sold)
    report("no folder in the assets", [f"{item['valve']} ({item['name']})" for item in items if not item["key"]])
    costs = {item["valve"]: item["cost"] for item in items}
    report("parts that are not in the file", sorted({f"{i['valve']}: {p}" for i in items for p in i["parts"] if p not in costs}))
    report("parts and recipe are not the price", [
        f"{i['valve']}: {sum(costs.get(p, 0) for p in i['parts']) + i['recipeCost']} / {i['cost']}"
        for i in items if i["parts"] and sum(costs.get(p, 0) for p in i["parts"]) + i["recipeCost"] != i["cost"]
    ])
    return items


def read_ultimate(hero):
    """The longest one: Dark Willow has two. A short cooldown is not worth counting."""
    found = [(ability["name"], [round(float(level)) for level in ability["cooldown"].split("/")])
             for ability in hero["abilities"] if ability["kind"] == "ultimate" and ability["cooldown"]]
    name, cooldown = max(found, key=lambda pair: pair[1][0], default=(None, [0]))
    return {"name": name, "cooldown": cooldown} if cooldown[0] >= LONG else None


def build_heroes(files):
    in_game = set(re.findall(r"heroes/(npc_dota_hero_\w+)\.txt", files["scripts/npc/npc_heroes.txt"]))
    art = json.loads(HERO_ART.read_text(encoding="utf-8"))
    numbers = {hero["name"]: int(number) for number, hero in json.loads((ASSETS / "patches/names.json").read_text(encoding="utf-8"))["heroes"].items() if "name" in hero}
    heroes = []
    for path in sorted((ASSETS / "heroes").glob("*/en/description.json")):
        hero = json.loads(path.read_text(encoding="utf-8"))
        heroes.append({"valve": hero["key"], "id": numbers[hero["name"]], "key": path.parents[1].name, "name": hero["name"], "art": art.get(hero["key"]), "ultimate": read_ultimate(hero)})
    report("heroes the game does not know", [hero["key"] for hero in heroes if hero["valve"] not in in_game])
    if no_art := [hero["valve"] for hero in heroes if hero["art"] is None]:
        raise SystemExit(f"add to {HERO_ART.name}: {no_art}")
    return heroes


def build_neutrals(text):
    """What can be crafted of the stones of the jungle, by the tier that opens at its minute."""
    def names(block):
        for key, value in block:
            yield from names(value) if isinstance(value, list) else [short(key)] if key.startswith("item_") else []

    tiers = dict(dict(parse(text)[0][1])["neutral_tiers"])
    rows = []
    for tier in map(dict, tiers.values()):
        minutes, seconds = tier["start_time"].split(":")
        rows.append({"start": int(minutes) * 60 + int(seconds), "items": sorted(set(names(tier["item_pools"])))})
    return rows


def report(title, lines):
    print(f"{title}: {len(lines)}")
    for line in lines:
        print("  ", line)


def write(name, rows):
    lines = ",\n".join(json.dumps(row, ensure_ascii=False, separators=(",", ":")) for row in rows)
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / name).write_text(f"[\n{lines}\n]\n", encoding="utf-8", newline="\n")
    print(f"{name}: {len(rows)}")


def main():
    arguments = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    arguments.add_argument("--game", type=Path, default=Path("N:/SteamLibrary/steamapps/common/dota 2 beta"))
    files = read_vpk(arguments.parse_args().game / "game/dota/pak01_dir.vpk", {
        "scripts/npc/items.txt",
        "scripts/npc/npc_heroes.txt",
        "scripts/shops.txt",
        "scripts/npc/neutral_items.txt",
        "resource/localization/abilities_english.txt",
    })
    items = build_items(files)
    write("items.json", items)
    write("heroes.json", build_heroes(files))
    write("neutrals.json", build_neutrals(files["scripts/npc/neutral_items.txt"]))


if __name__ == "__main__":
    main()
