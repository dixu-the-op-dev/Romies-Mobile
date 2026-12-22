<div align="center">

# Security & Privacy Policy

**Built for local-first encryption, zero idle cloud listening, and explicit user boundaries.**

</div>

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 🔐 Security Architecture

| Protection | How It Works |
| :--- | :--- |
| **Encrypted Key Storage** | User-entered API keys (`Groq`, `Gemini`, `OpenAI`, `Anthropic`, `Grok xAI`, `OpenRouter`, `Fish Audio`, custom routers) are stored strictly on-device via `EncryptedSharedPreferences` (`MasterKey` AES-256-GCM) in `SecureKeyStore`. |
| **No Hardcoded Secrets** | `.env`, `google-services.json` secrets, and live tokens (`gsk_*`, `AQ.*`, `AIza*`) must never be committed. Use `.env.example` placeholders for local builds. |
| **Wake-Word Privacy** | Idle hands-free wake detection uses Android's local `SpeechRecognizer` (offline-first with automatic Android STT fallback) and **never uploads ambient audio to Groq Whisper or Gemini** while idle. |
| **Single-Frame Screen Vision** | `MediaProjection` captures a single frame only on explicit user trigger (`2× Tap` Ask Screen or a prompt requiring screen vision) — never continuous background recording. |
| **Isolated Accessibility** | `RoamiesAccessibilityService` runs inside the dedicated `:accessibility` process and reads UI labels or dispatches gestures only when the user explicitly enables **Autonomous Hands**. |

## 🛡️ Reporting a Vulnerability

Please report security concerns privately via GitHub Security Advisories or open a sanitized issue without posting live API keys, screenshots of credentials, or personal logs at [`dixu-the-op-dev/romies-mobile`](https://github.com/dixu-the-op-dev/romies-mobile/issues).
