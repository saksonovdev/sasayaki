---
id: TASK-7
title: "Диагностика локальной диктовки"
status: To Do
assignee: []
created_date: '2027-01-01 19:14'
labels: [whisper, diagnostics]
dependencies: []
references: [openspec/changes/local-diagnostics/tasks.md, https://github.com/pluja/sasayaki/issues/2]
priority: medium
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Показать, на каком этапе остановилась диктовка и что проверить. Источники: [нынешняя диагностика](../../docs/local-whisper.ru.md#диагностика), [задача №2 оригинала](https://github.com/pluja/sasayaki/issues/2). [Сценарии](../../openspec/changes/local-diagnostics/specs/local-whisper/spec.md) · [Шаги](../../openspec/changes/local-diagnostics/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Пользователь может проверить конкретный локальный HTTP-порт. На нестандартном порту нет автоматического опроса. Запрос не содержит ключей и не следует перенаправлениям.
- [ ] #2 Статус `/health` отличим от результата распознавания WAV. При загрузке, отказе и тайм-ауте предлагаются разные действия.
- [ ] #3 Сообщения различают отсутствие разрешения, тишину, ошибку распознавания, обработки текста и вставки.
- [ ] #4 Диагностика на языке приложения не раскрывает записи, расшифровки, ключи или тело ответа сервера.
<!-- AC:END -->
