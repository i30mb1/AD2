# Baseline profile и замер старта

Baseline profile - список классов и методов, которые Android компилирует заранее, при установке. Без него первые запуски
идут через интерпретатор и JIT. Startup profile - та же идея для R8: код старта кладется в первый dex.

Оба файла лежат в репозитории и попадают в релиз сами, отдельного шага при сборке нет:

- `app/src/release/generated/baselineProfiles/baseline-prof.txt`
- `app/src/release/generated/baselineProfiles/startup-prof.txt`

## Снять профиль заново

```bash
./gradlew :app:generateReleaseBaselineProfile
```

Эмулятор (Pixel 6, Android 14) Gradle скачивает и запускает сам, подключать ничего не нужно. После команды закоммитьте оба файла.

Когда снимать: перед релизом, если менялись старт, меню или основные экраны, и всегда, когда упал `BaselineProfileTest`
(класс переименовали или перенесли, и строка профиля больше ни на что не указывает).

Что проходит сценарий - в `BaselineProfileGenerator`. Экран не открылся - сценарий падает, а не пропускает его молча.

## Замерить старт

Нужен телефон с Android 13 и новее: на эмуляторе цифры ничего не значат, поэтому там замер пропускается.

```bash
./gradlew :macro-benchmark:connectedBenchmarkReleaseAndroidTest
```

- `startupCompilationNone` - без профиля, худший случай
- `startupBaselineProfile` - с профилем, как после установки из Play

Замер ставит отдельное приложение `n7.ad2.benchmark` рядом с релизом из Play и не трогает его данные.
