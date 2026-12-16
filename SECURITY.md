# Security Policy

## API Key & Credential Handling

- **Encrypted On-Device Storage**: User-entered API keys (`Groq`, `Gemini`, `OpenRouter`, `OpenAI`, `Anthropic`, `Fish Audio`, custom headers) are stored locally using `EncryptedSharedPreferences` (`MasterKey` AES256-GCM) inside `SecureKeyStore`.
- **No Hardcoded Secrets**: Never commit `.env`, `google-services.json` private secrets, or live tokens (`gsk_*`, `AQ.*`, `AIza*`). Use `.env.example` placeholders for local development.
- **Zero-Confirmation Execution Boundaries**:
  - `AccessibilityService` (`RoamiesAccessibilityService`) runs in an isolated `:accessibility` process and only reads visible UI nodes or dispatches gestures when **Autonomous Hands** is explicitly enabled by the user.
  - `MediaProjection` captures a single screen frame strictly on explicit user gesture (`2x Tap` Ask Screen or prompt submission) and never records background video.

## Reporting a Vulnerability

Please open a private security advisory or report details without posting active API keys or personal logs in public issues on [`dixu-the-op-dev/romies-mobile`](https://github.com/dixu-the-op-dev/romies-mobile/issues).
