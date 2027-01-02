---
id: TASK-5
title: "Возврат обычной клавиатуры после вставки"
status: In Progress
assignee: []
created_date: '2027-01-01 19:13'
labels: [keyboard, settings]
dependencies: []
references: [openspec/changes/return-to-keyboard/tasks.md, https://github.com/pluja/sasayaki/pull/13]
priority: high
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Адаптировать [PR №13 оригинала](https://github.com/pluja/sasayaki/pull/13) для тех, кто после одной фразы продолжает печатать. [Сценарии](../../openspec/changes/return-to-keyboard/specs/voice-input/spec.md) · [Шаги](../../openspec/changes/return-to-keyboard/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 По умолчанию панель остаётся открытой. Выбранное поведение сохраняется после перезапуска и переноса настроек.
- [ ] #2 При включённой настройке предыдущая клавиатура возвращается один раз после успешной вставки. Если её нет, панель скрывается.
- [ ] #3 При тишине, ошибке, отмене или отказе поля нет автоматического переключения. Ручная смена клавиатуры работает.
<!-- AC:END -->
