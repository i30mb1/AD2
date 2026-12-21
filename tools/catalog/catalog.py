"""Build content-addressed AD2 archives. Only the publish step has access to the signing key."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import time
from urllib.request import urlopen
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'core/database/src/main/assets'
DB = ROOT / 'feature/items/domain/impl/src/main/assets/items.db'
PUBLIC_KEY = ROOT / 'core/game-data/src/main/res/values/catalog.xml'


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def read(path):
    return json.loads((ASSETS / path).read_bytes())


def encode(obj):
    return json.dumps(obj, sort_keys=True, ensure_ascii=False, separators=(',', ':'), allow_nan=False).encode()


def archive(out, files):
    require(0 < len(files) <= 6000, 'Invalid archive entry count')
    require(sum(map(len, files.values())) <= 96_000_000, 'Archive exceeds device extraction limit')
    path = out / 'pending.zip'
    with zipfile.ZipFile(path, 'w') as package:
        for name, content in sorted(files.items()):
            require(0 < len(content) <= 4_000_000 and len(name) <= 240, name)
            require(not (set(name.split('/')) & {'', '.', '..'}) and '\\' not in name, name)
            package.writestr(zipfile.ZipInfo(name), content, compress_type=zipfile.ZIP_DEFLATED)
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    length = path.stat().st_size
    require(length <= 32_000_000, 'Archive exceeds device download limit')
    path.replace(out / f'{digest}.zip')
    return {'sha256': digest, 'bytes': length}


def image_refs(value):
    if isinstance(value, dict):
        for part in value.values():
            yield from image_refs(part)
    elif isinstance(value, list):
        for part in value:
            yield from image_refs(part)
    elif isinstance(value, str) and value.startswith(('heroes/', 'images/', 'items/')) and value.endswith(('.webp', '.png')):
        yield value


def build(out, patch, revision):
    require(re.fullmatch(r'[0-9]+\.[0-9]+[a-z]?', patch), 'Unexpected patch number')
    heroes = read('heroes/list.json')
    names = read('items/names.json')
    require(len(heroes) >= 120 and len(names) >= 180, 'Incomplete Valve feed')
    # The checked-in item list is relative to the shipped Room database. Materialize all sections.
    with sqlite3.connect(f'file:{DB}?mode=ro&immutable=1', uri=True) as db:
        sections = dict(db.execute('SELECT name, type FROM ItemsTable'))
    for deleted in read('items/removed.json'):
        sections.pop(deleted, None)
    sections.update({row['name']: row['type'] for row in read('items/list.json')})
    require(sections.keys() == names.keys(), 'Inconsistent item lists')
    items = [{'name': key, 'type': section} for key, section in sections.items()]
    files = {'heroes/list.json': encode(heroes), 'items/list.json': encode(items), 'items/names.json': encode(names)}
    images = {}
    for file in ASSETS.rglob('*.webp'):
        image = file.read_bytes()
        # The parser keeps PNG bytes with a .webp extension on hosts without ffmpeg.
        require((image[:4] == b'RIFF' and image[8:12] == b'WEBP') or image.startswith(b'\x89PNG\r\n\x1a\n'), file)
        images[file.relative_to(ASSETS).as_posix()] = image
    needed = set()
    for group, rows in [('heroes', heroes), ('items', items)]:
        keys = set()
        for row in rows:
            key = row['name'].lower().replace(' ', '_')
            require(key and '/' not in key and '\\' not in key and key not in ('.', '..') and key not in keys, key)
            keys.add(key)
            needed.add(f'{group}/{key}/full.webp')
            for lang in ('ru', 'en'):
                path = f'{group}/{key}/{lang}/description.json'
                obj = read(path)
                require(obj['name'].strip(), path)
                if group == 'heroes':
                    require(obj['key'] == row['key'] and obj['schema'] == 3 and obj['abilities'], path)
                    require(row['attribute'] == obj['primaryAttribute'], path)
                else:
                    require(row['type'] and obj['cost'] is not None, path)
                    for part in obj.get('consistFrom') or []:
                        require(part.endswith('_recipe') or part in names, f'{path} missing component {part}')
                needed.update(image_refs(obj))
                files[path] = encode(obj)
    require(needed <= images.keys(), f'Missing images {needed - images.keys()}')
    out.mkdir(parents=True, exist_ok=True)
    return dict(format=1, revision=revision, patch=patch, minAppVersion=1022,
                data=archive(out, files), images=archive(out, images))


def sign(out):
    private = os.environ.pop('AD2_CATALOG_PRIVATE_KEY').encode()
    public = subprocess.run(['openssl', 'pkey', '-pubout', '-outform', 'DER'], input=private,
                            stdout=subprocess.PIPE, check=True).stdout
    pinned = ET.parse(PUBLIC_KEY).find("./string[@name='catalog_public_key']").text
    require(pinned and base64.b64decode(pinned) == public, 'Signing key differs from the app public key')
    payload = out / 'payload.json'
    document = json.loads(payload.read_bytes())
    for name in ('data', 'images'):
        info = document[name]
        digest = info['sha256']
        require(re.fullmatch(r'[0-9a-f]{64}', digest), 'Invalid archive id')
        package = (out / f'{digest}.zip').read_bytes()
        require(hashlib.sha256(package).hexdigest() == digest and len(package) == info['bytes'], name)
    signature = subprocess.run(['openssl', 'dgst', '-sha256', '-sign', '/dev/stdin', str(payload)],
                               input=private, stdout=subprocess.PIPE, check=True).stdout
    envelope = {'payload': base64.b64encode(payload.read_bytes()).decode(),
                'signature': base64.b64encode(signature).decode()}
    (out / 'manifest.json').write_bytes(encode(envelope))


def latest_patch():
    with urlopen('https://www.dota2.com/datafeed/patchnoteslist?language=english', timeout=30) as response:
        patches = json.load(response)['patches']
    patch = max(patches, key=lambda p: p['patch_timestamp'])['patch_number']
    require(re.fullmatch(r'[0-9]+\.[0-9]+[a-z]?', patch), 'Unexpected patch number')
    return patch


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('command', choices=['patch', 'build', 'sign'])
    parser.add_argument('--out', type=Path, default=ROOT / 'build/catalog')
    parser.add_argument('--patch')
    options = parser.parse_args()
    if options.command == 'patch':
        print(latest_patch())
    elif options.command == 'sign':
        sign(options.out)
    else:
        manifest = build(options.out, options.patch or latest_patch(), int(time.time()))
        (options.out / 'payload.json').write_bytes(encode(manifest))
        print(manifest)
