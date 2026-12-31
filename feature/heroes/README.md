# Feature: Heroes

Список героев Dota 2 с поиском. Экран один на Android и iPhone.

```
feature/heroes/
├── domain/api/      — интерфейсы и модели (общие)
├── domain/data/     — всё, что приложение знает о героях: список, описания, контрпики, гайды с OpenDota (общее)
├── domain/impl/     — только Android: база Room помнит, каких героев уже открывали
├── domain/wiring/   — только Android: Dagger
├── screen/          — экран на Compose (общий)
├── ui/              — только Android: фрагмент вокруг экрана
└── demo/            — отдельное приложение с одним этим разделом
```

Файлы с героями — `core/database/src/main/assets/heroes`, контрпики — `domain/impl/src/main/assets`: `matchups.json` для страницы героя
и `pairs.json` (все пары) для подбора героя, оба за один запуск делает `feature/companion/tools/build_matchups.py`.
На iPhone их кладёт `iosApp/copy-files.sh`, список берётся прямо из файла, без базы.

Так же устроены `feature/items`, `feature/news` и `feature/games`; страницы героя и предмета — `feature/hero-page`
и `feature/item-page`. Всё вместе в приложение для iPhone собирает `feature/sections`.
