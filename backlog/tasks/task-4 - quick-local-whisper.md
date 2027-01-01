---
id: TASK-4
title: "Быстрая настройка Whisper на телефоне"
status: To Do
assignee: []
created_date: '2027-01-01 19:13'
labels: [whisper, onboarding]
dependencies: []
references: [openspec/changes/quick-local-whisper/tasks.md, docs/local-whisper.ru.md]
priority: high
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Упростить [ручную настройку](../../docs/local-whisper.ru.md#настройте-профиль) при уже работающем `whisperctl`. [Сценарии](../../openspec/changes/quick-local-whisper/specs/local-whisper/spec.md) · [Шаги](../../openspec/changes/quick-local-whisper/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 На первом запуске и при добавлении провайдера одно действие подставляет `http://127.0.0.1:18765`, `whisper-1`, пустой ключ, `ru` и отключает обработку в предлагаемом профиле.
- [ ] #2 Проверка `/health` отличает готовность, загрузку и отказ. Она не включает микрофон, не отправляет WAV или ключ и не требует `/v1/models`.
- [ ] #3 После подтверждения выбранный профиль диктует без сети. Отмена ничего не сохраняет, повтор не создаёт дубликатов, другие профили и ключи остаются прежними.
- [ ] #4 Ручной ввод доступен, включая другой порт. Проверены обе темы, шрифт 200%, ширина 320 dp и открытая клавиатура.
<!-- AC:END -->
