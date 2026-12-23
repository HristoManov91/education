'use strict';
const fs = require('node:fs');
const vm = require('node:vm');
const assert = require('node:assert/strict');

// Зареждаме само чистия модел от самостоятелния HTML, без DOM или npm зависимости.
// Очакванията са независими fixtures, не резултат от повторно извикване на модела.
const html = fs.readFileSync(__dirname + '/complexity-explorer.html', 'utf8');
const model = vm.runInNewContext(
    html.match(/<script id="complexity-model">([\s\S]*?)<\/script>/)[1] + '\nModel'
);
let cases = 0;
function eq(actual, expected) {
    assert.equal(actual, expected);
    cases++;
}
function fixture(n) {
    return Object.fromEntries(model.growth(n).map(x => [x.id, x.steps]));
}

// Съпоставка с OperationGrowthTest и допълнителни гранични входове.
for (const [n, linear, quadratic, halving] of [
    [100, 100n, 10000n, 7n],
    [1000, 1000n, 1000000n, 10n],
    [1024, 1024n, 1048576n, 10n],
    [1048576, 1048576n, 1099511627776n, 20n],
    [1, 1n, 1n, 0n],
    [3, 3n, 9n, 2n]
]) {
    const result = fixture(n);
    eq(result.linear, linear);
    eq(result.quadratic, quadratic);
    eq(result.log, halving);
}
eq(fixture(5).factorial, 120n);
eq(fixture(5).exp, 32n);
eq(fixture(101).factorial, null); // Лимит на визуализацията, не стойност нула.
eq(fixture(100).exp, 2n ** 100n);

// Липсващи ID принуждават full scan; първи активен продукт позволява early exit.
// Независими n/m и празен каталог проверяват случаи извън основните Java fixtures.
for (const [n, m, workload, nested, indexed, invalid] of [
    [100, 100, 'missing', 10000, 200, 100],
    [1000, 1000, 'missing', 1000000, 2000, 1000],
    [1000, 1000, 'first', 1000, 2000, 0],
    [3, 5, 'last', 15, 8, 0],
    [0, 9, 'missing', 0, 9, 0],
    [8, 0, 'first', 0, 8, 8],
    [0, 0, 'missing', 0, 0, 0],
    [100000, 100000, 'last', 10000000000, 200000, 0]
]) {
    const result = model.lookup(n, m, workload);
    eq(result.nested, nested);
    eq(result.indexed, indexed);
    eq(result.invalid, invalid);
    eq(result.indexBuild, m);
    eq(result.membership, n);
}

// Проверяваме before/after resize и отделяме copy work от записите на нови елементи.
for (const [n, capacity, copies, last] of [
    [0, 1, 0, 0], [1, 1, 0, 0], [2, 2, 1, 1], [3, 4, 3, 2],
    [4, 4, 3, 0], [1024, 1024, 1023, 0], [1025, 2048, 2047, 1024],
    [2048, 2048, 2047, 0]
]) {
    const result = model.buffer(n);
    eq(result.capacity, capacity);
    eq(result.copies, copies);
    eq(result.last, last);
    eq(result.writes, n + copies);
}

// Невалидният вход трябва да бъде отхвърлен, а не silently clamped.
for (const run of [
    () => model.growth(0), () => model.growth(1.2), () => model.growth(1048577),
    () => model.lookup(-1, 1, 'missing'), () => model.lookup(1, 1, 'bad'),
    () => model.buffer(2049), () => model.buffer(-1)
]) {
    assert.throws(run);
    cases++;
}
console.log(`${cases} model assertions PASS — growth, lookup, buffer, invalid input`);
