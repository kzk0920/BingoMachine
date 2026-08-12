"use strict";

const LETTERS = ["B", "I", "N", "G", "O"];
const COLORS = ["#ef5350", "#fdd835", "#43a047", "#1e88e5", "#ab47bc"];
const STORAGE_KEY = "bingo-pwa-session-v1";

class MersenneTwister {
  constructor(seed = (Date.now() ^ (performance.now() * 1000)) >>> 0) {
    this.mt = new Uint32Array(624); this.index = 624; this.mt[0] = seed >>> 0;
    for (let i = 1; i < 624; i++) {
      const x = this.mt[i - 1] ^ (this.mt[i - 1] >>> 30);
      this.mt[i] = (Math.imul(1812433253, x) + i) >>> 0;
    }
  }
  twist() {
    for (let i = 0; i < 624; i++) {
      const x = (this.mt[i] & 0x80000000) | (this.mt[(i + 1) % 624] & 0x7fffffff);
      this.mt[i] = this.mt[(i + 397) % 624] ^ (x >>> 1) ^ ((x & 1) ? 0x9908b0df : 0);
    }
    this.index = 0;
  }
  uint32() {
    if (this.index >= 624) this.twist();
    let y = this.mt[this.index++];
    y ^= y >>> 11; y ^= (y << 7) & 0x9d2c5680; y ^= (y << 15) & 0xefc60000; y ^= y >>> 18;
    return y >>> 0;
  }
  int(max) { return Math.floor((this.uint32() / 0x100000000) * max); }
}

class BingoAudio {
  constructor() { this.context = null; this.loopTimer = 0; this.nodes = []; }
  async unlock() {
    if (!this.context) this.context = new (window.AudioContext || window.webkitAudioContext)();
    if (this.context.state === "suspended") await this.context.resume();
  }
  tone(time, frequency, duration, gain, type = "sine") {
    const osc = this.context.createOscillator(), volume = this.context.createGain();
    osc.type = type; osc.frequency.setValueAtTime(frequency, time);
    volume.gain.setValueAtTime(gain, time); volume.gain.exponentialRampToValueAtTime(.0001, time + duration);
    osc.connect(volume).connect(this.context.destination); osc.start(time); osc.stop(time + duration); this.nodes.push(osc);
  }
  noise(time, duration, gain) {
    const size = Math.ceil(this.context.sampleRate * duration), buffer = this.context.createBuffer(1, size, this.context.sampleRate), data = buffer.getChannelData(0);
    for (let i = 0; i < size; i++) data[i] = (Math.random() * 2 - 1) * Math.exp(-5 * i / size);
    const source = this.context.createBufferSource(), filter = this.context.createBiquadFilter(), volume = this.context.createGain();
    source.buffer = buffer; filter.type = "bandpass"; filter.frequency.value = 1050; filter.Q.value = .7; volume.gain.value = gain;
    source.connect(filter).connect(volume).connect(this.context.destination); source.start(time); this.nodes.push(source);
  }
  startLoop(analog) {
    this.stopLoop();
    const pulse = () => {
      if (!this.context) return;
      const now = this.context.currentTime;
      if (analog) {
        for (let i = 0; i < 7; i++) { const t = now + i * .095 + Math.random() * .045; this.noise(t, .07, .08); this.tone(t, 480 + Math.random() * 950, .045, .025, "triangle"); }
      } else {
        this.tone(now, 520, .08, .035, "square"); this.tone(now + .16, 690, .08, .03, "square"); this.tone(now + .32, 840, .08, .028, "square");
      }
    };
    pulse(); this.loopTimer = window.setInterval(pulse, analog ? 680 : 480);
  }
  stopLoop() { clearInterval(this.loopTimer); this.loopTimer = 0; }
  complete(analog) {
    const now = this.context.currentTime;
    if (analog) { this.noise(now, .22, .14); this.tone(now + .05, 330, .32, .10, "triangle"); this.tone(now + .23, 740, .22, .08, "sine"); }
    else { [660, 880, 1100].forEach((f, i) => this.tone(now + i * .11, f, .25, .07, "sine")); }
  }
}

const el = id => document.getElementById(id);
const board = el("board"), digitalPanel = el("digitalPanel"), analogPanel = el("analogPanel"), canvas = el("machineCanvas"), ctx = canvas.getContext("2d");
const rng = new MersenneTwister(), audio = new BingoAudio();
let state = loadState(), preview = new Set(), previewTimer = 0, frame = 0, animationFrame = 0;

function validHistory(values) { return Array.isArray(values) && new Set(values).size === values.length && values.every(n => Number.isInteger(n) && n >= 1 && n <= 75); }
function loadState() {
  try { const value = JSON.parse(localStorage.getItem(STORAGE_KEY)); if (value && validHistory(value.history)) return { history: value.history, mode: value.mode === "analog" ? "analog" : "digital", drawing: !!value.drawing && value.history.length < 75 }; } catch (_) {}
  return { history: [], mode: "digital", drawing: false };
}
function saveState() { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); }
function letterOf(number) { return LETTERS[Math.floor((number - 1) / 15)]; }
function colorOf(number) { return COLORS[Math.floor((number - 1) / 15)]; }
function remaining() { const used = new Set(state.history); return Array.from({length: 75}, (_, i) => i + 1).filter(n => !used.has(n)); }

function renderBoard() {
  const portrait = innerHeight >= innerWidth, fragment = document.createDocumentFragment(); board.replaceChildren();
  board.style.gridTemplateColumns = `repeat(${portrait ? 5 : 16}, 1fr)`; board.style.gridTemplateRows = `repeat(${portrait ? 16 : 5}, 1fr)`;
  const add = (text, number, header = false) => { const cell = document.createElement("div"); cell.className = "cell" + (header ? " header" : ""); cell.textContent = text; const group = header ? LETTERS.indexOf(text) : Math.floor((number - 1) / 15); cell.style.background = COLORS[group]; cell.style.color = header ? COLORS[group] : group === 1 ? "#241f00" : "white"; if (!header) cell.dataset.number = number; fragment.append(cell); };
  if (portrait) { LETTERS.forEach(letter => add(letter, 0, true)); for (let row = 0; row < 15; row++) for (let col = 0; col < 5; col++) add(String(col * 15 + row + 1), col * 15 + row + 1); }
  else { for (let row = 0; row < 5; row++) { add(LETTERS[row], 0, true); for (let col = 1; col <= 15; col++) add(String(row * 15 + col), row * 15 + col); } }
  board.append(fragment); updateCells();
}
function updateCells() {
  const drawn = new Set(state.history), latest = state.history.at(-1);
  board.querySelectorAll("[data-number]").forEach(cell => { const n = +cell.dataset.number; cell.classList.toggle("lit", state.drawing ? preview.has(n) : drawn.has(n)); cell.classList.toggle("dim", state.drawing ? !preview.has(n) : !drawn.has(n)); cell.classList.toggle("latest", !state.drawing && n === latest); });
}
function updateUi() {
  const analog = state.mode === "analog"; digitalPanel.hidden = analog; analogPanel.hidden = !analog;
  el("digitalMode").classList.toggle("active", !analog); el("analogMode").classList.toggle("active", analog);
  el("digitalMode").setAttribute("aria-checked", String(!analog)); el("analogMode").setAttribute("aria-checked", String(analog));
  el("drawButton").textContent = state.drawing ? "抽選ストップ" : "抽選スタート"; el("drawButton").disabled = !state.drawing && state.history.length === 75; el("historyCount").textContent = state.history.length;
  updateCells(); renderRecentBalls();
}
function previewTick() { const pool = remaining(); preview = new Set(); while (preview.size < Math.min(10, pool.length)) preview.add(pool[rng.int(pool.length)]); updateCells(); }
async function toggleDrawing() {
  await audio.unlock();
  if (!state.drawing) { if (!remaining().length) return; speechSynthesis.cancel(); state.drawing = true; previewTick(); previewTimer = setInterval(previewTick, 250); audio.startLoop(state.mode === "analog"); }
  else { clearInterval(previewTimer); previewTimer = 0; audio.stopLoop(); const pool = remaining(), number = pool[rng.int(pool.length)]; state.history.push(number); state.drawing = false; preview.clear(); audio.complete(state.mode === "analog"); setTimeout(() => speak(number), state.mode === "analog" ? 650 : 450); }
  saveState(); updateUi();
}
function speak(number) { const utterance = new SpeechSynthesisUtterance(`${letterOf(number)}の${number}`); utterance.lang = "ja-JP"; utterance.rate = .9; utterance.volume = 1; speechSynthesis.cancel(); speechSynthesis.speak(utterance); }
function setMode(mode) { if (state.mode === mode) return; state.mode = mode; if (state.drawing) audio.startLoop(mode === "analog"); saveState(); updateUi(); }
function renderRecentBalls() { el("recentBalls").replaceChildren(...state.history.slice(-10).reverse().map(number => { const ball = document.createElement("div"); ball.className = "recent-ball"; ball.style.background = colorOf(number); ball.textContent = `${letterOf(number)} ${number}`; return ball; })); }
function renderHistory() { const sort = document.querySelector('input[name="sort"]:checked').value, rows = state.history.map((number, index) => ({number, index})); if (sort === "number") rows.sort((a,b) => a.number-b.number); el("historyBody").replaceChildren(...rows.map(item => { const tr = document.createElement("tr"); tr.innerHTML = `<td>${item.index + 1}</td><td style="color:${colorOf(item.number)};font-weight:800">${letterOf(item.number)}</td><td>${item.number}</td>`; return tr; })); }

function drawMachine(time) {
  const rect = canvas.getBoundingClientRect(), dpr = devicePixelRatio || 1; if (canvas.width !== Math.round(rect.width*dpr) || canvas.height !== Math.round(rect.height*dpr)) { canvas.width=Math.round(rect.width*dpr); canvas.height=Math.round(rect.height*dpr); }
  ctx.setTransform(dpr,0,0,dpr,0,0); const w=rect.width,h=rect.height,cx=w/2,cy=h*.45,r=Math.min(w*.31,h*.36); ctx.clearRect(0,0,w,h);
  ctx.lineCap="round"; ctx.strokeStyle="#cbd4e4";ctx.lineWidth=9;ctx.beginPath();ctx.arc(cx,cy,r,0,Math.PI*2);ctx.stroke();ctx.strokeStyle="#58667d";ctx.lineWidth=4;
  const rotation = state.drawing ? time*.003 : 0; for(let i=0;i<5;i++){const a=rotation+i*Math.PI/5;ctx.beginPath();ctx.moveTo(cx+Math.cos(a)*r,cy+Math.sin(a)*r);ctx.lineTo(cx-Math.cos(a)*r,cy-Math.sin(a)*r);ctx.stroke()}
  const count=Math.min(24,75-state.history.length); for(let i=0;i<count;i++){const a=i*2.399+rotation*(1+(i%3)*.2), rr=r*(.18+.7*((i*37)%23)/23), x=cx+Math.cos(a)*rr,y=cy+Math.sin(a)*rr;ctx.fillStyle=COLORS[i%5];ctx.beginPath();ctx.arc(x,y,Math.max(4,r*.055),0,Math.PI*2);ctx.fill()}
  ctx.strokeStyle="#d5deeb";ctx.lineWidth=10;ctx.beginPath();ctx.moveTo(cx-r*.45,cy+r*1.08);ctx.lineTo(cx-r*.65,cy+r*1.45);ctx.lineTo(cx+r*.65,cy+r*1.45);ctx.lineTo(cx+r*.45,cy+r*1.08);ctx.stroke();
  if(state.drawing){ctx.save();ctx.translate(cx+r*1.05,cy-r*.45);ctx.rotate(Math.sin(time*.009)*.65);ctx.strokeStyle="#d5deeb";ctx.lineWidth=12;ctx.beginPath();ctx.moveTo(0,0);ctx.lineTo(r*.48,-r*.28);ctx.stroke();ctx.fillStyle="#ef5350";ctx.beginPath();ctx.arc(r*.55,-r*.32,r*.13,0,Math.PI*2);ctx.fill();ctx.restore()}
  else if(state.history.length){const n=state.history.at(-1);ctx.fillStyle=colorOf(n);ctx.beginPath();ctx.arc(cx+r*.9,cy+r*.95,r*.24,0,Math.PI*2);ctx.fill();ctx.fillStyle="#111";ctx.font=`800 ${r*.16}px sans-serif`;ctx.textAlign="center";ctx.textBaseline="middle";ctx.fillText(`${letterOf(n)} ${n}`,cx+r*.9,cy+r*.95)}
  animationFrame=requestAnimationFrame(drawMachine);
}

el("drawButton").addEventListener("click", toggleDrawing); el("digitalMode").addEventListener("click",()=>setMode("digital")); el("analogMode").addEventListener("click",()=>setMode("analog"));
el("historyButton").addEventListener("click",()=>{renderHistory();el("historyDialog").showModal()}); document.querySelectorAll('input[name="sort"]').forEach(input=>input.addEventListener("change",renderHistory));
el("resetButton").addEventListener("click",()=>el("resetDialog").showModal()); el("confirmReset").addEventListener("click",()=>{clearInterval(previewTimer);audio.stopLoop();speechSynthesis.cancel();state={history:[],mode:"digital",drawing:false};preview.clear();saveState();updateUi()});
addEventListener("resize",renderBoard); addEventListener("pagehide",saveState); document.addEventListener("visibilitychange",()=>{if(document.hidden){audio.stopLoop();saveState()}else if(state.drawing){audio.unlock().then(()=>audio.startLoop(state.mode==="analog"))}});
renderBoard();updateUi();animationFrame=requestAnimationFrame(drawMachine);if(state.drawing){previewTick();previewTimer=setInterval(previewTick,250)}
if("serviceWorker" in navigator) addEventListener("load",()=>navigator.serviceWorker.register("sw.js"));
