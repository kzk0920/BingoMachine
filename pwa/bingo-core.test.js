"use strict";
const assert = require("assert");
const { generateCard, evaluateCard, validCard } = require("./bingo-core.js");

let seed = 1;
const random = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 0x100000000);
const card = generateCard(random);
assert(validCard(card), "generated card must follow standard bingo ranges");
assert.strictEqual(card[12], null, "center must be FREE");

const firstRow = card.slice(0, 5);
assert.strictEqual(evaluateCard(card, firstRow.slice(0, 3)).status, "playing");
assert.strictEqual(evaluateCard(card, firstRow.slice(0, 4)).status, "reach");
assert.strictEqual(evaluateCard(card, firstRow).status, "bingo");

const centerRowNumbers = card.slice(10, 15).filter(Number.isInteger);
assert.strictEqual(evaluateCard(card, centerRowNumbers.slice(0, 3)).status, "reach", "FREE must count as marked");
assert.strictEqual(evaluateCard(card, centerRowNumbers).status, "bingo");
console.log("bingo-core: all tests passed");
