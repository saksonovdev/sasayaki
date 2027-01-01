---
id: TASK-2
title: "Формат чисел и язык голосовой клавиатуры"
status: Done
assignee: []
created_date: '2027-01-01 19:13'
labels: [localization, keyboard]
dependencies: []
references: [openspec/specs/voice-input/spec.md, https://github.com/saksonovdev/sasayaki-ru/issues/2]
priority: high
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Тест ожидал десятичную точку на любой локали. В интерфейсе, клавиатуре и сообщениях об ошибках требовалось учитывать язык приложения. [Сценарии](../../openspec/specs/voice-input/spec.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Числа `9999`, `12400`, `1500000` проверяются отдельно для `ru_RU` и `en_US` без смены глобальной локали в тесте.
- [x] #2 При смене языка приложения на Android 13+ обновляются статистика, даты, время, панель и новые сообщения об ошибках.
- [x] #3 В обеих темах проверены узкий экран и увеличенный шрифт.
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
[Задача №2](https://github.com/saksonovdev/sasayaki-ru/issues/2) закрыта в [PR №5](https://github.com/saksonovdev/sasayaki-ru/pull/5). [Проверка смены языка](https://github.com/saksonovdev/sasayaki-ru/pull/5#issuecomment-8283888315): 320 dp, шрифт 100% и 200%, переключение без перезапуска процесса.
<!-- SECTION:NOTES:END -->
