import { mediaBase } from "./media-base.js";

const VOLUME = 0.85;
const LOOP_XFADE_MAX = 3.5;

function equalPower(p) {
  const x = Math.max(0, Math.min(1, p));
  const a = x * Math.PI / 2;
  return [Math.cos(a), Math.sin(a)];
}

function loopCrossfadeSec(duration) {
  if (duration <= 0.4) return 0;
  return Math.min(LOOP_XFADE_MAX, duration / 4);
}

export class AudioEngine {
  constructor() {
    this.ctx = null;
    this.master = null;
    this.format = "m4a";
    this.mediaRoot = "/media";
    this.buffers = new Map();
    this.loading = new Map();
    this.loop = null;
    this.dspNode = null;
    this.workletReady = false;
    this.unlocked = false;
    this.onBreath = null;
    this.currentKind = null;
    this.wantPlay = false;
  }

  pickFormat() {
    const a = document.createElement("audio");
    const ogg = a.canPlayType('audio/ogg; codecs="vorbis"');
    this.format = ogg === "probably" || ogg === "maybe" ? "ogg" : "m4a";
    this.oggSupport = ogg || "";
    return this.format;
  }

  soundUrl(name) {
    return `${this.mediaRoot}/sounds/${name}.${this.format}`;
  }

  async unlock() {
    this.mediaRoot = await mediaBase();
    if (!this.ctx) {
      const Ctx = window.AudioContext || window.webkitAudioContext;
      this.ctx = new Ctx();
      this.master = this.ctx.createGain();
      this.master.gain.value = 1;
      this.master.connect(this.ctx.destination);
      this.pickFormat();
    }
    if (this.ctx.state !== "running") {
      try { await this.ctx.resume(); } catch (_) {}
    }
    if (!this.workletReady) {
      try {
        await this.ctx.audioWorklet.addModule("/js/dsp-worklet.js");
        this.workletReady = true;
      } catch (err) {
        console.warn("worklet", err);
      }
    }
    this.unlocked = this.ctx.state === "running";
    this.bindSession();
    return this.unlocked;
  }

  bindSession() {
    if (!("mediaSession" in navigator)) return;
    navigator.mediaSession.metadata = new MediaMetadata({
      title: "Terhon Zen",
      artist: "Terhon Zen",
      album: "Meditation",
    });
    navigator.mediaSession.setActionHandler("play", () => this.resume());
    navigator.mediaSession.setActionHandler("pause", () => this.pause());
    navigator.mediaSession.setActionHandler("stop", () => this.stopAll());
  }

  async loadBuffer(name) {
    if (this.buffers.has(name)) return this.buffers.get(name);
    if (this.loading.has(name)) return this.loading.get(name);
    const job = (async () => {
      const res = await fetch(this.soundUrl(name));
      if (!res.ok) throw new Error("sound missing " + name);
      const raw = await res.arrayBuffer();
      const buf = await this.ctx.decodeAudioData(raw.slice(0));
      this.buffers.set(name, buf);
      this.loading.delete(name);
      return buf;
    })();
    this.loading.set(name, job);
    return job;
  }

  retainOnly(names) {
    for (const key of [...this.buffers.keys()]) {
      if (!names.includes(key) && key !== "ambient_bell") this.buffers.delete(key);
    }
  }

  async preload(names) {
    await this.unlock();
    await Promise.all(names.filter(Boolean).map((n) => this.loadBuffer(n).catch(() => null)));
    this.retainOnly(names);
  }

  startLoop(name, fadeInMs = 800) {
    const buf = this.buffers.get(name);
    if (!buf) return;
    this.stopLoop(1050);
    const gain = this.ctx.createGain();
    gain.gain.value = 0;
    gain.connect(this.master);
    const voice = {
      name,
      buf,
      gain,
      sources: [],
      startedAt: this.ctx.currentTime,
      fadeInMs,
      fadingOut: false,
      timer: null,
    };
    this.loop = voice;
    this.scheduleLoop(voice, 0, fadeInMs / 1000);
    const now = this.ctx.currentTime;
    gain.gain.cancelScheduledValues(now);
    gain.gain.setValueAtTime(0, now);
    gain.gain.linearRampToValueAtTime(VOLUME, now + fadeInMs / 1000);
  }

  scheduleLoop(voice, offset, fadeHint) {
    if (voice.fadingOut || this.loop !== voice) return;
    const src = this.ctx.createBufferSource();
    src.buffer = voice.buf;
    const g = this.ctx.createGain();
    src.connect(g);
    g.connect(voice.gain);
    const now = this.ctx.currentTime;
    src.start(now, offset);
    voice.sources.push({ src, g, start: now, offset });
    const dur = voice.buf.duration;
    const xfade = loopCrossfadeSec(dur);
    const playFor = Math.max(0.05, dur - offset - xfade);
    voice.timer = setTimeout(() => this.crossfadeLoop(voice), playFor * 1000);
  }

  crossfadeLoop(voice) {
    if (voice.fadingOut || this.loop !== voice) return;
    const dur = voice.buf.duration;
    const xfade = loopCrossfadeSec(dur);
    if (xfade <= 0) {
      this.scheduleLoop(voice, 0);
      return;
    }
    const now = this.ctx.currentTime;
    const prev = voice.sources[voice.sources.length - 1];
    const next = this.ctx.createBufferSource();
    next.buffer = voice.buf;
    const gNext = this.ctx.createGain();
    next.connect(gNext);
    gNext.connect(voice.gain);
    gNext.gain.setValueAtTime(0, now);
    if (prev) {
      prev.g.gain.cancelScheduledValues(now);
      prev.g.gain.setValueAtTime(1, now);
      const steps = 24;
      for (let i = 0; i <= steps; i++) {
        const p = i / steps;
        const [outG, inG] = equalPower(p);
        prev.g.gain.linearRampToValueAtTime(outG, now + xfade * p);
        gNext.gain.linearRampToValueAtTime(inG, now + xfade * p);
      }
    } else {
      gNext.gain.setValueAtTime(1, now);
    }
    next.start(now, 0);
    voice.sources.push({ src: next, g: gNext, start: now, offset: 0 });
    setTimeout(() => {
      if (prev) {
        try { prev.src.stop(); } catch (_) {}
        voice.sources = voice.sources.filter((s) => s !== prev);
      }
    }, xfade * 1000 + 40);
    const playFor = Math.max(0.05, dur - xfade);
    voice.timer = setTimeout(() => this.crossfadeLoop(voice), playFor * 1000);
  }

  stopLoop(fadeOutMs = 700) {
    const voice = this.loop;
    if (!voice) return;
    this.loop = null;
    voice.fadingOut = true;
    if (voice.timer) clearTimeout(voice.timer);
    const now = this.ctx.currentTime;
    voice.gain.gain.cancelScheduledValues(now);
    voice.gain.gain.setValueAtTime(voice.gain.gain.value, now);
    voice.gain.gain.linearRampToValueAtTime(0, now + fadeOutMs / 1000);
    setTimeout(() => {
      for (const s of voice.sources) {
        try { s.src.stop(); } catch (_) {}
      }
      try { voice.gain.disconnect(); } catch (_) {}
    }, fadeOutMs + 40);
  }

  async startDsp(mode, fadeInMs = 800) {
    await this.unlock();
    if (!this.workletReady) return;
    this.stopDsp(1050);
    const node = new AudioWorkletNode(this.ctx, "terhon-dsp", { outputChannelCount: [2] });
    node.port.onmessage = (ev) => {
      if (ev.data?.type === "breath" && this.onBreath) this.onBreath(ev.data);
    };
    node.connect(this.master);
    node.port.postMessage({ type: "start", mode, volume: VOLUME, fadeInMs });
    this.dspNode = node;
  }

  stopDsp(fadeOutMs = 700) {
    const node = this.dspNode;
    if (!node) return;
    this.dspNode = null;
    node.port.postMessage({ type: "stop", fadeOutMs });
    setTimeout(() => {
      try { node.disconnect(); } catch (_) {}
    }, fadeOutMs + 40);
  }

  async playScene(scene, neighbors = []) {
    await this.unlock();
    this.wantPlay = true;
    this.currentKind = scene.id;
    const needed = [];
    if (scene.recording) needed.push(scene.recording);
    for (const n of neighbors) if (n?.recording) needed.push(n.recording);
    needed.push("ambient_bell");
    await this.preload(needed);
    if (scene.dsp) {
      if (!scene.layered) this.stopLoop(1050);
      await this.startDsp(scene.dsp, this.loop || this.dspNode ? 900 : 800);
      if (scene.layered && scene.recording) this.startLoop(scene.recording, 900);
    } else if (scene.recording) {
      this.stopDsp(1050);
      this.startLoop(scene.recording, this.currentKind == null ? 800 : 900);
    }
    if ("mediaSession" in navigator) navigator.mediaSession.playbackState = "playing";
  }

  pause() {
    this.wantPlay = false;
    this.stopLoop(700);
    this.stopDsp(700);
    if (this.ctx) this.ctx.suspend().catch(() => {});
    if ("mediaSession" in navigator) navigator.mediaSession.playbackState = "paused";
  }

  async resume() {
    if (!this.ctx) return;
    await this.ctx.resume();
    if ("mediaSession" in navigator) navigator.mediaSession.playbackState = "playing";
  }

  stopAll() {
    this.wantPlay = false;
    this.stopLoop(250);
    this.stopDsp(250);
    if ("mediaSession" in navigator) navigator.mediaSession.playbackState = "none";
  }

  async playBell() {
    await this.unlock();
    try {
      const buf = await this.loadBuffer("ambient_bell");
      const src = this.ctx.createBufferSource();
      const g = this.ctx.createGain();
      src.buffer = buf;
      g.gain.value = 0.72 * VOLUME;
      src.connect(g);
      g.connect(this.master);
      src.start();
    } catch (_) {}
  }

  handleVisibility() {
    if (!this.ctx) return;
    if (document.visibilityState === "visible" && this.wantPlay) {
      this.ctx.resume().catch(() => {});
    }
  }

  handleInterruption() {
    if (!this.ctx) return;
    if (this.wantPlay) this.ctx.resume().catch(() => {});
  }
}
