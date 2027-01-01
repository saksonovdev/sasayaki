---
id: TASK-8
title: "Хранение аудио по профилям"
status: To Do
assignee: []
created_date: '2027-01-01 19:14'
labels: [history, privacy]
dependencies: []
references: [openspec/changes/profile-audio-retention/tasks.md, https://github.com/pluja/sasayaki/issues/1]
priority: medium
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Дать возможность сохранить текст и ограничить хранение аудио, в том числе оставлять звук только для повтора при ошибке. [Задача №1 оригинала](https://github.com/pluja/sasayaki/issues/1) · [Сценарии](../../openspec/changes/profile-audio-retention/specs/history/spec.md) · [Шаги](../../openspec/changes/profile-audio-retention/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Для каждого профиля можно выбрать три режима хранения и необязательный срок в днях. После обновления сохраняются прежние записи и настройки.
- [ ] #2 В режиме «Только при ошибке» успешный повтор удаляет звук и оставляет текст. Без WAV повтор недоступен.
- [ ] #3 По истечении срока очистка удаляет аудио и ссылку на него, сохраняя текст и статистику. Повтор не продлевает срок.
- [ ] #4 Инкогнито и выключенная история исключают сохранение новых WAV. Экспорт настроек не содержит звук.
<!-- AC:END -->
