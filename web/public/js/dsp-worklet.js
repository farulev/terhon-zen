class TerhonDspProcessor extends AudioWorkletProcessor {
  constructor() {
    super();
    this.mode = null;
    this.playing = false;
    this.sampleIndex = 0;
    this.gain = 0;
    this.targetGain = 0.85;
    this.fade = 0;
    this.fadeStep = 1 / (44100 * 0.8);
    this.fadingOut = false;
    this.pbL = [0, 0, 0, 0, 0, 0, 0];
    this.pbR = [0, 0, 0, 0, 0, 0, 0];
    this.brownL = 0;
    this.brownR = 0;
    this.lastLabel = "";
    this.port.onmessage = (ev) => {
      const msg = ev.data || {};
      if (msg.type === "start") {
        this.mode = msg.mode;
        this.playing = true;
        this.sampleIndex = 0;
        this.gain = 0;
        this.fade = 0;
        this.fadingOut = false;
        this.targetGain = msg.volume ?? 0.85;
        this.fadeStep = 1 / (sampleRate * ((msg.fadeInMs || 800) / 1000));
        this.pbL = [0, 0, 0, 0, 0, 0, 0];
        this.pbR = [0, 0, 0, 0, 0, 0, 0];
        this.brownL = 0;
        this.brownR = 0;
      } else if (msg.type === "stop") {
        this.fadingOut = true;
        this.fadeStep = 1 / (sampleRate * ((msg.fadeOutMs || 700) / 1000));
      } else if (msg.type === "volume") {
        this.targetGain = msg.volume ?? this.targetGain;
      }
    };
  }

  pink(side, white) {
    const p = side === "L" ? this.pbL : this.pbR;
    p[0] = 0.99886 * p[0] + white * 0.0555179;
    p[1] = 0.99332 * p[1] + white * 0.0750759;
    p[2] = 0.96900 * p[2] + white * 0.1538520;
    p[3] = 0.86650 * p[3] + white * 0.3104856;
    p[4] = 0.55000 * p[4] + white * 0.5329522;
    p[5] = -0.7616 * p[5] - white * 0.0168980;
    const out = (p[0] + p[1] + p[2] + p[3] + p[4] + p[5] + p[6] + white * 0.5362) * 0.055;
    p[6] = white * 0.115926;
    return out;
  }

  noise() { return Math.random() * 2 - 1; }

  render(mode, t) {
    const PI = Math.PI;
    const sin = Math.sin;
    const cos = Math.cos;
    const exp = Math.exp;
    let left = 0;
    let right = 0;
    let breath = 0;
    let label = "";
    switch (mode) {
      case "ORGANISM": {
        const breath1 = 0.72 + 0.28 * sin(2 * PI * 0.11 * t);
        const breath2 = 0.74 + 0.26 * sin(2 * PI * 0.13 * t + 1.4);
        const breath3 = 0.72 + 0.28 * sin(2 * PI * 0.17 * t + 2.8);
        const pulse = 0.88 + 0.12 * (0.5 - 0.5 * cos(2 * PI * 0.55 * t));
        const lobeC = breath1 * (0.20 * sin(2 * PI * 65.41 * t) + 0.11 * sin(2 * PI * 130.81 * t + 0.2) + 0.04 * sin(2 * PI * 196.23 * t));
        const lobeG = breath2 * (0.18 * sin(2 * PI * 98.00 * t + 0.5) + 0.10 * sin(2 * PI * 196.18 * t) + 0.035 * sin(2 * PI * 294.00 * t));
        const lobeD = breath3 * (0.15 * sin(2 * PI * 146.83 * t + 1.1) + 0.08 * sin(2 * PI * 293.84 * t) + 0.03 * sin(2 * PI * 440.49 * t));
        const shimmerEnv = 0.5 + 0.5 * sin(2 * PI * 0.045 * t);
        left = pulse * (lobeC * 0.85 + lobeG * 0.65 + lobeD * 0.35) + 0.028 * shimmerEnv * sin(2 * PI * 392.00 * t);
        right = pulse * (lobeC * 0.35 + lobeG * 0.65 + lobeD * 0.85) + 0.028 * (1.0 - 0.4 * shimmerEnv) * sin(2 * PI * 440.00 * t + 0.9);
        breath = 0.5 + 0.5 * sin(2 * PI * 0.11 * t);
        break;
      }
      case "DELTA_2HZ": {
        const bed = 0.06 * sin(2 * PI * 68.05 * t) * (0.85 + 0.15 * sin(2 * PI * 0.06 * t));
        left = 0.30 * sin(2 * PI * 136.1 * t) + bed;
        right = 0.30 * sin(2 * PI * 138.1 * t) + bed;
        break;
      }
      case "THETA_6HZ": {
        const bed = 0.06 * sin(2 * PI * 87.0 * t) * (0.85 + 0.15 * sin(2 * PI * 0.07 * t));
        left = 0.30 * sin(2 * PI * 174.0 * t) + bed;
        right = 0.30 * sin(2 * PI * 180.0 * t) + bed;
        break;
      }
      case "ALPHA_10HZ": {
        const bed = 0.05 * sin(2 * PI * 108.0 * t) * (0.88 + 0.12 * sin(2 * PI * 0.08 * t));
        left = 0.28 * sin(2 * PI * 216.0 * t) + bed;
        right = 0.28 * sin(2 * PI * 226.0 * t) + bed;
        break;
      }
      case "GAMMA_40HZ": {
        const bed = 0.05 * sin(2 * PI * 128.0 * t);
        left = 0.24 * sin(2 * PI * 256.0 * t) + bed;
        right = 0.24 * sin(2 * PI * 296.0 * t) + bed;
        break;
      }
      case "DRONE_432HZ": {
        const breathN = 0.86 + 0.14 * sin(2 * PI * 0.055 * t);
        const shimmerL = 0.88 + 0.12 * sin(2 * PI * 0.19 * t);
        const shimmerR = 0.88 + 0.12 * sin(2 * PI * 0.23 * t + 0.7);
        const base = 0.18 * sin(2 * PI * 108.0 * t) + 0.16 * sin(2 * PI * 216.0 * t);
        left = breathN * (base + 0.12 * shimmerL * sin(2 * PI * 432.0 * t) + 0.04 * sin(2 * PI * 648.0 * t));
        right = breathN * (base + 0.12 * shimmerR * sin(2 * PI * 432.4 * t) + 0.04 * sin(2 * PI * 648.3 * t));
        break;
      }
      case "SOLFEGGIO_528HZ": {
        const swell = 0.85 + 0.15 * sin(2 * PI * 0.06 * t);
        const pad = 0.15 * sin(2 * PI * 132.0 * t) + 0.15 * sin(2 * PI * 264.0 * t);
        const bellCycle = t % 14.0;
        const chime = Math.min(1, bellCycle / 0.04) * exp(-0.42 * bellCycle) * 0.12;
        left = swell * (pad + 0.11 * sin(2 * PI * 528.0 * t)) + chime * sin(2 * PI * 528.0 * t);
        right = swell * (pad + 0.11 * sin(2 * PI * 528.5 * t)) + chime * sin(2 * PI * 528.3 * t + 0.3);
        break;
      }
      case "OM_136HZ": {
        const cycle = 0.84 + 0.16 * sin(2 * PI * 0.045 * t);
        const p = t % 6.0;
        const pluck = Math.min(1, p / 0.12) * exp(-0.45 * p);
        const f0 = 136.1;
        left = cycle * (0.22 * sin(2 * PI * f0 * t) + 0.11 * sin(2 * PI * (f0 * 1.5) * t) + 0.09 * sin(2 * PI * (f0 * 2.0) * t) + 0.05 * pluck * sin(2 * PI * (f0 * 3.0) * t));
        right = cycle * (0.22 * sin(2 * PI * (f0 + 0.25) * t) + 0.11 * sin(2 * PI * (f0 * 1.5 - 0.2) * t) + 0.09 * sin(2 * PI * (f0 * 2.0 + 0.3) * t) + 0.05 * pluck * sin(2 * PI * (f0 * 3.0 + 0.4) * t));
        break;
      }
      case "PINK_1F":
        left = this.pink("L", this.noise());
        right = this.pink("R", this.noise());
        break;
      case "BROWN_1F2":
        this.brownL = (this.brownL + this.noise() * 0.025) * 0.996;
        this.brownR = (this.brownR + this.noise() * 0.025) * 0.996;
        left = Math.max(-0.85, Math.min(0.85, this.brownL)) * 0.55;
        right = Math.max(-0.85, Math.min(0.85, this.brownR)) * 0.55;
        break;
      case "BREATH_478": {
        const c = t % 19.0;
        const level = c < 4 ? 0.5 - 0.5 * cos(PI * c / 4) : c < 11 ? 1 : 0.5 + 0.5 * cos(PI * (c - 11) / 8);
        breath = level;
        label = c < 4 ? `Inhale · ${Math.max(1, 4 - Math.floor(c))}` : c < 11 ? `Hold · ${Math.max(1, 11 - Math.floor(c))}` : `Exhale · ${Math.max(1, 19 - Math.floor(c))}`;
        this.brownL = (this.brownL + this.noise() * 0.020) * 0.992;
        this.brownR = (this.brownR + this.noise() * 0.020) * 0.992;
        const freq = c < 4 ? 108 + 44 * level : c < 11 ? 152 : 98 + 54 * level;
        const hold = c >= 4 && c <= 11 ? 0.055 * (0.65 + 0.35 * sin(2 * PI * 0.6 * (c - 4))) * sin(2 * PI * 304 * t) : 0;
        const air = c < 4 ? 0.14 + 0.28 * level : c < 11 ? 0.04 : 0.10 + 0.34 * level;
        const padAmp = 0.09 + 0.15 * level;
        left = padAmp * (0.68 * sin(2 * PI * freq * t) + 0.22 * sin(2 * PI * freq * 1.5 * t) + 0.10 * sin(2 * PI * freq * 0.5 * t)) + hold + this.brownL * air;
        right = padAmp * (0.68 * sin(2 * PI * (freq + 0.45) * t) + 0.22 * sin(2 * PI * (freq * 1.5 + 0.3) * t) + 0.10 * sin(2 * PI * freq * 0.5 * t)) + hold + this.brownR * air;
        break;
      }
      case "BREATH_BOX": {
        const c = t % 16.0;
        const corner = Math.min(3, Math.floor(c / 4));
        const inCorner = c - corner * 4;
        const level = corner === 0 ? 0.5 - 0.5 * cos(PI * inCorner / 4) : corner === 1 ? 1 : corner === 2 ? 0.5 + 0.5 * cos(PI * inCorner / 4) : 0;
        breath = level;
        const names = ["Inhale", "Hold", "Exhale", "Hold"];
        label = `${names[corner]} · ${Math.max(1, 4 - Math.floor(inCorner))}`;
        const fluteFreq = 220 + 41.6 * level;
        const fluteAmp = corner === 3 ? 0.025 : 0.045 + 0.10 * level;
        left = fluteAmp * sin(2 * PI * fluteFreq * t);
        right = fluteAmp * sin(2 * PI * (fluteFreq + 0.8) * t);
        break;
      }
      case "ANAPANA_BREATH": {
        const c = t % 10;
        const level = c < 5 ? 0.5 - 0.5 * cos(PI * c / 5) : 0.5 + 0.5 * cos(PI * (c - 5) / 5);
        breath = level;
        label = c < 5 ? `Anapana · Inhale · ${Math.max(1, 5 - Math.floor(c))}` : `Anapana · Exhale · ${Math.max(1, 10 - Math.floor(c))}`;
        this.brownL = (this.brownL + this.noise() * 0.022) * 0.992;
        this.brownR = (this.brownR + this.noise() * 0.022) * 0.992;
        const tone = (0.04 + 0.06 * level) * sin(2 * PI * (136.1 + 18 * level) * t);
        left = this.brownL * (0.12 + 0.38 * level) + tone;
        right = this.brownR * (0.12 + 0.38 * level) + tone;
        break;
      }
      case "SCHUMANN_783HZ": {
        const bed = 0.07 * sin(2 * PI * 72.0 * t) * (0.85 + 0.15 * sin(2 * PI * 0.05 * t));
        left = 0.28 * sin(2 * PI * 144.0 * t) + bed;
        right = 0.28 * sin(2 * PI * 151.83 * t) + bed;
        break;
      }
      case "ISOCHRONIC_THETA_55HZ": {
        const pulse = 0.32 + 0.68 * (0.5 + 0.5 * sin(2 * PI * 5.5 * t));
        left = pulse * (0.20 * sin(2 * PI * 174.0 * t) + 0.10 * sin(2 * PI * 261.0 * t));
        right = pulse * (0.20 * sin(2 * PI * 174.3 * t) + 0.10 * sin(2 * PI * 261.4 * t));
        break;
      }
      case "GROUNDING_174HZ": {
        const breathN = 0.85 + 0.15 * sin(2 * PI * 0.05 * t);
        const sub = 0.16 * sin(2 * PI * 87.0 * t);
        left = breathN * (sub + 0.18 * sin(2 * PI * 174.0 * t) + 0.06 * sin(2 * PI * 348.0 * t));
        right = breathN * (sub + 0.18 * sin(2 * PI * 174.35 * t) + 0.06 * sin(2 * PI * 348.5 * t));
        break;
      }
      case "RELEASE_396HZ": {
        const breathN = 0.85 + 0.15 * sin(2 * PI * 0.055 * t);
        const base = 0.16 * sin(2 * PI * 198.0 * t);
        left = breathN * (base + 0.15 * sin(2 * PI * 396.0 * t) + 0.05 * sin(2 * PI * 594.0 * t));
        right = breathN * (base + 0.15 * sin(2 * PI * 396.4 * t) + 0.05 * sin(2 * PI * 594.5 * t));
        break;
      }
      case "PRO_SMR_14HZ": {
        this.brownL = (this.brownL + this.noise() * 0.015) * 0.996;
        this.brownR = (this.brownR + this.noise() * 0.015) * 0.996;
        const bed = 0.05 * sin(2 * PI * 110.0 * t);
        left = 0.26 * sin(2 * PI * 220.0 * t) + bed + this.brownL * 0.14;
        right = 0.26 * sin(2 * PI * 234.0 * t) + bed + this.brownR * 0.14;
        break;
      }
      case "PRO_DEEP_THETA_4_5HZ": {
        const shimmer = 0.86 + 0.14 * sin(2 * PI * 0.045 * t);
        const sub = 0.06 * sin(2 * PI * 80.0 * t);
        left = shimmer * (0.28 * sin(2 * PI * 160.0 * t) + 0.04 * sin(2 * PI * 320.0 * t)) + sub;
        right = shimmer * (0.28 * sin(2 * PI * 164.5 * t) + 0.04 * sin(2 * PI * 329.0 * t)) + sub;
        break;
      }
      case "PRO_EPSILON_0_5HZ": {
        const warmth = 0.88 + 0.12 * sin(2 * PI * 0.03 * t);
        const sub = 0.09 * sin(2 * PI * 60.0 * t);
        left = warmth * (0.27 * sin(2 * PI * 120.0 * t) + sub);
        right = warmth * (0.27 * sin(2 * PI * 120.5 * t) + sub);
        break;
      }
      case "PRO_GAMMA_PINK": {
        const wL = this.noise();
        this.pbL[0] = 0.99886 * this.pbL[0] + wL * 0.0555179;
        this.pbL[1] = 0.99332 * this.pbL[1] + wL * 0.0750759;
        this.pbL[2] = 0.96900 * this.pbL[2] + wL * 0.1538520;
        const pL = (this.pbL[0] + this.pbL[1] + this.pbL[2] + wL * 0.25) * 0.042;
        const wR = this.noise();
        this.pbR[0] = 0.99886 * this.pbR[0] + wR * 0.0555179;
        this.pbR[1] = 0.99332 * this.pbR[1] + wR * 0.0750759;
        this.pbR[2] = 0.96900 * this.pbR[2] + wR * 0.1538520;
        const pR = (this.pbR[0] + this.pbR[1] + this.pbR[2] + wR * 0.25) * 0.042;
        left = 0.20 * sin(2 * PI * 200.0 * t) + pL;
        right = 0.20 * sin(2 * PI * 240.0 * t) + pR;
        break;
      }
      case "PRO_285HZ": {
        const breathN = 0.84 + 0.16 * sin(2 * PI * 0.05 * t);
        const sub = 0.14 * sin(2 * PI * 142.5 * t);
        left = breathN * (sub + 0.18 * sin(2 * PI * 285.0 * t) + 0.07 * sin(2 * PI * 427.5 * t));
        right = breathN * (sub + 0.18 * sin(2 * PI * 285.3 * t) + 0.07 * sin(2 * PI * 427.9 * t));
        break;
      }
      case "PRO_852HZ": {
        const swell = 0.85 + 0.15 * sin(2 * PI * 0.045 * t);
        left = swell * (0.16 * sin(2 * PI * 213.0 * t) + 0.12 * sin(2 * PI * 426.0 * t) + 0.065 * sin(2 * PI * 852.0 * t));
        right = swell * (0.16 * sin(2 * PI * 213.25 * t) + 0.12 * sin(2 * PI * 426.4 * t) + 0.065 * sin(2 * PI * 852.5 * t));
        break;
      }
      case "VIPASSANA_BODY_SCAN": {
        const regionSec = 18;
        const regionIdx = Math.floor(t / regionSec) % 7;
        const inRegion = t % regionSec;
        breath = 0.5 - 0.5 * cos(2 * PI * t / 10);
        const names = ["Crown", "Face", "Shoulders", "Arms", "Torso", "Legs", "Whole Body"];
        label = `${names[regionIdx]} · ${Math.max(1, 18 - Math.floor(inRegion))}`;
        const bell = inRegion < 4.5 ? 0.18 * exp(-inRegion * 0.85) * (0.62 * sin(2 * PI * 256 * inRegion) + 0.26 * sin(2 * PI * 706 * inRegion) + 0.12 * sin(2 * PI * 512 * inRegion)) : 0;
        const drone = (0.075 + 0.035 * breath) * (0.72 * sin(2 * PI * 128 * t) + 0.28 * sin(2 * PI * 192 * t));
        left = drone + bell;
        right = drone * 0.98 + bell * 0.95;
        break;
      }
      case "METTA_BHAVANA": {
        const stepSec = 16;
        const stepIdx = Math.floor(t / stepSec) % 4;
        const inStep = t % stepSec;
        breath = 0.5 - 0.5 * cos(2 * PI * t / 11);
        const names = ["Metta · Peace to Self", "Metta · Loved Ones", "Metta · All Beings", "Metta · Boundless Kindness"];
        label = names[stepIdx];
        const chime = inStep < 3.5 ? 0.12 * exp(-inStep * 1.1) * sin(2 * PI * 528 * inStep) : 0;
        const amp = 0.09 + 0.06 * breath;
        left = amp * (0.55 * sin(2 * PI * 174 * t) + 0.30 * sin(2 * PI * 261.6 * t) + 0.15 * sin(2 * PI * 329.6 * t)) + chime;
        right = amp * (0.55 * sin(2 * PI * 174.5 * t) + 0.30 * sin(2 * PI * 262.1 * t) + 0.15 * sin(2 * PI * 330.0 * t)) + chime * 0.94;
        break;
      }
      case "ZEN_COUNTING": {
        const breathDur = 12;
        const countNum = (Math.floor(t / breathDur) % 10) + 1;
        const c = t % breathDur;
        const level = c < 4 ? 0.5 - 0.5 * cos(PI * c / 4) : c < 6 ? 1 : 0.5 + 0.5 * cos(PI * (c - 6) / 6);
        breath = level;
        label = c < 4 ? `Breath ${countNum}/10 · Inhale` : c < 6 ? `Breath ${countNum}/10 · Pause` : `Breath ${countNum}/10 · Exhale`;
        this.brownL = (this.brownL + this.noise() * 0.018) * 0.992;
        this.brownR = (this.brownR + this.noise() * 0.018) * 0.992;
        const tone = (0.06 + 0.08 * level) * sin(2 * PI * (136.1 + 28 * level) * t);
        left = tone + this.brownL * (0.08 + 0.22 * level);
        right = tone + this.brownR * (0.08 + 0.22 * level);
        break;
      }
      case "COHERENT_BREATH": {
        const c = t % 11;
        const level = c < 5.5 ? 0.5 - 0.5 * cos(PI * c / 5.5) : 0.5 + 0.5 * cos(PI * (c - 5.5) / 5.5);
        breath = level;
        label = c < 5.5 ? "Inhale" : "Exhale";
        const freq = 174 + 43.5 * level;
        const amp = 0.08 + 0.14 * level;
        left = amp * (0.70 * sin(2 * PI * freq * t) + 0.30 * sin(2 * PI * freq * 1.5 * t));
        right = amp * (0.70 * sin(2 * PI * (freq + 0.5) * t) + 0.30 * sin(2 * PI * (freq * 1.5 + 0.3) * t));
        break;
      }
      case "VIPASSANA_BELL_5M": {
        const interval = 300;
        const inSlot = t % interval;
        breath = inSlot < 6 ? 1 - inSlot / 6 : 0.12;
        const rem = Math.max(0, Math.floor(interval - inSlot));
        label = inSlot < 5 ? "Bell · Silent Sitting" : `Silence · Next bell ${Math.floor(rem / 60)}:${String(rem % 60).padStart(2, "0")}`;
        break;
      }
      case "NADI_SHODHANA": {
        const c = t % 24;
        const phase = Math.min(5, Math.floor(c / 4));
        const pT = c % 4;
        const level = phase === 0 || phase === 3 ? 0.5 - 0.5 * cos(PI * pT / 4) : phase === 1 || phase === 4 ? 1 : 0.5 + 0.5 * cos(PI * pT / 4);
        breath = level;
        const names = ["Left Nostril · Inhale", "Hold", "Right Nostril · Exhale", "Right Nostril · Inhale", "Hold", "Left Nostril · Exhale"];
        label = `${names[phase]} · ${Math.max(1, 4 - Math.floor(pT))}`;
        const freq = 174 + 36 * level;
        const amp = 0.05 + 0.09 * level;
        const tone = amp * (0.75 * sin(2 * PI * freq * t) + 0.25 * sin(2 * PI * freq * 1.5 * t));
        left = tone * (phase === 0 || phase === 5 ? 1 : 0.72);
        right = tone * (phase === 2 || phase === 3 ? 1 : 0.72);
        break;
      }
      case "PHYS_SIGH": {
        const c = t % 10;
        const level = c < 2.5 ? 0.72 * (0.5 - 0.5 * cos(PI * c / 2.5)) : c < 4 ? 0.72 + 0.28 * (0.5 - 0.5 * cos(PI * (c - 2.5) / 1.5)) : 0.5 + 0.5 * cos(PI * (c - 4) / 6);
        breath = level;
        label = c < 2.5 ? "Inhale" : c < 4 ? "Top-up Inhale" : "Long Exhale";
        const freq = 160 + 48 * level;
        const amp = 0.06 + 0.11 * level;
        left = amp * sin(2 * PI * freq * t);
        right = amp * sin(2 * PI * (freq + 0.4) * t);
        break;
      }
      case "WALKING_MED": {
        const c = t % 6;
        const phase = Math.min(2, Math.floor(c / 2));
        const pT = c % 2;
        breath = phase === 0 ? 0.5 - 0.5 * cos(PI * pT / 2) : phase === 1 ? 0.85 : 0.5 + 0.5 * cos(PI * pT / 2);
        label = phase === 0 ? "Lift Foot" : phase === 1 ? "Move Slowly" : "Place Gently";
        const mokugyo = phase === 2 && pT < 0.25 ? 0.16 * exp(-pT * 22) * (0.7 * sin(2 * PI * 310 * pT) + 0.3 * sin(2 * PI * 625 * pT)) : 0;
        left = mokugyo;
        right = mokugyo * 0.96;
        break;
      }
      case "GAMMA_40_PULSE": {
        const mod = 0.55 + 0.45 * sin(2 * PI * 40 * t);
        const carrier = 0.65 * sin(2 * PI * 200 * t) + 0.25 * sin(2 * PI * 400 * t) + 0.10 * sin(2 * PI * 300 * t);
        left = right = 0.16 * mod * carrier;
        break;
      }
      case "ALPHA_10_ISO": {
        const mod = 0.50 + 0.50 * sin(2 * PI * 10 * t);
        const carrier = 0.70 * sin(2 * PI * 216 * t) + 0.30 * sin(2 * PI * 324 * t);
        left = right = 0.17 * (0.25 + 0.75 * mod * mod) * carrier;
        break;
      }
      default:
        break;
    }
    return { left, right, breath, label };
  }

  process(_inputs, outputs) {
    const out = outputs[0];
    const L = out[0];
    const R = out[1] || out[0];
    if (!this.playing || !this.mode) {
      L.fill(0);
      if (R !== L) R.fill(0);
      return true;
    }
    let breath = 0;
    let label = this.lastLabel;
    for (let i = 0; i < L.length; i++) {
      if (this.fadingOut) {
        this.fade = Math.min(1, this.fade + this.fadeStep);
        this.gain = this.targetGain * (0.5 + 0.5 * Math.cos(Math.PI * this.fade));
        if (this.fade >= 1) {
          this.playing = false;
          this.gain = 0;
        }
      } else if (this.fade < 1) {
        this.fade = Math.min(1, this.fade + this.fadeStep);
        this.gain = this.targetGain * (0.5 - 0.5 * Math.cos(Math.PI * this.fade));
      } else {
        this.gain = this.targetGain;
      }
      const t = this.sampleIndex / sampleRate;
      const frame = this.render(this.mode, t);
      L[i] = frame.left * this.gain;
      R[i] = frame.right * this.gain;
      breath = frame.breath;
      if (frame.label) label = frame.label;
      this.sampleIndex++;
    }
    if (label !== this.lastLabel) {
      this.lastLabel = label;
      this.port.postMessage({ type: "breath", breath, label });
    } else if (breath) {
      this.port.postMessage({ type: "breath", breath, label });
    }
    return true;
  }
}

registerProcessor("terhon-dsp", TerhonDspProcessor);
