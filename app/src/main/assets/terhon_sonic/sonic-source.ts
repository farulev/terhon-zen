// Sonic organism, first version (beta). The sound is generated live in the browser from the same real signals the interface shows.
//   Rhythm    : a heartbeat. Slow at rest, quicker while it thinks, slower and dimmer when energy is low.
//   Harmony   : three voices tuned to a cello's C, G and D strings (the three lobes); the number of memory notes adds partials above them.
//   Timbre    : brighter while it thinks, darker when energy is low.
//   Theme     : a short motif made from the user's own memory notes (each note picks one scale degree), played when an answer finishes.
//   Space     : each lobe has its own stereo position and everything sits in a generated reverb.
// Council stages play in turn: Context, Critic (a clash if the Critic raised an objection), Synthesis (resolves to a fifth).
type Mode = "idle" | "thinking" | "low";
const mtof = (m: number) => 440 * Math.pow(2, (m - 69) / 12);
const D_MINOR = [0, 2, 3, 5, 7, 8, 10];
const hash = (s: string) => { let h = 2166136261; for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 16777619); } return h >>> 0; };

type Voice = { g: GainNode; f: BiquadFilterNode; base: number };
export class Engine {
  bus!: GainNode; master!: GainNode; voices: Voice[] = []; harm: { stop: () => void }[] = [];
  shimmer?: GainNode; mode: Mode = "idle"; energy = 1; notes: string[] = []; nextBeat = 0; beatIdx = 0; beats = 0;
  constructor(public ctx: BaseAudioContext, private dest: AudioNode) {}
  build() {
    const c = this.ctx;
    this.master = c.createGain(); this.master.gain.value = 0;
    const comp = c.createDynamicsCompressor(); // gentle limiter: the default (ratio 12, threshold -24 dB) squashed the whole bed on every kick and pumped
    comp.threshold.value = -8; comp.knee.value = 18; comp.ratio.value = 3; comp.attack.value = 0.012; comp.release.value = 0.35; this.master.connect(comp); comp.connect(this.dest);
    this.bus = c.createGain();
    const dry = c.createGain(); dry.gain.value = 0.8; this.bus.connect(dry); dry.connect(this.master);
    const conv = c.createConvolver(); const len = Math.floor(c.sampleRate * 2.8); const ir = c.createBuffer(2, len, c.sampleRate);
    for (let ch = 0; ch < 2; ch++) { const d = ir.getChannelData(ch); for (let i = 0; i < len; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / len, 2.6); }
    conv.buffer = ir; const wet = c.createGain(); wet.gain.value = 0.5; this.bus.connect(conv); conv.connect(wet); wet.connect(this.master);
    const so = c.createOscillator(); so.type = "sine"; so.frequency.value = mtof(79); this.shimmer = c.createGain(); this.shimmer.gain.value = 0; const sp = c.createStereoPanner(); sp.pan.value = 0.2; so.connect(this.shimmer); this.shimmer.connect(sp); sp.connect(this.bus); so.start();
    const roots = [36, 43, 50], pans = [-0.7, 0, 0.7], lfoHz = [0.13, 0.11, 0.15];
    roots.forEach((m, i) => {
      const g = c.createGain(); const base = 0.18; g.gain.value = base;
      const f = c.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 520; f.Q.value = 0.7;
      const p = c.createStereoPanner(); p.pan.value = pans[i];
      const o1 = c.createOscillator(); o1.type = "triangle"; o1.frequency.value = mtof(m);
      const o2 = c.createOscillator(); o2.type = "sine"; o2.frequency.value = mtof(m + 12) * 1.002; const g2 = c.createGain(); g2.gain.value = 0.3;
      const lfo = c.createOscillator(); lfo.frequency.value = lfoHz[i]; const ld = c.createGain(); ld.gain.value = 0.06; lfo.connect(ld); ld.connect(g.gain);
      o1.connect(f); o2.connect(g2); g2.connect(f); f.connect(g); g.connect(p); p.connect(this.bus);
      o1.start(); o2.start(); lfo.start(); this.voices.push({ g, f, base });
    });
  }
  /** Light control number from the server (organisms awake in the Terrarium): a faint high shimmer, louder with more of them. */
  setCrowd(n: number, at = this.ctx.currentTime) { this.shimmer?.gain.setTargetAtTime(0.004 * Math.min(Math.max(n, 0), 12), at, 1.5); }
  fadeIn(at: number) { this.master.gain.setTargetAtTime(0.55, at, 0.6); }
  fadeOut(at: number) { this.master.gain.setTargetAtTime(0, at, 0.25); }
  setMode(m: Mode, at = this.ctx.currentTime) {
    this.mode = m; if (!this.voices.length) return;
    const cut = { idle: 520, thinking: 1500, low: 260 }[m] * (0.55 + 0.45 * this.energy);
    const gain = { idle: 0.18, thinking: 0.24, low: 0.1 }[m];
    this.voices.forEach((v) => { v.f.frequency.setTargetAtTime(cut, at, 0.8); v.base = gain; v.g.gain.setTargetAtTime(gain, at, 0.8); });
  }
  setEnergy(p: number, at = this.ctx.currentTime) { this.energy = Math.max(0, Math.min(1, p)); this.setMode(this.mode, at); }
  setNotes(notes: string[], at = this.ctx.currentTime) {
    this.notes = notes; if (!this.voices.length) return;
    this.harm.forEach((h) => h.stop()); this.harm = [];
    const n = Math.min(notes.length, 5); const c = this.ctx;
    for (let i = 0; i < n; i++) {
      const deg = D_MINOR[hash(notes[i]) % 7];
      const o = c.createOscillator(); o.type = "sine"; o.frequency.value = mtof(62 + deg + (i % 2) * 12);
      const g = c.createGain(); g.gain.value = 0; g.gain.setTargetAtTime(0.03, at, 1.2);
      const p = c.createStereoPanner(); p.pan.value = (i - (n - 1) / 2) * 0.35;
      o.connect(g); g.connect(p); p.connect(this.bus); o.start(at);
      this.harm.push({ stop: () => { g.gain.setTargetAtTime(0, this.ctx.currentTime, 0.4); try { o.stop(this.ctx.currentTime + 2); } catch {} } });
    }
  }
  private kick(t: number, vel: number) {
    const c = this.ctx; const o = c.createOscillator(); const g = c.createGain(); o.type = "sine";
    o.frequency.setValueAtTime(95, t); o.frequency.exponentialRampToValueAtTime(42, t + 0.12);
    g.gain.setValueAtTime(0.0001, t); g.gain.linearRampToValueAtTime(0.5 * vel, t + 0.01); g.gain.exponentialRampToValueAtTime(0.001, t + 0.3); g.gain.linearRampToValueAtTime(0, t + 0.33);
    o.connect(g); g.connect(this.bus); o.start(t); o.stop(t + 0.36);
  }
  private interval() { return this.mode === "thinking" ? 0.9 : this.mode === "low" || this.energy < 0.12 ? 2.6 : 1.7; }
  skipped = 0;
  scheduleUntil(T: number) {
    // If the page was stalled or the timer throttled, the beats that were due are NOT replayed: events in the past all start at the same instant and sound like a burst of clicks.
    const now = this.ctx.currentTime;
    if (this.nextBeat < now - 0.05) { this.nextBeat = now + 0.05; this.skipped++; }
    while (this.nextBeat < T) {
      const t = this.nextBeat; this.kick(t, this.mode === "low" ? 0.5 : 1); this.kick(t + 0.22, 0.55); this.beats++;
      if (this.mode === "thinking" && this.voices.length) { // the lobes answer one after another
        const v = this.voices[this.beatIdx % 3]; v.g.gain.setTargetAtTime(v.base * 2, t, 0.05); v.g.gain.setTargetAtTime(v.base, t + 0.2, 0.3);
      }
      this.beatIdx++; this.nextBeat += this.interval();
    }
  }
  pluck(freq: number, t: number, dur = 1.4, vel = 0.12) {
    const c = this.ctx; const o = c.createOscillator(); o.type = "triangle"; o.frequency.value = freq;
    const f = c.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 1800; const g = c.createGain();
    g.gain.setValueAtTime(0.0001, t); g.gain.linearRampToValueAtTime(vel, t + 0.01); g.gain.exponentialRampToValueAtTime(0.0005, t + dur); g.gain.linearRampToValueAtTime(0, t + dur + 0.04);
    o.connect(f); f.connect(g); g.connect(this.bus); o.start(t); o.stop(t + dur + 0.1);
  }
  stage(name: string, objection?: boolean, at = this.ctx.currentTime) {
    if (name === "context") this.pluck(mtof(55), at);
    else if (name === "critic") { this.pluck(mtof(58), at); if (objection) this.pluck(mtof(59), at + 0.02, 1.2, 0.09); else this.pluck(mtof(65), at + 0.02, 1.2, 0.07); }
    else { this.pluck(mtof(62), at, 2, 0.12); this.pluck(mtof(57), at + 0.01, 2, 0.09); }
  }
  ping(at = this.ctx.currentTime) { this.pluck(mtof(74 + D_MINOR[Math.floor(Math.random() * 7)]), at, 0.6, 0.05); }
  motifDegrees() { const d = this.notes.slice(-8).map((n) => hash(n) % 7); while (d.length < 3) d.push([0, 2, 4][d.length]); return d; }
  motif(at = this.ctx.currentTime) {
    const c = this.ctx; const deg = this.motifDegrees();
    deg.forEach((dg, i) => {
      const t = at + i * 0.5; const o = c.createOscillator(); o.type = "sawtooth"; o.frequency.value = mtof(50 + D_MINOR[dg] + (dg > 3 ? 0 : 12));
      const vib = c.createOscillator(); vib.frequency.value = 5.5; const vg = c.createGain(); vg.gain.value = 5; vib.connect(vg); vg.connect(o.detune);
      const f = c.createBiquadFilter(); f.type = "lowpass"; f.frequency.value = 1100; const g = c.createGain();
      g.gain.setValueAtTime(0.0001, t); g.gain.linearRampToValueAtTime(0.07, t + 0.07); g.gain.setTargetAtTime(0.0001, t + 0.35, 0.18); g.gain.setValueAtTime(0.0001, t + 0.8); g.gain.linearRampToValueAtTime(0, t + 0.9);
      o.connect(f); f.connect(g); g.connect(this.bus); o.start(t); vib.start(t); o.stop(t + 0.95); vib.stop(t + 0.95);
    });
  }
}

// AudioWorklet meter: runs on the audio thread, reports RMS and a low/high split ~20 times a second. The WebGL visual reads it.
const METER_SRC = `class M extends AudioWorkletProcessor{constructor(){super();this.n=0;this.s=0;this.lo=0;this.l=0;this.h=0}
process(i){const c=i[0]&&i[0][0];if(!c)return true;for(let k=0;k<c.length;k++){const x=c[k];this.s+=x*x;this.lo+=0.03*(x-this.lo);this.l+=this.lo*this.lo;const hi=x-this.lo;this.h+=hi*hi}
this.n+=c.length;if(this.n>=2048){this.port.postMessage({rms:Math.sqrt(this.s/this.n),low:Math.sqrt(this.l/this.n),high:Math.sqrt(this.h/this.n)});this.n=0;this.s=0;this.l=0;this.h=0}return true}}
registerProcessor("terhon-meter",M)`;
export const level = { rms: 0, low: 0, high: 0 };

// Timer that is not throttled in background tabs (a worker), with a plain interval as fallback.
function ticker(cb: () => void, ms: number): () => void {
  let stop = () => {}; let fell = false;
  const fallback = () => { if (fell) return; fell = true; const id = setInterval(cb, ms); stop = () => clearInterval(id); };
  try {
    const url = URL.createObjectURL(new Blob([`setInterval(()=>postMessage(0),${ms})`], { type: "text/javascript" }));
    const w = new Worker(url); URL.revokeObjectURL(url); w.onmessage = cb; w.onerror = () => { w.terminate(); fallback(); }; stop = () => w.terminate();
  } catch { fallback(); }
  return () => stop();
}
class Sonic {
  private ctx?: AudioContext; private eng?: Engine; private stopTick?: () => void; private vis?: () => void;
  on = false; private bed?: GainNode; private bedLevel = 1; private subs = new Set<(b: boolean) => void>();
  private crowd = 0; private mode: Mode = "idle"; private energy = 1; private notes: string[] = [];
  subscribe(fn: (b: boolean) => void) { this.subs.add(fn); fn(this.on); return () => { this.subs.delete(fn); }; }
  private emit() { this.subs.forEach((f) => f(this.on)); }
  async start() {
    if (this.on) return;
    const AC = window.AudioContext || (window as any).webkitAudioContext; if (!AC) return;
    this.ctx = new AC({ latencyHint: "playback" }); await this.ctx.resume().catch(() => {}); // larger buffers: fewer underruns on phones
    this.bed = this.ctx.createGain(); this.bed.gain.value = this.bedLevel; this.bed.connect(this.ctx.destination);
    this.eng = new Engine(this.ctx, this.bed); this.eng.build();
    this.eng.energy = this.energy; this.eng.setMode(this.mode); this.eng.setNotes(this.notes);
    this.eng.setCrowd(this.crowd);
    try {
      const url = URL.createObjectURL(new Blob([METER_SRC], { type: "text/javascript" }));
      await this.ctx.audioWorklet.addModule(url); URL.revokeObjectURL(url);
      const m = new AudioWorkletNode(this.ctx, "terhon-meter"); const z = this.ctx.createGain(); z.gain.value = 0;
      this.eng.master.connect(m); m.connect(z); z.connect(this.ctx.destination);
      m.port.onmessage = (e) => { level.rms = e.data.rms; level.low = e.data.low; level.high = e.data.high; };
    } catch { /* no AudioWorklet: the visual falls back to its own idle motion */ }
    this.eng.nextBeat = this.ctx.currentTime + 0.3; this.eng.fadeIn(this.ctx.currentTime);
    this.stopTick = ticker(() => { if (this.ctx && this.eng && this.ctx.state === "running") this.eng.scheduleUntil(this.ctx.currentTime + 1.2); }, 100);
    // coming back to the tab or from a system suspend: resume the context and restart the pulse cleanly
    this.vis = () => { const c = this.ctx; if (!c || document.hidden) return; if (c.state !== "running") c.resume().catch(() => {}); if (this.eng) this.eng.nextBeat = c.currentTime + 0.3; };
    document.addEventListener("visibilitychange", this.vis); this.ctx.onstatechange = this.vis;
    this.on = true; this.emit();
    (window as any).__sonic = { state: () => ({ ctx: this.ctx?.state, beats: this.eng?.beats, mode: this.eng?.mode, notes: this.eng?.notes.length, harm: this.eng?.harm.length, rate: this.ctx?.sampleRate, level: { ...level } }) };
  }
  stop() {
    if (!this.on || !this.ctx || !this.eng) return;
    level.rms = level.low = level.high = 0; this.eng.fadeOut(this.ctx.currentTime); this.stopTick?.(); if (this.vis) document.removeEventListener("visibilitychange", this.vis); const c = this.ctx; this.on = false; this.emit();
    setTimeout(() => c.close().catch(() => {}), 900); this.ctx = undefined; this.eng = undefined; this.bed = undefined;
  }
  /** Loudness of the whole musical layer (1 = as before). The listen mode keeps it low under the speech. */
  setBed(v: number) { this.bedLevel = v; if (this.bed && this.ctx) this.bed.gain.setTargetAtTime(v, this.ctx.currentTime, 0.4); }
  toggle() { return this.on ? this.stop() : this.start(); }
  setMode(m: Mode) { this.mode = m; this.eng?.setMode(m); }
  setEnergy(p: number) { this.energy = p; this.eng?.setEnergy(p); }
  setNotes(n: string[]) { const same = n.length === this.notes.length && n.every((x, i) => x === this.notes[i]); this.notes = n; if (!same) this.eng?.setNotes(n); }
  control(awake: number) { this.crowd = awake; this.eng?.setCrowd(awake); }
  stage(name: string, objection?: boolean) { this.eng?.stage(name, objection); }
  motif() { this.eng?.motif(); }
  ping() { this.eng?.ping(); }
}
export const sonic = new Sonic();

// Offline render of a short demo (used for a sample file and for tests): rest, thinking with three council stages, motif.
export async function renderDemo(notes: string[]): Promise<{ wav: Blob; peak: number; rms: number }> {
  const SR = 44100, DUR = 26; const ctx = new OfflineAudioContext(2, SR * DUR, SR);
  const e = new Engine(ctx, ctx.destination); e.build(); e.fadeIn(0); e.setNotes(notes, 0); e.setMode("idle", 0); e.nextBeat = 0.3;
  e.scheduleUntil(9); e.setMode("thinking", 9);
  e.stage("context", undefined, 10.5); e.stage("critic", true, 14); e.stage("synthesis", undefined, 17.5);
  e.scheduleUntil(19.5); e.setMode("idle", 19.5); e.motif(20.5); e.scheduleUntil(DUR);
  const buf = await ctx.startRendering(); const L = buf.getChannelData(0), R = buf.getChannelData(1);
  let peak = 0, sum = 0; for (let i = 0; i < L.length; i++) { const v = Math.max(Math.abs(L[i]), Math.abs(R[i])); if (v > peak) peak = v; sum += L[i] * L[i]; }
  const n = L.length, ab = new ArrayBuffer(44 + n * 4), dv = new DataView(ab); const w = (o: number, s: string) => { for (let i = 0; i < s.length; i++) dv.setUint8(o + i, s.charCodeAt(i)); };
  w(0, "RIFF"); dv.setUint32(4, 36 + n * 4, true); w(8, "WAVEfmt "); dv.setUint32(16, 16, true); dv.setUint16(20, 1, true); dv.setUint16(22, 2, true); dv.setUint32(24, SR, true); dv.setUint32(28, SR * 4, true); dv.setUint16(32, 4, true); dv.setUint16(34, 16, true); w(36, "data"); dv.setUint32(40, n * 4, true);
  for (let i = 0; i < n; i++) { dv.setInt16(44 + i * 4, Math.max(-1, Math.min(1, L[i])) * 32767, true); dv.setInt16(46 + i * 4, Math.max(-1, Math.min(1, R[i])) * 32767, true); }
  return { wav: new Blob([ab], { type: "audio/wav" }), peak, rms: Math.sqrt(sum / n) };
}
if (typeof window !== "undefined") (window as any).__sonicDemo = async (notes: string[]) => { const r = await renderDemo(notes); const b = new Uint8Array(await r.wav.arrayBuffer()); let s = ""; for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode(...b.subarray(i, i + 0x8000)); return { b64: btoa(s), peak: r.peak, rms: r.rms }; };
