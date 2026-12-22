# Changelog

All notable upgrades to **Roamies Mobile** are documented here.

---

## iOS Liquid Glass, 105+ Animations & Wake-Word Fix

### Added
- **iOS Liquid Glass UI System (`IosGlassComponents.kt`, `Theme.kt`)** — Animated drifting mesh backdrop, translucent frosted cards with specular top-edge rims, fluid floating capsule tab bar with sliding glass lens, and dedicated light/dark/Skydive tokens (`LocalIosGlassTokens`).
- **iOS-Inspired Local Typography (`Type.kt`)** — Bundled `Plus Jakarta Sans` (display) and `DM Sans` (body/UI) alongside `JetBrains Mono` with tight tracking and tabular numerals (`tnum`).
- **105+ Named Motion Presets (`IosLiquidGlassMotion.kt`)** — Structured `IosMotionCatalog` across 7 categories (`Press & Tap`, `Entrance & Exit`, `Ambient Glow`, `State Morph`, `Icon & Glyph`, `List & Scroll`, `Glass Refraction`), wired with elastic spring bounce, haptics, staggered reveals, glass shimmer sweeps, and iOS push/pop `NavHost` transitions.
- **Live Wake-Word Diagnostics** — Real-time 5-bar mic equalizer (`IosAudioWaveBars`), live status label, last-heard transcript glass pill, and **Listen & Test** control inside the **Voice** tab.

### Fixed
- **Hands-Free Wake-Word Reliability (`SpeechVoiceController.kt`)** — Removed the phrase-clipping two-stage `AudioRecord` pre-gate in favor of a continuous offline-first `SpeechRecognizer` loop with automatic Android STT fallback, `ERROR_RECOGNIZER_BUSY` recovery, and automatic re-arming after TTS/commands finish.
- **Phonetic STT Matching (`WakeWordMatcher.kt`)** — Expanded aliases for common Android speech misfires (`"a roamie"`, `"ay rommy"`, `"hey rami"`, `"hey roomy"`, `"hey skydrive"`, `"hay jerviz"`).

---

## ChatGPT Skydive Edition & 4-Layer Credit Saver

### Added
- **ChatGPT Skydive Companion (`CompanionCharacter.SKYDIVE`)** — Exact 8-lobe puffy cloud badge with calm breathing motion, minimal frosted top-center `"Listening"` pill (shown only when Skydive is active), and `SKYDIVE_ROUNDED_TRIANGLE` cursor style.
- **Ultra-Minimal Skydive Theme** — Clean blue-violet frosted styling across the control panel (`LocalMinimalSkydiveStyle`).
- **4-Layer Credit Saver** — Layer 1 `LocalFastPathRouter` (0-credit instant intents), Layer 2 `FrameDiffHelper` vision skip gate, Layer 3 Tiered Model Routing & Grok Credit Saver, and Layer 4 Unlimited Free Router Pool with **9 presets** and multi-key round-robin cooldown rotation.
- **3s Static Hold Pixel Radial Menu** — Background-free pixel branches connecting to **Chat**, **Mic**, **Video**, and **Screen Share**.
- **First-Launch Setup Wizard** — Guided setup pop-ups for permissions, companion selection, and API configuration.

---

## Core Foundation (v1.0)

### Added
- Background-free **18×18 LED-matrix floating buddy (`Roamie LED`)** with `6dp` elliptical drop shadow, 6 gesture controls, velocity fling physics, and 12 expressive moods.
- **5-Mode Autonomous Cursor** (`POINTER`, `SCROLL_DRAG`, `TYPE_TEXT`, `THINKING_SCAN`, `HIGHLIGHT_RING`) powered by isolated `:accessibility` process + `RoamiesA11yBridge`.
- **2.5D Comic Cards**, **8 Solid 3D Models**, **Gemini TTS & Image Generation** (`AQ...` & `AIza...` keys), **Whisper Flow** voice input, **Room** memory store, **AlarmManager** routines, and **25+ MCP presets**.
