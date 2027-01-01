# android-build Specification

## Purpose

Раздельная установка форка и оригинала и проверяемое происхождение сборок Android для SasayakiRU.

## Requirements

### Requirement: Идентификаторы приложений
**MUST**: SasayakiRU сохраняет `com.github.saksonovdev.sasayaki` для Release и суффикс `.debug` для Debug. Пространство имён Kotlin — `com.sasayaki`.

#### Scenario: Раздельная установка
- **WHEN** сравнивают манифесты двух вариантов и оригинального Sasayaki
- **THEN** у всех трёх разные идентификаторы; установка отладочной версии не заменяет оригинал или Release форка

### Requirement: Неподписанная сборка
**MUST**: задача `assembleRelease` и процесс Russian APK создают неподписанный APK без доступа к закрытому ключу выпуска.

#### Scenario: Артефакт ветки
- **WHEN** на `l10n/ru` успешно прошёл Russian APK
- **THEN** артефакт `SasayakiRU-unsigned` содержит `app-release-unsigned.apk`, которому для установки нужна подпись
