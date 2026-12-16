<div align="center">

<img src=".github/assets/roamies-hero-banner.svg" alt="Roamies Mobile — Obsidian Mint-Teal LED AI Sidekick" width="100%" />

<br /><br />

[![Download Romies.apk](https://img.shields.io/badge/Download-Romies.apk-22C55E?style=for-the-badge&logo=android&logoColor=white&labelColor=0B0F13)](https://github.com/dixu-the-op-dev/romies-mobile/releases/latest/download/Romies.apk)
[![Build & Release CI](https://img.shields.io/github/actions/workflow/status/dixu-the-op-dev/romies-mobile/build-apk.yml?style=for-the-badge&label=CI%20%E2%80%A2%20Romies.apk&color=2DD4BF&labelColor=0B0F13)](https://github.com/dixu-the-op-dev/romies-mobile/actions/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=0B0F13)](https://kotlinlang.org/)
[![Android SDK](https://img.shields.io/badge/Android-SDK%2026%20%E2%86%92%2035-2DD4BF?style=for-the-badge&labelColor=0B0F13)](https://developer.android.com/)

<p>
  <strong>Roamies Mobile</strong> brings the <em>KenKaiii/Roamies</em> desktop AI companion experience to native Android —
  featuring a <strong>background-free 2D LED-matrix floating buddy</strong>, <strong>6 desktop-faithful gestures</strong>,
  <strong>2.5D comic overlay cards</strong>, a <strong>5-mode Green/Black/White autonomous cursor</strong>,
  <strong>Whisper Flow voice input</strong>, and an <strong>obsidian-emerald Liquid Glass control panel</strong>.
</p>

[Download `Romies.apk`](https://github.com/dixu-the-op-dev/romies-mobile/releases/latest/download/Romies.apk) •
[Gestures & Cursor](#-gesture-controls--5-mode-cursor) •
[Architecture](#-architecture--process-isolation) •
[Build Setup](#-setup--local-build) •
[Contributing](CONTRIBUTING.md)

</div>

---

## ✨ Highlights & Aesthetic

| Layer | Design & Implementation |
| :--- | :--- |
| **Floating Buddy** | Zero card/pill background — pure **18×18 LED-matrix (`Roamie LED`)**, **60 FPS Cyan Dot-Sphere (`JARVIS`)**, and 6 pixel companions (`GlayOS`, `Rita X`, & more) with dynamic **6dp elliptical drop shadows**. |
| **Fling Physics** | Real `VelocityTracker` fling physics that bounce off screen edges (`0.74f` restitution), shed mint/water-droplet trail particles, and flash dizzy **`X X`** pixel eyes before snapping back to the edge. |
| **5-Mode Cursor** | Full-screen touch-transparent overlay rendering the signature **Green (`#22C55E`) / Black (`#000000`) / White (`#FFFFFF`)** cursor across `POINTER` (cubic-bezier glide + tap ripple), `SCROLL_DRAG`, `TYPE_TEXT`, `THINKING_SCAN`, and `HIGHLIGHT_RING`. |
| **2.5D Comic Cards** | Explain Cards, Walkthrough Bubbles, Nudges, and the Whisper Flow Voice Pill styled with `2dp` neon borders, comic speech-bubble tails, and hard `5dp × 5dp` `#05080D` offset shadows. |
| **Liquid Glass Panel** | Obsidian-emerald radial gradient backdrop, frosted translucent cards with specular edge highlights, floating 5-tab bottom bar (`Memory`, `Abilities`, `Model`, `Voice`, `Behavior`), and bundled `Space Grotesk`, `Outfit`, `Inter`, & `JetBrains Mono` typography. |
| **Multi-Model AI** | **Groq** (`llama-4-scout`), **Gemini** (`AQ...` & `AIza...` keys via `x-goog-api-key` + Vertex fallback) for TTS & Image Generation (`Save to Gallery`, `Share`, `Clear`), **OpenRouter**, **OpenAI**, **Anthropic**, & **Custom** endpoints. |
| **Resilient Hands** | Isolated `android:process=":accessibility"` + `stopWithTask="false"` keeps Accessibility connected across app close/reopen, bridged synchronously to `RoamiesOverlayService` via `RoamiesA11yBridge`. |

---

## 🕹️ Gesture Controls & 5-Mode Cursor

<div align="center">
  <img src=".github/assets/roamies-gestures-grid.svg" alt="Roamies Mobile 6 Gestures and 5 Cursor Modes" width="100%" />
</div>

| Gesture | Action |
| :--- | :--- |
| **1x Tap** (`< 250ms`) | Starts **Voice Talk** with outward mint LED ripples & Whisper Flow live pill |
| **2x Tap** (`< 280ms`) | Triggers **Ask Screen** with cyan scan-line sweep + single-frame `MediaProjection` vision |
| **3.0s Static Hold** | Fills a `360°` mint progress ring & opens the floating **Ask Roamies** text prompt bar |
| **Drag to Bottom** | Displays sleepy pixel eyes + amber-mint **Snooze (5m)** drop zone |
| **Fling Across Screen** | Bounces off screen borders with mint droplet particles & playful dizzy **`X X`** eyes |
| **2x Shake Phone** (`< 1.5s`) | Wakes the snoozed buddy immediately with a radial energy burst |

---

## 🧠 AI Providers, Voice & Tools

- **LLM Brain**: Defaults to **Groq** (`meta-llama/llama-4-scout-17b-16e-instruct`) with structured multi-step action loops (`continueObserving`) and live Accessibility UI tree inspection. Also supports **Gemini**, **OpenRouter**, **OpenAI**, **Anthropic**, and **Custom** OpenAI-compatible servers.
- **Voice Output**: **Gemini Native TTS** (`Charon` default for `JARVIS`, selectable voices) with automatic **Android System TTS** fallback, plus optional **Fish Audio**.
- **Voice Input**: **Whisper Flow (Android STT)** with real-time waveform bars, live transcript pill, and **Groq Whisper** mode.
- **Image Generation**: In-card **Gemini Image Generation** supporting both **`AQ...`** and **`AIza...`** keys, complete with **Save to Gallery** (zero-permission `MediaStore`), **Share** (`FileProvider`), and **Clear** buttons.
- **Memory, Skills, Routines & MCP**: Persistent **Room** database for memories, exact `AlarmManager` routine nudges, auto-learned multi-step Skills, and live HTTP/SSE **MCP Server** tool discovery.

---

## 🏗️ Architecture & Process Isolation

<div align="center">
  <img src=".github/assets/roamies-architecture.svg" alt="Roamies Mobile Multi-Process Architecture" width="100%" />
</div>

```text
romies-mobile/
├── .github/
│   ├── assets/                     # Obsidian-mint SVG banners & architecture diagrams
│   ├── ISSUE_TEMPLATE/             # Structured Bug & Feature YAML forms
│   └── workflows/build-apk.yml     # Automated test + Romies.apk build & Release CI
├── app/src/main/
│   ├── java/com/example/
│   │   ├── ai/                     # GeminiApiClient, LlmApiClient, McpAndWebEngine
│   │   ├── data/                   # Room DB, DataStore prefs, Encrypted KeyStore, Bus
│   │   ├── reminders/              # AlarmManager scheduler & BootCompletedReceiver
│   │   ├── service/                # RoamiesOverlayService, RoamiesAccessibilityService (:accessibility), RoamiesA11yBridge
│   │   ├── ui/                     # Liquid Glass screens, CompanionAvatar, 2.5D comic components, theme
│   │   └── voice/                  # Whisper Flow & Android Speech/TTS controller
│   └── res/
│       ├── font/                   # Space Grotesk, Outfit, Inter, JetBrains Mono (.ttf)
│       └── xml/                    # accessibility_service_config.xml, file_paths.xml
└── app/src/test/                   # JUnit + Robolectric UI & repository tests
```

---

## 📲 Download `Romies.apk`

1. Grab the latest automated build directly from **[GitHub Releases (`Romies.apk`)](https://github.com/dixu-the-op-dev/romies-mobile/releases/latest/download/Romies.apk)** (published automatically on every push to `main` via [GitHub Actions](.github/workflows/build-apk.yml)).
2. Install `Romies.apk` on any device running **Android 8.0+ (API 26 – 35)**.
3. Open **Roamies Mobile**, grant **Display over other apps**, **Microphone**, **Notifications**, and optionally enable **Accessibility Hands** + **Screen Vision**.
4. Add your **Groq** and/or **Gemini (`AQ...` or `AIza...`)** API keys under the **Model** and **Voice** tabs (stored locally in `EncryptedSharedPreferences`).

---

## 🛠️ Setup & Local Build

### Prerequisites
- **JDK 17** & **Android SDK** (Compile SDK 36 / Target SDK 35 / Min SDK 26)
- Copy `.env.example` to `.env` (optional for build-time injection; keys can also be entered directly inside the app):

```bash
cp .env.example .env
```

### Build & Test Commands

```bash
# Run unit + Robolectric UI tests
./gradlew :app:testDebugUnitTest

# Build debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug
```

> **Note:** Never commit `.env` or real API keys. Check [SECURITY.md](SECURITY.md) for key storage and permission details.

---

## 📄 License

Released under the [MIT License](LICENSE).
