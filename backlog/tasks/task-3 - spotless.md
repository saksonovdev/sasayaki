---
id: TASK-3
title: "Исправление форматирования Kotlin в русской ветке"
status: Done
assignee: []
created_date: '2027-01-01 19:13'
labels: [ci]
dependencies: []
references: [https://github.com/saksonovdev/sasayaki-ru/issues/3, https://github.com/saksonovdev/sasayaki-ru/pull/4]
priority: medium
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Штатная проверка `spotlessCheck` сообщала о пяти Kotlin-файлах. Исправление ограничено форматированием и порядком импортов.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Изменения пяти файлов вынесены в отдельный коммит без правок правил форматирования и поведения приложения.
- [x] #2 Проверки Spotless, lint и сборка Debug проходят.
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
[Задача №3](https://github.com/saksonovdev/sasayaki-ru/issues/3) закрыта в [PR №4](https://github.com/saksonovdev/sasayaki-ru/pull/4). [Коммит форматирования](https://github.com/saksonovdev/sasayaki-ru/commit/d4b38e99b2a57157ca903693388b6258b4da59c3) прошёл [Check](https://github.com/saksonovdev/sasayaki-ru/actions/runs/52957681309).
<!-- SECTION:NOTES:END -->
