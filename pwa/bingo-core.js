(function (root, factory) {
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  else root.BingoCore = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const LINES = [
    [0,1,2,3,4],[5,6,7,8,9],[10,11,12,13,14],[15,16,17,18,19],[20,21,22,23,24],
    [0,5,10,15,20],[1,6,11,16,21],[2,7,12,17,22],[3,8,13,18,23],[4,9,14,19,24],
    [0,6,12,18,24],[4,8,12,16,20]
  ];

  function sampleColumn(start, random) {
    const values = Array.from({length: 15}, (_, i) => start + i);
    for (let i = values.length - 1; i > 0; i--) {
      const j = Math.floor(random() * (i + 1));
      [values[i], values[j]] = [values[j], values[i]];
    }
    return values.slice(0, 5).sort((a, b) => a - b);
  }

  function generateCard(random = Math.random) {
    const columns = [1, 16, 31, 46, 61].map(start => sampleColumn(start, random));
    const cells = [];
    for (let row = 0; row < 5; row++) {
      for (let column = 0; column < 5; column++) cells.push(row === 2 && column === 2 ? null : columns[column][row]);
    }
    return cells;
  }

  function evaluateCard(card, drawnNumbers) {
    const drawn = drawnNumbers instanceof Set ? drawnNumbers : new Set(drawnNumbers);
    const marked = card.map((number, index) => index === 12 || drawn.has(number));
    let bingoCount = 0, reachCount = 0;
    for (const line of LINES) {
      const count = line.reduce((sum, index) => sum + (marked[index] ? 1 : 0), 0);
      if (count === 5) bingoCount++;
      else if (count === 4) reachCount++;
    }
    return { marked, bingoCount, reachCount, status: bingoCount ? "bingo" : reachCount ? "reach" : "playing" };
  }

  function validCard(card) {
    if (!Array.isArray(card) || card.length !== 25 || card[12] !== null) return false;
    const numbers = card.filter(Number.isInteger);
    if (numbers.length !== 24 || new Set(numbers).size !== 24) return false;
    return card.every((number, index) => {
      if (index === 12) return number === null;
      const column = index % 5;
      return Number.isInteger(number) && number >= column * 15 + 1 && number <= column * 15 + 15;
    });
  }

  function awardTiedWinners(winners, places, newWinnerIndices) {
    const currentWinners = [...new Set(winners)], currentPlaces = {...places};
    const newWinners = [...new Set(newWinnerIndices)].filter(index => !currentWinners.includes(index));
    const place = currentWinners.length + 1;
    for (const index of newWinners) currentPlaces[index] = place;
    return { winners: currentWinners.concat(newWinners), places: currentPlaces };
  }

  return { LINES, generateCard, evaluateCard, validCard, awardTiedWinners };
});
