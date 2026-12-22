<div align="center">

# Contributing to Roamies Mobile

**Help keep the floating companion fluid, crisp, privacy-first, and beautifully crafted.**

[![CI Status](https://img.shields.io/github/actions/workflow/status/dixu-the-op-dev/romies-mobile/build-apk.yml?style=flat-square&label=CI&color=2DD4BF&labelColor=09131C)](https://github.com/dixu-the-op-dev/romies-mobile/actions/workflows/build-apk.yml)
[![MIT License](https://img.shields.io/badge/License-MIT-34D399?style=flat-square&labelColor=09131C)](LICENSE)

</div>

<img src=".github/assets/roamies-liquid-glass-divider.svg" alt="" width="100%" />

## 🚀 Quick Workflow

1. **Fork & Clone** [`dixu-the-op-dev/romies-mobile`](https://github.com/dixu-the-op-dev/romies-mobile).
2. **Optional Environment Setup**:
   ```bash
   cp .env.example .env
   ```
   Never commit `.env` or live `gsk_*`, `AQ.*`, or `AIza*` keys.
3. **Verify Before Opening a PR**:
   ```bash
   ./gradlew :app:testDebugUnitTest --console=plain
   ./gradlew :app:assembleDebug
   ```

## 🎨 Design & Engineering Standards

| Area | Guideline |
| :--- | :--- |
| **iOS Liquid Glass & Theme** | Use `MaterialTheme.colorScheme` and `LocalIosGlassTokens` (`IosGlassCard`, `IosFloatingGlassTabBar`). Respect `LocalMinimalSkydiveStyle` when `CompanionCharacter.SKYDIVE` is selected. |
| **Typography** | Always use local bundled `.ttf` fonts in `app/src/main/res/font/` (`Plus Jakarta Sans`, `DM Sans`, `JetBrains Mono`) — never `ui-text-google-fonts`. |
| **Motion System** | Reuse presets and modifiers from `IosLiquidGlassMotion.kt` (`iosBouncePress`, `iosStaggeredReveal`, `iosIconPop`, `iosAccordionEnter/Exit`) so interactions stay cohesive and maintain `>= 48.dp` touch targets. |
| **Floating Buddy & Gestures** | Keep `Roamie LED` background-free with its elliptical drop shadow; keep the Skydive top `"Listening"` pill exclusive to `SKYDIVE`. Preserve `1× Tap`, `2× Tap`, `3s Hold → Pixel Radial Menu`, `Drag Down Snooze`, `Fling`, and `2× Shake`. |
| **Wake-Word & Privacy** | Keep wake-word detection offline-first with automatic Android STT fallback and **zero idle cloud API uploads**. |
| **Accessibility Isolation** | Keep `RoamiesAccessibilityService` and `RoamiesA11yBridgeProvider` bound to `:accessibility` (`stopWithTask="false"`) and route cross-process calls through `RoamiesA11yBridge`. |
| **Tests & Accessibility** | Include `contentDescription` on icons/images, `snake_case` `Modifier.testTag(...)` on interactive controls, and add unit coverage in `ExampleUnitTest.kt`. |

---

Thank you for making **Roamies Mobile** even better!
