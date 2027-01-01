---
id: TASK-1
title: "Диктовка и повтор через локальный Whisper без сети"
status: Done
assignee: []
created_date: '2027-01-01 19:13'
labels: [whisper, offline]
dependencies: []
references: [openspec/specs/local-whisper/spec.md, https://github.com/saksonovdev/sasayaki-ru/issues/1]
priority: high
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
При отсутствии сети Android блокировал даже запросы к работающему на телефоне серверу. [Условия локальной диктовки](../../openspec/specs/local-whisper/spec.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Диктовка и повтор из истории работают без сети через `127.0.0.1`, `localhost` и `[::1]` при наличии слушающего сервера.
- [x] #2 При отказе локального сервера запрос не передаётся другому провайдеру. Внешним адресам по-прежнему нужна сеть.
- [x] #3 Индикатор переживает закрытие простаивающего соединения сервером. Отсутствие индикатора не блокирует диктовку.
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
[Задача №1](https://github.com/saksonovdev/sasayaki-ru/issues/1) закрыта в [PR №5](https://github.com/saksonovdev/sasayaki-ru/pull/5). [Проверка на Android 15 ARM64](https://github.com/saksonovdev/sasayaki-ru/pull/5#issuecomment-8283888315): на эмуляторе отдельно проверены доступность, WAV, клавиатура и повтор в авиарежиме. Для IPv6 использовался локальный прокси.
<!-- SECTION:NOTES:END -->
