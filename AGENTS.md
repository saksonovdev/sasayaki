# SasayakiRU

- До изменений проверьте `git status -sb`, `git remote -v`, `git branch -vv` и открытые PR. Основная ветка форка — `saksonovdev/sasayaki-ru:l10n/ru`. Создавайте ветку от неё и явно выбирайте её базой PR. `main` оставляйте для истории оригинала `pluja/sasayaki`.
- Сверяйте [описание форка](README.ru.md) и [настройку провайдера](docs/local-whisper.ru.md) с актуальным кодом. Сохраняйте отдельный `applicationId`, суффикс `.debug`, лицензию и атрибуцию оригинала. Идентификатор пакета отличается от пространства имён Kotlin.
- При локализации проверяйте [основные строки](app/src/main/res/values/strings.xml), [русские ресурсы](app/src/main/res/values-ru/strings.xml) и [Debug](app/src/debug/res/values-ru/strings.xml). Сохраняйте имена, типы и позиции параметров, экранирование и формы `plurals`. Проверьте обрезание текста на узком экране, обе темы и увеличенный шрифт. См. [правила интерфейса](docs/design-system.md).
- Используйте вымышленные данные. Оставляйте `OPENAI_ENDPOINT`, `OPENAI_API_KEY`, `OPENAI_MODEL` и `BENCH_MODELS` незаданными. Не включайте реальные запросы к моделям, микрофон, специальные возможности и установку на телефон владельца для проверки документации.

## Проверки из корня проекта

Нужны JDK 17 и Android SDK из [инструкции](README.ru.md#сборка-для-проверки). Сборка [Russian APK](.github/workflows/russian-apk.yml) запускается при push в `l10n/ru` или `main` и вручную. Проверки PR описаны в [Check](.github/workflows/check.yml). Сверяйте фактические результаты для нужного SHA.

```sh
./gradlew :app:assembleDebug :app:assembleRelease
./gradlew --continue :app:testDebugUnitTest :app:lintDebug
./gradlew spotlessCheck
```

Проверяйте форматирование чисел при `ru_RU` и `en_US` (см. [задачу №2](https://github.com/saksonovdev/sasayaki-ru/issues/2)). Для новых изменений сравните результаты с исходной веткой в той же среде. Не исключайте тесты из запуска и не смешивайте массовое переформатирование с правкой перевода.

`assembleRelease` оставляет неподписанный APK. Не меняйте ключи, `signing/lineage`, теги и схему выпуска в рамках правок интерфейса или инструкций. Отдельно укажите локаль JVM, результаты тестов, пропуски и проверки на устройстве. Статус `/health`, успешное распознавание WAV, диктовку через клавиатуру и доступность без сети проверяйте независимо.

Шаблон отчёта находится [в документации русской ветки](docs/local-whisper.ru.md#отчёт-об-ошибке). GitHub берёт `.github/ISSUE_TEMPLATE` из ветки по умолчанию `l10n/ru`.
