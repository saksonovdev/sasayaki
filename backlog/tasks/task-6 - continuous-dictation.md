---
id: TASK-6
title: "Продолжение диктовки при скрытии клавиатуры"
status: To Do
assignee: []
created_date: '2027-01-01 19:13'
labels: [keyboard, bubble, privacy]
dependencies: [TASK-5]
references: [openspec/changes/continuous-dictation/tasks.md, https://github.com/pluja/sasayaki/pull/12, https://github.com/pluja/sasayaki/pull/15]
priority: medium
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Разобрать [PR №12](https://github.com/pluja/sasayaki/pull/12) и [№15](https://github.com/pluja/sasayaki/pull/15) после [TASK-5](task-5%20-%20return-to-keyboard.md): обе доработки затрагивают завершение ввода и возврат клавиатуры. [Сценарии](../../openspec/changes/continuous-dictation/specs/voice-input/spec.md) · [Шаги](../../openspec/changes/continuous-dictation/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Продолжение записи требует явного включения. При скрытии панели видны состояние записи, остановка и отмена.
- [ ] #2 Передача между клавиатурой и плавающей кнопкой сохраняет одну запись, таймер, паузу и профиль. Нет повторной вставки или дубликатов в истории.
- [ ] #3 При отказе разрешений или отмене микрофон не остаётся включённым. Временная кнопка исчезает, обычный режим клавиатуры остаётся доступен.
- [ ] #4 Защищённое поле и другое приложение не получают текст автоматически. Соблюдается режим инкогнито.
<!-- AC:END -->
