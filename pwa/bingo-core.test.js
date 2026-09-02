"use strict";
const assert = require("assert");
const { generateCard, evaluateCard, validCard, awardTiedWinners } = require("./bingo-core.js");

let seed = 1;
const random = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 0x100000000);
const card = generateCard(random);
assert(validCard(card), "generated card must follow standard bingo ranges");
assert.strictEqual(card[12], null, "center must be FREE");
const columns = Array.from({length: 5}, (_, column) => card.filter((_, index) => index % 5 === column).filter(Number.isInteger));
assert(columns.some(column => column.some((number, index) => index > 0 && number < column[index - 1])), "at least one column should retain shuffled row order");

const firstRow = card.slice(0, 5);
assert.strictEqual(evaluateCard(card, firstRow.slice(0, 3)).status, "playing");
assert.strictEqual(evaluateCard(card, firstRow.slice(0, 4)).status, "reach");
assert.strictEqual(evaluateCard(card, firstRow).status, "bingo");

const centerRowNumbers = card.slice(10, 15).filter(Number.isInteger);
assert.strictEqual(evaluateCard(card, centerRowNumbers.slice(0, 3)).status, "reach", "FREE must count as marked");
assert.strictEqual(evaluateCard(card, centerRowNumbers).status, "bingo");

let ranking = awardTiedWinners([], {}, [2, 5]);
assert.deepStrictEqual(ranking.winners, [2, 5]);
assert.strictEqual(ranking.places[2], 1, "winners on the same draw share first place");
assert.strictEqual(ranking.places[5], 1, "winners on the same draw share first place");
ranking = awardTiedWinners(ranking.winners, ranking.places, [1]);
assert.strictEqual(ranking.places[1], 3, "the next place skips the number of tied winners");
ranking = awardTiedWinners(ranking.winners, ranking.places, [1, 4]);
assert.strictEqual(ranking.places[4], 4, "an existing winner is not awarded twice");
console.log("bingo-core: all tests passed");
