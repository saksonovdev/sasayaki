# SasayakiRU · план и история работ

Чтобы подключить запущенный в Termux сервер, выберите [Whisper на этом телефоне](docs/local-whisper.ru.md#быстрая-настройка) при первом запуске или при добавлении провайдера. Следующий приоритет — возврат к обычной клавиатуре после вставки.

## В очереди

Это предложения для `l10n/ru`. Сроки и номера выпусков пока не назначены. В карточке указаны статус, зависимости и критерии приёмки. В OpenSpec описано, что увидит пользователь в каждом сценарии.

| Карточка | Приоритет | Что изменится | OpenSpec |
|---|---|---|---|
| [TASK-5](backlog/tasks/task-5%20-%20return-to-keyboard.md) | Высокий | После вставки можно будет автоматически вернуться к обычной клавиатуре. По умолчанию панель останется открытой. | [Возврат клавиатуры](openspec/changes/return-to-keyboard/proposal.md) |
| [TASK-6](backlog/tasks/task-6%20-%20continuous-dictation.md) | Средний | По выбору пользователя запись продолжится при скрытии клавиатуры. Управление можно будет передать плавающей кнопке и вернуть обратно. | [Непрерывная диктовка](openspec/changes/continuous-dictation/proposal.md) |
| [TASK-7](backlog/tasks/task-7%20-%20local-diagnostics.md) | Средний | Можно будет проверить свой локальный порт и узнать, на каком этапе произошла ошибка, от записи до вставки. | [Диагностика](openspec/changes/local-diagnostics/proposal.md) |
| [TASK-8](backlog/tasks/task-8%20-%20profile-audio-retention.md) | Средний | Профиль определит, для каких записей истории хранить аудио: для всех, только для ошибок или ни для одной. Можно будет задать срок удаления. | [Хранение аудио](openspec/changes/profile-audio-retention/proposal.md) |
| [TASK-9](backlog/tasks/task-9%20-%20signed-releases.md) | Низкий | Устанавливаемый APK в GitHub Releases. **Требуется решение владельца** о подписи и порядке публикации. | [Подписанные релизы](openspec/changes/signed-releases/proposal.md) |

TASK-6 запланирована после TASK-5: оба изменения затрагивают вставку и переключение клавиатуры. Остальные направления можно разбирать независимо.

Два предложения оригинала частично реализованы и пока не вошли в очередь. Для [профилей по приложениям](https://github.com/pluja/sasayaki/issues/3) уже есть [запоминание последнего выбора](app/src/main/java/com/sasayaki/data/repository/ProfileRepository.kt). Для [стиля текста](https://github.com/pluja/sasayaki/issues/4) в [редакторе профиля](app/src/main/java/com/sasayaki/ui/profiles/ProfileEditorScreen.kt) доступны пунктуация, правка, сокращение текста и эмодзи.

## Что сделано

| Карточка | Результат | Подтверждение |
|---|---|---|
| [TASK-1](backlog/tasks/task-1%20-%20offline-dictation.md) | Диктовка и повтор из истории работают через локальный Whisper в авиарежиме. | [Ошибка №1](https://github.com/saksonovdev/sasayaki-ru/issues/1) · [Проверка на эмуляторе](https://github.com/saksonovdev/sasayaki-ru/pull/5#issuecomment-8283888315) |
| [TASK-2](backlog/tasks/task-2%20-%20app-language.md) | Числа, даты, голосовая клавиатура и новые сообщения об ошибках учитывают язык приложения. | [Ошибка №2](https://github.com/saksonovdev/sasayaki-ru/issues/2) · [PR №5](https://github.com/saksonovdev/sasayaki-ru/pull/5) |
| [TASK-3](backlog/tasks/task-3%20-%20spotless.md) | Исправлено форматирование пяти Kotlin-файлов. | [Ошибка №3](https://github.com/saksonovdev/sasayaki-ru/issues/3) · [PR №4](https://github.com/saksonovdev/sasayaki-ru/pull/4) |
| [TASK-4](backlog/tasks/task-4%20-%20quick-local-whisper.md) | «Whisper на этом телефоне» проверяет сервер и после подтверждения настраивает активный профиль для диктовки без сети. | [PR №7](https://github.com/saksonovdev/sasayaki-ru/pull/7) · [Архив OpenSpec](openspec/changes/archive/2027-01-02-quick-local-whisper/proposal.md) |

В [PR №4](https://github.com/saksonovdev/sasayaki-ru/pull/4) также появились инструкции по сборке и локальной диктовке. В [PR №5](https://github.com/saksonovdev/sasayaki-ru/pull/5) обновлены значок, шрифты, первый запуск и экраны при крупном шрифте.

## Действующие требования

[Локальный Whisper](openspec/specs/local-whisper/spec.md) · [Голосовой ввод и язык](openspec/specs/voice-input/spec.md) · [История](openspec/specs/history/spec.md) · [Сборки Android](openspec/specs/android-build/spec.md)

## Как вести план

1. Ошибки и предложения собираем в [Issues форка](https://github.com/saksonovdev/sasayaki-ru/issues). Для ошибки есть [шаблон](docs/local-whisper.ru.md#отчёт-об-ошибке).
2. Для работы создаём [карточку Backlog.md](backlog/tasks/) с приоритетом и проверяемыми критериями. Добавляем ссылку на неё в таблицу выше. Статусы: `To Do` — в очереди, `In Progress` — в работе, `Needs Approval` — нужно решение владельца, `Done` — проверено и завершено.
3. Изменение поведения описываем в `openspec/changes/<имя>/`: `proposal.md` — зачем, `design.md` — решения и риски, `specs/` — сценарии, `tasks.md` — шаги с номером карточки, например `TASK-4:`. В `references` карточки указываем путь к `tasks.md` от корня проекта.
4. После проверки отмечаем критерии и шаги, добавляем результаты и ссылку на PR. При завершении переносим принятые требования в `openspec/specs/` через `openspec archive`, обновляем ссылки на архив и переносим карточку в раздел «Что сделано».

Для чтения достаточно GitHub. Для проверки плана из корня проекта нужен Node.js 24. Сборка Android от Node.js не зависит.

```sh
npm ci --ignore-scripts --no-audit --no-fund
OPENSPEC_TELEMETRY=0 npm run planning
node_modules/.bin/backlog task list --ready --plain
node_modules/.bin/backlog task view TASK-4 --plain
OPENSPEC_TELEMETRY=0 node_modules/.bin/openspec list
```
