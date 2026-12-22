<div align="center">

<img src=".github/assets/roamies-hero-banner.svg" alt="Roamies Mobile — iOS Liquid Glass AI Sidekick & Skydive Cloud Mode" width="100%" />

<br /><br />

[![Download Romies.apk](https://img.shields.io/badge/Download-Romies.apk-22C55E?style=for-the-badge&logo=android&logoColor=white&labelColor=09131C)](https://github.com/dixu-the-op-dev/romies-mobile/releases/latest/download/Romies.apk)
[![Build & Release CI](https://img.shields.io/github/actions/workflow/status/dixu-the-op-dev/romies-mobile/build-apk.yml?style=for-the-badge&label=CI%20%E2%80%A2%20Romies.apk&color=2DD4BF&labelColor=09131C)](https://github.com/dixu-the-op-dev/romies-mobile/actions/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=09131C)](https://kotlinlang.org/)
[![Android SDK](https://img.shields.io/badge/Android-SDK%2026%20%E2%86%92%2035-67E8F9?style=for-the-badge&labelColor=09131C)](https://developer.android.com/)
[![Animations](https://img.shields.io/badge/Animations-105%2B%20Presets-818CF8?style=for-the-badge&labelColor=09131C)](#-ios-liquid-glass--105-animations)
[![License](https://img.shields.io/badge/License-MIT-34D399?style=for-the-badge&labelColor=09131C)](LICENSE)

<p align="center">
  <strong>Roamies Mobile</strong> brings an ultra-expressive floating AI companion to native Android —
  uniting an <strong>iOS Liquid Glass frosted UI</strong>, <strong>105+ fluid interaction animations</strong>,
  <strong>9 distinct companion characters</strong> (including <strong>Roamie LED</strong> &amp; <strong>ChatGPT Skydive</strong>),
  <strong>hands-free offline-first wake-word detection</strong>, a <strong>4-layer Credit Saver</strong>,
  and an <strong>isolated autonomous Accessibility cursor</strong>.
</p>

<p align="center">
  <a href="#-highlights"><strong>Highlights</strong></a> •
  <a href="#-companion-roster"><strong>Companions</strong></a> •
  <a href="#-gestures-pixel-menu--cursor"><strong>Gestures &amp; Cursor</strong></a> •
  <a href="#-ios-liquid-glass--105-animations"><strong>Liquid Glass UI</strong></a> •
  <a href="#-architecture--credit-saver"><strong>Architecture</strong></a> •
  <a href="#-setup--local-build"><strong>Local Build</strong></a> •
  <a href="CHANGELOG.md"><strong>Changelog</strong></a>
</p>

</div>

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

<div align="center">
  <img src=".github/assets/roamies-motion-stats.svg" alt="Roamies Mobile Engineering Metrics: 105+ Animations, 9 Companions, 4x Credit Saver, 9 Router Presets, 25+ MCP Presets, 57 Kotlin Files" width="100%" />
</div>

<br />

## ✨ Highlights

| Pillar | What Makes It Stand Out |
| :--- | :--- |
| **iOS Liquid Glass UI** | Animated drifting mesh backdrop, translucent frosted cards with specular rim borders, fluid **floating capsule tab bar with sliding glass lens**, and bundled local iOS-inspired typography (`Plus Jakarta Sans` + `DM Sans` + `JetBrains Mono`). |
| **105+ Animations** | Centralized `IosMotionCatalog` powering **105 distinct named presets** across 7 motion families — elastic spring press-bounce, haptics, staggered reveals, glass shimmer sweeps, icon pops, push/pop transitions, audio equalizer bars, and breathing halos. |
| **Roamie LED & Skydive** | Pure background-free **18×18 diagonal icy-mint LED-matrix buddy** with a soft `6dp` drop shadow **plus** the **ChatGPT Skydive** 8-lobe puffy cloud badge with calm breathing motion and a minimal frosted top-pin `"Listening"` pill. |
| **Hands-Free Wake Word** | Continuous low-latency `SpeechRecognizer` loop (offline-first with automatic Android STT fallback — **zero idle API credits**), forgiving phonetic matching, live RMS audio equalizer, last-heard transcript pill, and **Listen & Test** button. |
| **4-Layer Credit Saver** | Local Fast-Path Router (instant 0-credit actions), FrameDiff signature skip gate, Tiered Model Routing (+ **Grok Credit Saver**), and an **Unlimited Router Pool** with **9 presets** &amp; round-robin multi-key cooldown failover. |
| **Multi-Model & Tools** | **7 LLM providers** (`Groq`, `Gemini`, `OpenAI`, `Anthropic`, `Grok xAI`, `Gemma 4 Offline`, `Custom`), **Gemini TTS &amp; Image Gen** (`AQ...` &amp; `AIza...` keys), **Whisper Flow** voice input, **8 Solid 3D models**, and **25+ MCP presets**. |
| **Isolated Hands** | Dedicated `android:process=":accessibility"` + `stopWithTask="false"` keeps autonomous taps, scrolls, typing, and UI inspection alive across app close/reopen via `RoamiesA11yBridge`. |

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 🎭 Companion Roster

<div align="center">
  <img src=".github/assets/roamies-companions-showcase.svg" alt="Roamies Mobile 9 Expressive Companion Characters Showcase" width="100%" />
</div>

<br />

> Switching to **ChatGPT Skydive** automatically shifts the entire app into a calm, ultra-minimal **blue-violet frosted glass aesthetic**, anchors the puffy 8-lobe cloud badge cleanly at the top center, and enables the **minimal `"Listening"` pill** (hidden for all other companions).

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 🕹️ Gestures, Pixel Menu & Cursor

<div align="center">
  <img src=".github/assets/roamies-gestures-grid.svg" alt="Roamies Mobile 6 Gesture Controls, 3s Pixel Radial Menu, and 5-Mode Dual-Theme Cursor" width="100%" />
</div>

| Interaction | Behavior |
| :--- | :--- |
| **1× Tap** (`< 250ms`) | Starts **Voice Talk** with outward mint LED ripples &amp; Whisper Flow live pill |
| **2× Tap** (`< 280ms`) | Triggers **Ask Screen** with cyan scan-line sweep &amp; single-frame `MediaProjection` vision |
| **3.0s Static Hold** | Opens the transparent **Pixel Radial Menu** branching directly to **Chat**, **Mic**, **Video**, and **Screen Share** |
| **Drag to Bottom** | Displays sleepy pixel eyes &amp; amber drop zone to **Snooze 5m** |
| **Fling Across Screen** | Bounces off screen borders with mint droplet particles &amp; dizzy **`X X`** pixel eyes |
| **2× Shake Phone** | State-aware shake: wakes the snoozed buddy immediately, or triggers playful dizzy drift while visible |

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 💎 iOS Liquid Glass & 105+ Animations

Every tap, toggle, tab switch, card entrance, modal reveal, and voice state in Roamies Mobile is choreographed through `IosMotionCatalog` (`IosLiquidGlassMotion.kt`):

| Motion Family | Presets | Examples |
| :--- | :---: | :--- |
| **Press &amp; Tap Micro-Interactions** | 15 | Soft squish, elastic release bounce, capsule compress, haptic pulse scale, micro tilt |
| **Entrance &amp; Exit Choreography** | 15 | iOS push/pop slides, frosted glass bloom, staggered rise, accordion open/close |
| **Continuous Ambient &amp; Glass Glow** | 15 | Drifting mesh orbs, breathing status dots, live 5-bar mic equalizer, sonar ring |
| **State Morph &amp; Feedback** | 15 | Sliding glass tab lens, switch thumb glide, error horizontal shake, success pop |
| **Icon &amp; Glyph Reactions** | 15 | Elastic icon pop, chevron 180° flip, sync spin sweep, mic active pulse, bell wiggle |
| **List, Sheet &amp; Scroll Motion** | 15 | Row cascades, dynamic insert/remove, large title collapse, rubber-band sheets |
| **Glass Shimmer, Lens &amp; Refraction** | 15 | Diagonal specular sweep, fluid lens stretch, rim light shift, liquid ripple bloom |

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 🏗️ Architecture & Credit Saver

<div align="center">
  <img src=".github/assets/roamies-architecture.svg" alt="Roamies Mobile Multi-Process Architecture, Wake Word Engine, and 4-Layer Credit Saver" width="100%" />
</div>

<br />

<details>
<summary><strong>🎙️ Supported Wake-Word Phrases (Offline-First + Auto Fallback)</strong></summary>

<br />

Wake word detection runs locally with **zero Groq/Gemini API credits** while idle, automatically falls back if offline speech packs are unavailable, and includes forgiving phonetic matching for common Android STT quirks:

- **Companions:** `"Hey Romie"` / `"Hey Roamie"` / `"Hey Roomy"` / `"Hey Rami"`, `"Hey Skydive"` / `"Hey Skydrive"`, `"Hey Jarvis"` / `"Hay Jerviz"`, `"Hey Glay"`, `"Hey Ultren"` / `"Hey Ultron"`, `"Ok Sarah"`, `"Hi Adrian"`, `"Hey Rita"`, `"Hey Anime Girl"`
- **AI Providers:** `"Hey Gemini"`, `"Hey Groq"`, `"Hey Grok"`, `"Hey Claude"`, `"Hey ChatGPT"`, `"Hey Gemma"` / `"Hey Gemma 4"`, `"Hey Ollama"`
- **One-Breath Commands:** `"Hey Roamie open YouTube"` or `"Hey Jarvis what is on my screen"` trigger action immediately without waiting for a second prompt.

</details>

<details>
<summary><strong>⚡ 4-Layer Credit Saver & Multi-Router Pool</strong></summary>

<br />

1. **Layer 1 — Local Fast-Path Router:** Resolves unambiguous device intents (`open yt`, `go back`, `home screen`, `scroll down`, `volume up`, `pause music`, `take a screenshot`, `set timer 5 minutes`, `ruko`) instantly with **0 cloud tokens**.
2. **Layer 2 — FrameDiff Vision Skip Gate:** Compares lightweight image signatures before attaching screenshot pixels to avoid resending unchanged screens.
3. **Layer 3 — Tiered Model Routing &amp; Grok Credit Saver:** Routes text-only requests to fast low-cost models (`grok-3-mini`, `gemini-2.5-flash-lite`, `llama-3.1-8b-instant`) and automatically upgrades to vision models only when pixels are needed.
4. **Layer 4 — Unlimited Free Router Pool:** Ships with **9 router presets** (OpenRouter Free &amp; OpenAI-compatible routers) with multi-key round-robin rotation and smart cooldown failover.

</details>

<details>
<summary><strong>📁 Repository Structure (57 Kotlin Files)</strong></summary>

<br />

```text
romies-mobile/
├── .github/
│   ├── assets/                     # Animated iOS Liquid Glass SVG showcase suite
│   ├── ISSUE_TEMPLATE/             # Structured Bug & Feature YAML forms
│   ├── PULL_REQUEST_TEMPLATE.md    # Contributor verification checklist
│   └── workflows/build-apk.yml     # Automated test + Romies.apk build & Release CI
├── app/src/main/
│   ├── java/com/example/
│   │   ├── ai/                     # GeminiApiClient, LlmApiClient, LocalFastPathRouter, FrameDiffHelper, McpCatalog, AppUiCommonSense
│   │   ├── data/                   # Room DB, DataStore prefs, Encrypted KeyStore, CompanionModels, RuntimeOverlayBus
│   │   ├── reminders/              # AlarmManager scheduler & BootCompletedReceiver
│   │   ├── service/                # RoamiesOverlayService, RoamiesAccessibilityService (:accessibility), RoamiesA11yBridge
│   │   ├── ui/
│   │   │   ├── components/         # CompanionAvatar, SkydiveGeometry, IosGlassComponents, 2.5D Comic Cards & Solid 3D Engine
│   │   │   ├── screens/            # ActivityMemory, Abilities, Model, Voice, Behavior, GeneralAbout, FirstLaunchSetupDialog
│   │   │   └── theme/              # Theme (IosGlassTokens), Type (SF Pro-style local fonts), IosLiquidGlassMotion (105+ presets)
│   │   └── voice/                  # SpeechVoiceController (continuous wake word), WakeWordMatcher, VoiceOutputManager
│   └── res/font/                   # Plus Jakarta Sans, DM Sans, JetBrains Mono, Space Grotesk, Outfit, Inter (.ttf)
├── app/src/test/                   # JUnit + Robolectric unit & UI test suites
├── CHANGELOG.md                    # Release milestones & highlights
├── CONTRIBUTING.md                 # Engineering conventions & workflow
└── SECURITY.md                     # Key encryption, privacy, and IPC security model
```

</details>

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 📲 Download `Romies.apk`

1. Grab the latest automated build from **[GitHub Releases (`Romies.apk`)](https://github.com/dixu-the-op-dev/romies-mobile/releases/latest/download/Romies.apk)** (built automatically via [GitHub Actions](.github/workflows/build-apk.yml)).
2. Install on any device running **Android 8.0+ (API 26 – 35)**.
3. Complete the **First-Launch Setup Wizard** to grant **Display over other apps**, **Microphone**, **Notifications**, and optional **Accessibility Hands** + **Screen Vision**.
4. Add your API keys under **Model** &amp; **Voice** (stored on-device inside AES-256 `EncryptedSharedPreferences`).

## 🛠️ Setup & Local Build

```bash
# 1. Optional environment template (keys can also be added inside the app)
cp .env.example .env

# 2. Run all unit & Robolectric tests
./gradlew :app:testDebugUnitTest --console=plain

# 3. Build debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug
```

> **Security Note:** Never commit `.env` or live API tokens (`gsk_*`, `AQ.*`, `AIza*`). See [SECURITY.md](SECURITY.md) for privacy and storage guarantees.

---

<div align="center">

**Built with Kotlin, Jetpack Compose Material 3, and iOS Liquid Glass precision.**

[Report a Bug](https://github.com/dixu-the-op-dev/romies-mobile/issues/new?template=bug_report.yml) •
[Request a Feature](https://github.com/dixu-the-op-dev/romies-mobile/issues/new?template=feature_request.yml) •
[Contributing Guide](CONTRIBUTING.md) •
[Security Policy](SECURITY.md) •
[MIT License](LICENSE)

</div>
