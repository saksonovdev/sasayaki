---
id: TASK-4
title: "Быстрая настройка Whisper на телефоне"
status: Done
assignee: []
created_date: '2027-01-01 19:13'
labels: [whisper, onboarding]
dependencies: []
references: [openspec/changes/archive/2027-01-02-quick-local-whisper/tasks.md, openspec/specs/local-whisper/spec.md, docs/local-whisper.ru.md, https://github.com/saksonovdev/sasayaki-ru/pull/7]
priority: high
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Подключить установленный в Termux Whisper без ручного ввода адреса и модели. [Инструкция](../../docs/local-whisper.ru.md#быстрая-настройка) · [Сценарии](../../openspec/specs/local-whisper/spec.md#requirement-быстрая-настройка-whisper-на-телефоне) · [Шаги](../../openspec/changes/archive/2027-01-02-quick-local-whisper/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 На первом запуске и при добавлении провайдера одно действие подставляет `http://127.0.0.1:18765`, `whisper-1`, пустой ключ, `ru` и отключает обработку в предлагаемом профиле.
- [x] #2 Проверка `/health` отличает готовность, загрузку и отказ. Она не включает микрофон, не отправляет WAV или ключ и не требует `/v1/models`.
- [x] #3 После подтверждения выбранный профиль диктует без сети. Отмена ничего не сохраняет, повтор не создаёт дубликатов, другие профили и ключи остаются прежними.
- [x] #4 Ручной ввод доступен, включая другой порт. Проверены обе темы, шрифт 200%, ширина 320 dp и открытая клавиатура.
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
[PR №7](https://github.com/saksonovdev/sasayaki-ru/pull/7). На эмуляторе Android 15 ARM64 с `whisperctl` v0.2.3 и моделью Small проверены обе формы, сохранение при остановленном сервере и обновление поверх прежней версии. В авиарежиме отдельно прошли `/health`, распознавание WAV, вставка с голосовой клавиатуры и повтор из истории. Диктовка работала и на вручную заданном порту `18800`.

При смене профиля приложение повторно запрашивает подтверждение. При импорте провайдеров с общим адресом ключ переносится только при однозначном совпадении названия и адреса. Проверены отмена, откат при ошибке записи и восстановление провайдера без чужого ключа.
<!-- SECTION:NOTES:END -->
