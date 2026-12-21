# Terhon Zen

Minimalist **Vipassana & Science-Backed Meditation + 100% Offline AI** Android app (`com.terhon.vipassana`).

## Highlights
- **Pure Immersive Canvas:** Top-right voice waveform icon only; pure animated golden Organism emblem in the center (tap to Play/Pause — zero triangle or overlay icons); tap anywhere to hide all glass UI.
- **21 Soundscapes & Visuals:** Swipe left/right across all 13 original Terhon meditation & nature soundscapes + 8 real-time stereo 44.1 kHz DSP tracks (Theta 6 Hz, Alpha 10 Hz, Gamma 40 Hz binaural beats, Pink 1/f, Brown 1/f², Tibetan Singing Bowl & Bell, 4-7-8 Breathing, Box Breathing).
- **Swipe-Up Glass Menu:** Light/Dark theme, Brain/Organism/Swarm mode selector, 10/20/30/60-min Vipassana timer with singing-bowl bell, Guided Vipassana quick-starts, optional History toggle (off by default), and Share APK.
- **100% Offline AI:** Bundles MediaPipe `Qwen2.5-0.5B-Instruct` (`app/src/main/assets/models/`) with automatic RAM-based context profiling (`ActivityManager.MemoryInfo`) and a built-in RU/EN Vipassana & neuroscience knowledge base.

## Building from Source
1. Download the MediaPipe model into `app/src/main/assets/models/`:
   ```bash
   mkdir -p app/src/main/assets/models
   curl -fSL "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task" \
     -o app/src/main/assets/models/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task
   ```
2. Build the APK:
   ```bash
   ./gradlew assembleDebug
   ```

## Downloads
Prebuilt signed APK releases are published in [GitHub Releases](https://github.com/farulev/terhon-zen/releases/latest) and on [terhon.com](https://terhon.com/).