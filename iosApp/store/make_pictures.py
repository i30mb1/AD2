"""The pictures of the App Store: the screens of the app in a frame, with words over them.

    gh workflow run ios-store.yml                               - the cloud Mac takes the screens
    gh run download <id> -D iosApp/store/pictures/raw
    python iosApp/store/make_pictures.py [folder with the screens] [folder for the result]

The result is pictures/<language>/<iphone_6.9 | iphone_6.3 | ipad_13>/1.png … in the order of the store page.
Needs Chrome, Pillow and the font Montserrat.
"""
import os, shutil, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
RAW = Path(sys.argv[1] if len(sys.argv) > 1 else HERE / 'pictures/raw').resolve()
OUT = Path(sys.argv[2] if len(sys.argv) > 2 else HERE / 'pictures').resolve()
CHROME = next(p for p in (
    shutil.which('chrome'), shutil.which('google-chrome'),
    'C:/Program Files/Google/Chrome/Application/chrome.exe',
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
) if p and os.path.exists(p))

RED, GOLD, GREEN, BLUE = '#b3261e', '#c98f2b', '#2f8f4e', '#2b6cb0'

# the screens (more than one - a fan, the first is in front), the light behind, the words over them
PAGES = [
    (['hero'], RED, dict(ru=('ГЕРОИ', 'Каждый герой<br>в цифрах'), en=('HEROES', 'Every hero<br>in numbers'))),
    (['match'], GOLD, dict(ru=('МОЙ МАТЧ', 'Подсказки,<br>пока вы играете'), en=('MY MATCH', 'Tips while<br>you play'))),
    (['guide'], GREEN, dict(ru=('ГАЙДЫ', 'Сборки<br>из свежих матчей'), en=('GUIDES', 'Builds from<br>fresh matches'))),
    (['games'], GOLD, dict(ru=('МИНИ-ИГРЫ', 'Четыре игры<br>по Доте'), en=('MINI-GAMES', 'Four games<br>about Dota'))),
    (['show', 'invoker', 'mid'], BLUE, dict(ru=('ПО WI-FI', 'Играйте с друзьями<br>до 6 человек'), en=('OVER WI-FI', 'Play with friends,<br>up to 6 players'))),
    (['item'], GOLD, dict(ru=('ПРЕДМЕТЫ', 'Рецепты, цены<br>и советы'), en=('ITEMS', 'Recipes, prices<br>and tips'))),
    (['matches'], RED, dict(ru=('ТУРНИРЫ', 'Расписание<br>и результаты'), en=('TOURNAMENTS', 'Schedule<br>and results'))),
    (['heroes'], BLUE, dict(ru=('128 ГЕРОЕВ', 'Вся Дота<br>в кармане'), en=('128 HEROES', 'All of Dota<br>in your pocket'))),
]

# the folder of the screens, the sizes Apple takes, the width of the device and its corners as a part of the width of the picture
DEVICES = {
    'iphone': dict(sizes={'iphone_6.9': (1320, 2868), 'iphone_6.3': (1206, 2622)}, device=0.80, corner=0.105, title=0.084, island=True),
    'ipad': dict(sizes={'ipad_13': (2064, 2752)}, device=0.76, corner=0.030, title=0.066, island=False),
}

STYLE = '''
* { margin: 0; box-sizing: border-box }
body { width: %(w)dpx; height: %(h)dpx; overflow: hidden; background: #15161a; position: relative; font-family: Montserrat, sans-serif; text-align: center }
.light { position: absolute; inset: 0; background: radial-gradient(ellipse 85%% 48%% at 50%% 66%%, %(light)s99, transparent 72%%) }
.words { position: absolute; inset: -30%%; transform: rotate(-18deg); color: #ffffff08; font-weight: 800; font-size: %(mark)dpx; line-height: 2.6; word-spacing: .6em; text-align: left }
.kicker { position: relative; padding-top: %(top)dpx; color: #dba43c; font-weight: 700; font-size: %(kicker)dpx; letter-spacing: .2em; text-indent: .2em }
h1 { position: relative; margin-top: %(gap)dpx; color: #f7f0e2; font-weight: 800; font-size: %(title)dpx; line-height: 1.14; letter-spacing: -.01em }
.device { position: absolute; left: 50%%; top: %(device_top)dpx; width: %(device)dpx; margin-left: -%(half)dpx; padding: %(rim)dpx; background: #050506; border-radius: %(outer)dpx;
  box-shadow: inset 0 0 0 %(edge)dpx #565a63, 0 %(rim)dpx %(blur)dpx #000c }
.device img { display: block; width: 100%%; border-radius: %(inner)dpx }
.island { position: absolute; left: 50%%; top: %(island_top)dpx; width: %(island_w)dpx; height: %(island_h)dpx; margin-left: -%(island_half)dpx; background: #000; border-radius: 99px }
.side1 { transform: translate(-31%%, 9%%) rotate(-9deg) scale(.86) }
.side2 { transform: translate(31%%, 9%%) rotate(9deg) scale(.86) }
.fan { transform: scale(.88); transform-origin: 50%% 0 }
'''


def page(kind, language, screens, light, words, w, h):
    d = DEVICES[kind]
    device = round(w * d['device']); rim = round(w * .014); screen = device - 2 * rim
    title = round(w * d['title'])
    top = round(h * .042)
    style = STYLE % dict(
        w=w, h=h, light=light, mark=w * .055, top=top, kicker=w * .029 if d['island'] else w * .024, gap=h * .008, title=title,
        device_top=top + w * .036 + h * .014 + title * 2.28 + h * .024, device=device, half=device / 2, rim=rim, edge=max(3, w * .0028), blur=w * .07,
        outer=w * d['corner'] + rim, inner=w * d['corner'],
        # the real place of the camera, the screen is 440 points wide
        island_top=rim + screen * 14 / 440, island_w=screen * 126 / 440, island_h=screen * 37 / 440, island_half=screen * 63 / 440)
    island = '<div class="island"></div>' if d['island'] else ''
    places = ['fan' if len(screens) > 1 else '', 'side1', 'side2']
    devices = [f'<div class="device {place}"><img src="{(RAW / f"store-{kind}" / kind / language / f"{name}.png").as_uri()}">{island}</div>' for name, place in zip(screens, places)]
    return (f'<!doctype html><meta charset="utf-8"><style>{style}</style><div class="light"></div><div class="words">{"About&nbsp;Dota " * 900}</div>'
            f'<div class="kicker">{words[0]}</div><h1>{words[1]}</h1>' + ''.join(reversed(devices)))


def make(job):
    path, kind, language, screens, light, words, (w, h) = job
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        html = Path(work) / 'page.html'; html.write_text(page(kind, language, screens, light, words, w, h), encoding='utf-8')
        shot = Path(work) / 'shot.png'
        subprocess.run([CHROME, '--headless=new', '--hide-scrollbars', '--force-device-scale-factor=1', f'--user-data-dir={work}/chrome', f'--window-size={w},{h}',
                        f'--screenshot={shot}', html.as_uri()], check=True, capture_output=True, timeout=120)
        picture = Image.open(shot).convert('RGB')  # Apple takes no transparency
        assert picture.size == (w, h), picture.size
        picture.save(path)
    return path


if __name__ == '__main__':
    jobs = [(OUT / language / name / f'{number}.png', kind, language, screens, light, words[language], size)
            for kind, d in DEVICES.items() if (RAW / f'store-{kind}').exists()
            for name, size in d['sizes'].items()
            for language in ('ru', 'en')
            # the finished matches fit on the iPad and dota2.ru tells their time only in Russian
            for number, (screens, light, words) in enumerate((p for p in PAGES if (kind, language, p[0]) != ('ipad', 'en', ['matches'])), 1)]
    with ThreadPoolExecutor(4) as pool:
        for path in pool.map(make, jobs): print(path)
