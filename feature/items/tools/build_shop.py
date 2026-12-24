"""Makes the whole shop for the iPhone: feature/items/domain/data/src/iosMain/resources/items/shop.json.

Android starts with items.db of 2023 and syncs it with items/removed.json and items/list.json of the assets (ItemsRepositoryImpl).
The iPhone has no database, so the same is done here once. Run it after core/parser has changed one of the two files or after a change of
items.db, standard library only:

    python feature/items/tools/build_shop.py
"""
import json
import sqlite3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DATABASE = ROOT / "feature/items/domain/impl/src/main/assets/items.db"
ITEMS = ROOT / "core/database/src/main/assets/items"
OUT = ROOT / "feature/items/domain/data/src/iosMain/resources/items/shop.json"


def read(name):
    return json.loads((ITEMS / name).read_text(encoding="utf-8"))


def main():
    database = sqlite3.connect(f"{DATABASE.as_uri()}?mode=ro", uri=True)
    rows = database.execute("SELECT name, type FROM ItemsTable ORDER BY rowid").fetchall()
    database.close()
    removed = set(read("removed.json"))
    shop = {}
    for name, section in rows:
        if name not in removed:
            shop.setdefault(name, section)
    # a known item keeps its place and gets its new section, a new one goes to the end
    shop.update((entry["name"], entry["type"]) for entry in read("list.json"))

    lines = (json.dumps({"name": name, "type": section}, ensure_ascii=False) for name, section in shop.items())
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("[\n" + ",\n".join(lines) + "\n]\n", encoding="utf-8", newline="\n")
    print(f"{len(shop)} items: {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
