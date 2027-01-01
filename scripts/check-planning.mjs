import assert from 'node:assert/strict';
import { existsSync, globSync, readFileSync } from 'node:fs';
import { dirname, resolve, sep } from 'node:path';

// Use Backlog.md's interpretation of the cards, including their checklists.
const { tasks } = JSON.parse(readFileSync(0, 'utf8'));
const byId = new Map(tasks.map(task => [task.id, task]));
const read = file => readFileSync(file, 'utf8');
const index = read('backlog.md');
const cards = [...index.matchAll(/\[(TASK-\d+(?:\.\d+)*)\]\((backlog\/tasks\/[^)]+\.md)\)/g)];
assert.ok(tasks.length, 'Backlog.md не нашёл карточек');
assert.deepEqual(cards.map(([, id]) => id).sort(), tasks.map(t => t.id).sort(), 'Сверьте карточки с backlog.md');

for (const task of tasks) {
    const { id, status, acceptanceCriteriaCount, acceptanceCriteriaCompleted } = task;
    const [, , url] = cards.find(([, key]) => key === id);
    assert.ok(decodeURIComponent(url).startsWith(`backlog/tasks/${id.toLowerCase()} - `), `${id}: неверная ссылка`);
    assert.ok(task.priority && acceptanceCriteriaCount, `${id}: нужны приоритет и критерии приёмки`);
    if (status === 'Done') {
        assert.equal(acceptanceCriteriaCompleted, acceptanceCriteriaCount, `${id}: остались невыполненные критерии`);
    }
    for (const dependency of task.dependencies) {
        assert.ok(byId.has(dependency), `${id}: отсутствует зависимость ${dependency}`);
    }
    for (const ref of task.references.filter(ref => !ref.startsWith('https://'))) {
        assert.ok(existsSync(ref), `${id}: отсутствует ${ref}`);
    }
}

for (const file of globSync('openspec/changes/*/tasks.md')) {
    const path = file.split(sep).join('/');
    const ids = tasks.filter(task => task.references.includes(path)).map(task => task.id);
    assert.ok(ids.length, `${file}: добавьте путь в references карточки`);
    const steps = read(file);
    const mentioned = new Set([...steps.matchAll(/\b(TASK-\d+(?:\.\d+)*):/g)].map(([, id]) => id));
    assert.deepEqual(mentioned, new Set(ids), `${file}: укажите номера карточек в формате TASK-1:`);
    if (ids.every(id => byId.get(id).status === 'Done')) {
        assert.doesNotMatch(steps, /^\s*-\s+\[ \]/m, `${file}: у завершённого изменения остались открытые шаги`);
    }
}

for (const file of ['backlog.md', ...globSync(['backlog/tasks/*.md', 'openspec/**/*.md'])]) {
    for (const [, url] of read(file).matchAll(/\]\(([^)]+)\)/g)) {
        if (url.startsWith('https://')) continue;
        const path = resolve(dirname(file), decodeURIComponent(url.split('#')[0]));
        assert.ok(existsSync(path), `${file}: нет файла по ссылке ${url}`);
    }
}
console.log(`Проверены карточки Backlog.md (${tasks.length}), ссылки и связи с OpenSpec.`);
