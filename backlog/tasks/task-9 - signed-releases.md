---
id: TASK-9
title: "Подписанные релизы SasayakiRU"
status: Needs Approval
assignee: []
created_date: '2027-01-01 19:14'
labels: [release, approval-required]
dependencies: []
references: [openspec/changes/signed-releases/tasks.md, README.ru.md]
priority: low
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Нужны решения владельца о ключе, резервном хранении, версии и порядке публикации. До отдельного согласования не менять подпись, секреты, `signing/lineage` или теги. [Текущие сборки](../../README.ru.md#какую-версию-выбрать) · [Сценарии](../../openspec/changes/signed-releases/specs/android-build/spec.md) · [Шаги](../../openspec/changes/signed-releases/tasks.md).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Владелец утвердил отдельный ключ форка, способ хранения и восстановления, версию и порядок публикации. Проверки PR не имеют доступа к ключу.
- [ ] #2 Установочный APK соответствует исходникам, идентификатору и версии. Подпись и отпечаток проверены. Несовпадение блокирует выпуск.
- [ ] #3 На тестовом Android проверено обновление с сохранением профилей и истории. Указаны ограничения для Debug и других подписей.
- [ ] #4 После отдельного разрешения опубликованы APK, исходная ревизия, SHA-256, отпечаток сертификата и инструкция. Скачанный APK проверен повторно.
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
До решения владельца работа приостановлена. После согласования пройти [этапы выпуска](../../openspec/changes/signed-releases/tasks.md), отдельно подтвердить публикацию и сверить скачанный APK.
<!-- SECTION:PLAN:END -->

## Questions & answers

<!-- SECTION:QUESTIONS:BEGIN -->
### Q1

Asked 2027-01-01T19:15:12Z by OpenCode

> Кто отвечает за хранение и восстановление ключа форка, где будет выполняться подпись и кто утверждает версию и публикацию? В ответе достаточно описать порядок действий без ключей и секретов.
<!-- SECTION:QUESTIONS:END -->
